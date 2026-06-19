# Movie Ticket Booking System — Design Spec

**Date:** 2026-06-19
**Stack:** Spring Boot, PostgreSQL, Spring Security (JWT), Spring Data JPA

---

## Overview

A REST API backend for a movie ticket booking system supporting multiple cities, theaters,
screens, and shows. Customers can browse shows, hold seats, confirm bookings via payment,
and cancel with refunds. Admins manage all catalog and policy entities. Seat-level booking
is safe under concurrent access via optimistic locking with automatic retry.

---

## Domain Model

### Theater Domain

| Entity    | Key Fields                                                  |
|-----------|-------------------------------------------------------------|
| `City`    | id, name                                                    |
| `Theater` | id, name, address, city (FK)                                |
| `Screen`  | id, name, theater (FK), total_seats                         |
| `Seat`    | id, screen (FK), row, number, type (`REGULAR` / `PREMIUM`)  |

### Show Domain

| Entity      | Key Fields                                                                                      |
|-------------|-------------------------------------------------------------------------------------------------|
| `Movie`     | id, title, duration_minutes, genre                                                              |
| `Show`      | id, movie (FK), screen (FK), start_time, end_time, status (`ACTIVE` / `CANCELLED`), base_price |
| `ShowSeat`  | id, show (FK), seat (FK), status (`AVAILABLE` / `HELD` / `BOOKED`), held_by_user (FK), hold_expires_at, price, **`@Version`** |

`ShowSeat.price` is computed once at show creation:
```
price = base_price × seat_type_multiplier × weekend_multiplier
```
It is immutable after creation so historical bookings are always priced correctly.

### Booking Domain

| Entity        | Key Fields                                                                                 |
|---------------|--------------------------------------------------------------------------------------------|
| `Booking`     | id, user (FK), show (FK), status (`PENDING` / `CONFIRMED` / `CANCELLED`), total_amount, discount_code (FK nullable) |
| `BookingSeat` | id, booking (FK), show_seat (FK)                                                           |

### Pricing Domain

| Entity             | Key Fields                                                                         |
|--------------------|------------------------------------------------------------------------------------|
| `PricingTier`      | id, tier_type (`SEAT_REGULAR` / `SEAT_PREMIUM` / `DAY_WEEKEND`), multiplier       |
| `DiscountCode`     | id, code, type (`PERCENTAGE` / `FLAT`), value, usage_limit, used_count, expires_at |
| `RefundPolicy`     | id, show (FK), list of `RefundPolicyTier`                                          |
| `RefundPolicyTier` | id, refund_policy (FK), hours_before_show, refund_percentage                       |

`PricingTier` covers two independent modifier axes:
- **Seat-type tiers** (`SEAT_REGULAR` = 1.0×, `SEAT_PREMIUM` = 1.5×) — selected based on `Seat.type`
- **Day-of-week tier** (`DAY_WEEKEND` = 1.2×) — applied when `Show.start_time` falls on Saturday or Sunday

Both multipliers are looked up at show creation time and multiplied together to compute `ShowSeat.price`.

### Payment Domain

| Entity    | Key Fields                                                                                   |
|-----------|----------------------------------------------------------------------------------------------|
| `Payment` | id, booking (FK), amount, status (`PENDING` / `SUCCESS` / `FAILED` / `REFUNDED`), transaction_id |

### Notification Domain

| Entity         | Key Fields                                                                   |
|----------------|------------------------------------------------------------------------------|
| `Notification` | id, type (`BOOKING_CONFIRMED` / `BOOKING_CANCELLED` / `BOOKING_FAILED`), recipient_email, message, sent_at |

### User Domain

| Entity | Key Fields                              |
|--------|-----------------------------------------|
| `User` | id, email, password_hash, role (`ADMIN` / `CUSTOMER`), name |

---

## API Design

All responses use a standard envelope:
```json
{ "success": true, "data": { ... }, "message": "..." }
{ "success": false, "error": "...", "details": [ ... ] }
```

### Auth (public)

| Method | Path                  | Description              |
|--------|-----------------------|--------------------------|
| POST   | `/api/auth/register`  | Create customer account  |
| POST   | `/api/auth/login`     | Returns signed JWT       |

### Admin (role: ADMIN)

| Method | Path                                      | Description                                     |
|--------|-------------------------------------------|-------------------------------------------------|
| POST   | `/api/admin/cities`                       | Create city                                     |
| POST   | `/api/admin/theaters`                     | Create theater                                  |
| POST   | `/api/admin/theaters/{id}/screens`        | Add screen to theater                           |
| POST   | `/api/admin/movies`                       | Create movie                                    |
| POST   | `/api/admin/shows`                        | Create show + generate all ShowSeats with prices |
| POST   | `/api/admin/pricing-tiers`                | Create/update pricing multipliers               |
| POST   | `/api/admin/discount-codes`               | Create discount code                            |
| PUT    | `/api/admin/discount-codes/{id}`          | Update discount code                            |
| POST   | `/api/admin/shows/{showId}/refund-policy` | Set per-show refund policy                      |

### Browse (public)

| Method | Path                                   | Description                           |
|--------|----------------------------------------|---------------------------------------|
| GET    | `/api/cities`                          | List all cities                       |
| GET    | `/api/cities/{cityId}/theaters`        | List theaters in city                 |
| GET    | `/api/movies`                          | List movies                           |
| GET    | `/api/shows?cityId=&movieId=&date=`    | Filterable show listing               |
| GET    | `/api/shows/{showId}/seats`            | Seat map with status and price        |

### Booking (role: CUSTOMER)

| Method | Path                        | Description                                  |
|--------|-----------------------------|----------------------------------------------|
| POST   | `/api/bookings/hold`        | Hold seats — returns bookingId + expiry time |
| POST   | `/api/bookings/{id}/confirm`| Pay and confirm (accepts discountCode)        |
| DELETE | `/api/bookings/{id}`        | Cancel booking (triggers refund per policy)  |
| GET    | `/api/bookings`             | Booking history for authenticated user       |
| GET    | `/api/bookings/{id}`        | Booking detail                               |

**Design notes:**
- Hold and confirm are two separate calls — mirrors real UX (seat selection → payment form → submit)
- `GET /shows/{id}/seats` returns `AVAILABLE` / `HELD` / `BOOKED` status only; does not expose who holds the seat
- Discount code is submitted at confirm time so users can enter it on the payment screen
- `POST /admin/shows` atomically creates `Show` + all `ShowSeat` rows in one transaction

---

## Core Booking Flow & Concurrency

### Hold (`POST /api/bookings/hold`)

1. Validate show is `ACTIVE`; validate all requested seat IDs exist and belong to the show
2. Create `Booking` in `PENDING` state
3. For each `ShowSeat`: set `status = HELD`, `held_by_user = currentUser`, `hold_expires_at = now + 10 minutes`
4. JPA flush — if another transaction modified the same `ShowSeat` since it was read, `@Version` mismatch triggers `OptimisticLockException`
5. `@Retryable(value = OptimisticLockException.class, maxAttempts = 3, backoff = @Backoff(delay = 50))`
   — re-reads seats; if now `HELD`/`BOOKED`, returns `409 Conflict: "Seat no longer available"`
6. Returns `{ bookingId, seatIds, holdExpiresAt }`

### Confirm (`POST /api/bookings/{id}/confirm`)

1. Validate `Booking` is `PENDING` and hold not expired
2. Validate and apply discount code:
   - `UPDATE discount_codes SET used_count = used_count + 1 WHERE id = ? AND used_count < usage_limit`
   - Zero rows updated → code exhausted, return 409
3. Call `MockPaymentService.charge(amount)` — returns `SUCCESS` or `FAILURE`
4. On success: set all `ShowSeat.status = BOOKED`, `Booking.status = CONFIRMED`, persist `Payment`
5. On failure: release holds (`ShowSeat.status = AVAILABLE`), `Booking.status = CANCELLED`
6. Fire `BookingConfirmedEvent` or `BookingFailedEvent` (handled `@Async`)
7. HTTP response returns immediately; notification is sent in background thread

### Cancel (`DELETE /api/bookings/{id}`)

1. Validate booking belongs to current user and is `CONFIRMED`
2. Load `RefundPolicy` for the show
3. Compute `hoursUntilShow = show.startTime - now`
4. Iterate `RefundPolicyTier` (sorted descending by `hoursBeforeShow`), pick first where `hoursUntilShow >= tier.hoursBeforeShow`
5. `refundAmount = booking.totalAmount × tier.refundPercentage / 100`
6. Call `MockPaymentService.refund(payment, refundAmount)`
7. Set `ShowSeat.status = AVAILABLE`, `Booking.status = CANCELLED`, `Payment.status = REFUNDED`
8. Fire `BookingCancelledEvent` → async notification

### Hold Expiry Cleanup

```java
@Scheduled(fixedDelay = 60_000)
public void releaseExpiredHolds() {
    showSeatRepository.releaseExpiredHolds(LocalDateTime.now());
}
```

```sql
UPDATE show_seat
SET status = 'AVAILABLE', held_by_user_id = NULL, hold_expires_at = NULL
WHERE status = 'HELD' AND hold_expires_at < :now
```

Runs every 60 seconds. Seats freed here become immediately available for new holds.

---

## Pricing, Discounts & Refund Policies

### Pricing Tiers

Admin manages three global multipliers:

| Tier Type       | Default Multiplier | Applied When                          |
|-----------------|--------------------|---------------------------------------|
| `SEAT_REGULAR`  | 1.0×               | Seat type = REGULAR                   |
| `SEAT_PREMIUM`  | 1.5×               | Seat type = PREMIUM                   |
| `DAY_WEEKEND`   | 1.2×               | Show starts on Saturday or Sunday     |

At show creation: `price = base_price × seat_type_multiplier × (DAY_WEEKEND multiplier if weekend else 1.0)`

Multipliers stack — a `PREMIUM` seat on a weekend = base × 1.5 × 1.2. Prices are frozen at show creation time.

### Discount Codes

- `PERCENTAGE`: `finalAmount = totalAmount × (1 - value/100)`
- `FLAT`: `finalAmount = max(0, totalAmount - value)`
- `usage_limit` enforced via atomic increment-with-check (prevents over-redemption under concurrency)
- `expires_at` checked before applying

### Per-Show Refund Policies

Each `Show` has one `RefundPolicy` with ordered `RefundPolicyTier` entries:

```json
[
  { "hoursBeforeShow": 24, "refundPercentage": 100 },
  { "hoursBeforeShow":  4, "refundPercentage":  50 },
  { "hoursBeforeShow":  0, "refundPercentage":   0 }
]
```

Resolution: sort tiers descending by `hoursBeforeShow`, pick first where `hoursUntilShow >= tier.hoursBeforeShow`.
If no policy exists for the show, default = 0% refund. Policy in effect at cancellation time is applied.

---

## Security

- **JWT (HS256, 24h expiry)** — stateless; `JwtAuthFilter` validates on every request
- **BCrypt** password hashing
- **Method-level RBAC** via `@PreAuthorize`:
  - `hasRole('ADMIN')` on all `/api/admin/**` endpoints
  - `hasRole('CUSTOMER')` on booking mutation endpoints
  - Browse endpoints are public (`permitAll`)
- JWT secret externalized to `application.properties` (documented: rotate in production)

---

## Notifications

- `AsyncConfig` configures a bounded thread pool: core=5, max=20, queue=100
- Three event types: `BookingConfirmedEvent`, `BookingCancelledEvent`, `BookingFailedEvent`
- `NotificationService` annotated `@EventListener` + `@Async`:
  - Logs structured message to console
  - Persists `Notification` record to DB (type, recipient_email, message, sent_at)
- HTTP response returns before notification processing begins — fully non-blocking to the caller

---

## Testing Strategy

### Unit Tests (JUnit 5 + Mockito)

| Class            | What's tested                                                   |
|------------------|-----------------------------------------------------------------|
| `BookingService` | Hold logic, confirm/cancel state transitions, retry on conflict |
| `PricingService` | Price computation, multiplier stacking                         |
| `RefundService`  | Tier resolution for various `hoursUntilShow` values            |
| `DiscountService`| Percentage/flat calculation, expiry validation                  |

### Integration Tests (@SpringBootTest + Testcontainers PostgreSQL)

| Scenario                        | What's verified                                                      |
|---------------------------------|----------------------------------------------------------------------|
| Concurrent hold (2 threads)     | Exactly one succeeds; other gets 409                                 |
| Hold expiry + cleanup           | Scheduler releases expired holds; seat returns to `AVAILABLE`        |
| Full booking flow               | Hold → confirm → cancel with correct refund amount                   |
| Discount code exhaustion        | Single-use code under concurrent confirms — only one redemption lands |
| Refund policy tiers             | Correct tier selected for boundary `hoursUntilShow` values           |

---

## Package Structure

```
com.moviebooking/
├── booking/
│   ├── controller/    BookingController
│   ├── service/       BookingService
│   ├── repository/    BookingRepository, BookingSeatRepository
│   ├── model/         Booking, BookingSeat
│   └── event/         BookingConfirmedEvent, BookingCancelledEvent, BookingFailedEvent
├── theater/
│   ├── controller/    CityController, TheaterController, ScreenController
│   ├── service/       TheaterService
│   ├── repository/    CityRepository, TheaterRepository, ScreenRepository, SeatRepository
│   └── model/         City, Theater, Screen, Seat
├── show/
│   ├── controller/    ShowController
│   ├── service/       ShowService
│   ├── repository/    ShowRepository, ShowSeatRepository
│   └── model/         Show, ShowSeat
├── movie/
│   ├── controller/    MovieController
│   ├── service/       MovieService
│   ├── repository/    MovieRepository
│   └── model/         Movie
├── pricing/
│   ├── controller/    PricingController
│   ├── service/       PricingService, RefundService, DiscountService
│   ├── repository/    PricingTierRepository, DiscountCodeRepository, RefundPolicyRepository
│   └── model/         PricingTier, DiscountCode, RefundPolicy, RefundPolicyTier
├── payment/
│   ├── service/       MockPaymentService
│   ├── repository/    PaymentRepository
│   └── model/         Payment
├── user/
│   ├── controller/    AuthController
│   ├── service/       UserService, JwtService
│   ├── repository/    UserRepository
│   └── model/         User
├── notification/
│   ├── service/       NotificationService
│   ├── repository/    NotificationRepository
│   └── model/         Notification
└── common/
    ├── config/        SecurityConfig, AsyncConfig, RetryConfig
    ├── exception/     GlobalExceptionHandler, AppException
    └── dto/           ApiResponse, ErrorResponse
```

---

## Assumptions

1. A single `Screen` maps to one physical hall; seat layout is row + number (e.g., A1, B12).
2. `base_price` is set per show by the admin; pricing tier multipliers are global.
3. Weekend pricing applies when `show.start_time` falls on Saturday or Sunday.
4. Hold duration is 10 minutes (configurable via `application.properties`).
5. Payment is mocked — `MockPaymentService` succeeds 95% of the time with a random `transactionId`.
6. Refunds are mocked — always succeed immediately.
7. Notifications are console-logged + persisted to DB; no real email/SMS integration.
8. A user can have multiple concurrent holds across different shows but only one `PENDING` booking per show at a time.
9. JWT secret is in `application.properties` and documented as requiring rotation in production.
10. No pagination is implemented on browse endpoints for simplicity; can be added as a query param enhancement.
11. If no `RefundPolicy` is configured for a show, the default is 0% refund.
12. `DiscountCode` is single-use per booking (one code per booking), not stackable.
