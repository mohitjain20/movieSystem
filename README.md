# Movie Ticket Booking System

A RESTful backend for booking movie tickets across multiple cities and theaters, built with Spring Boot 3.3.4 and Java 21. Supports seat-level holds with auto-release, tiered pricing, discount codes, per-show refund policies, and concurrent booking protection via optimistic locking.

## Tech Stack

| Component | Technology |
|-----------|-----------|
| Framework | Spring Boot 3.3.4 |
| Language | Java 21 |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Security | Spring Security 6 + JWT (jjwt 0.12.6) |
| Concurrency | Optimistic Locking (`@Version`) + Spring Retry |
| Scheduling | Spring `@Scheduled` (hold expiry cleanup) |
| Async | Spring `@Async` + ApplicationEvents (notifications) |
| Testing | JUnit 5, Testcontainers (PostgreSQL) |
| Build | Maven |

## Prerequisites

- Java 21
- PostgreSQL 16 running on `localhost:5432`
- Maven 3.9+
- Docker (for integration tests only)

## How to Run Locally

1. Create the database:
   ```sql
   CREATE DATABASE moviebooking;
   ```

2. Start the application:
   ```bash
   mvn spring-boot:run
   ```
   The server starts on `http://localhost:8080`.

   Default DB credentials: `postgres`/`postgres` (see `application.properties`).

## How to Run Tests

**Unit tests** (no Docker required):
```bash
mvn test -Dtest="PricingServiceTest,DiscountServiceTest,RefundServiceTest"
```

**Integration tests** (requires Docker for Testcontainers):
```bash
mvn test -Dtest="ConcurrentBookingTest,FullBookingFlowTest"
```

**All tests:**
```bash
mvn test
```

## API Overview

### Auth (`/api/auth`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/api/auth/register` | Public | Register new customer |
| POST | `/api/auth/login` | Public | Login, returns JWT |

### Cities & Theaters (`/api/cities`, `/api/theaters`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/api/cities` | Public | List all cities |
| POST | `/api/cities` | ADMIN | Create city |
| POST | `/api/theaters` | ADMIN | Create theater with screens/seats |

### Movies (`/api/movies`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/api/movies` | Public | List all movies |
| POST | `/api/movies` | ADMIN | Create movie |

### Shows (`/api/shows`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/api/shows` | Public | List shows (filter by city, movie, date) |
| POST | `/api/shows` | ADMIN | Create show (auto-generates ShowSeats with frozen prices) |
| GET | `/api/shows/{id}/seats` | Public | List seats and availability for a show |

### Bookings (`/api/bookings`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/api/bookings/hold` | CUSTOMER | Hold seats (10-min time-bound hold) |
| POST | `/api/bookings/{id}/confirm` | CUSTOMER | Confirm booking (apply discount, charge payment) |
| DELETE | `/api/bookings/{id}` | CUSTOMER | Cancel confirmed booking (refund per policy) |
| GET | `/api/bookings` | CUSTOMER | List own bookings |
| GET | `/api/bookings/{id}` | CUSTOMER | Get booking detail |

### Pricing & Admin (`/api/admin`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/api/admin/pricing-tiers` | ADMIN | Upsert pricing tier (REGULAR/PREMIUM/WEEKEND multipliers) |
| POST | `/api/admin/discount-codes` | ADMIN | Create discount code |
| PUT | `/api/admin/discount-codes/{id}` | ADMIN | Update discount code |
| POST | `/api/admin/shows/{showId}/refund-policy` | ADMIN | Set refund policy for a show |

## Assumptions

1. Each show belongs to one screen; seats are per-screen and reused across shows via `ShowSeat` records.
2. Seat prices are frozen at show creation time (`ShowSeat.price`) — pricing tier changes do not affect existing shows.
3. Holds last 10 minutes (configurable via `seat.hold.duration-minutes`). A scheduled job runs every 60 seconds to release expired holds.
4. Payment is mocked (95% success rate, UUID transaction ID). No real payment gateway integration.
5. Notifications are fire-and-forget: logged to the `notifications` table asynchronously and do not block API responses.
6. Discount codes are validated atomically at confirmation time using a DB-level `UPDATE ... WHERE usedCount < usageLimit`.
7. Refund percentage is computed from the show's `RefundPolicy` based on hours remaining before showtime. Shows without a refund policy return 0% refund.
8. The `ADMIN` role must be assigned manually in the database; registration always creates `CUSTOMER` accounts.
9. JWT secret in `application.properties` is for development only — rotate before any production deployment.

## Design Decisions

### Optimistic Locking (not pessimistic)
`ShowSeat` carries a `@Version Long version` field. When two concurrent transactions attempt to update the same seat, one will receive an `OptimisticLockException`. `BookingService.holdSeats` is annotated with `@Retryable(OptimisticLockException.class, maxAttempts=3, backoff=50ms)` so transient conflicts automatically retry without holding DB-level row locks. This keeps throughput high under normal load.

### DB-Based Holds (not Redis)
Hold expiry is tracked via `ShowSeat.holdExpiresAt` in PostgreSQL. A `@Scheduled` job releases expired holds every 60 seconds. This avoids an external Redis dependency while satisfying the 10-minute hold requirement. The trade-off is a maximum ~60-second delay in seat re-availability after expiry.

### Mock Payment
Payment is simulated to keep the system self-contained. The `MockPaymentService` interface can be swapped for a real gateway (Stripe, Razorpay) by implementing `PaymentService` and updating the Spring bean.

### Spring @Async Notifications
Booking events (`BookingConfirmedEvent`, `BookingCancelledEvent`, `BookingFailedEvent`) are published via `ApplicationEventPublisher`. `NotificationService` listens with `@EventListener @Async`, writing to the `notifications` table on a separate thread pool (core=5, max=20, queue=100). HTTP response returns before notifications complete.
