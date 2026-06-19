# AI Workflow Documentation

This project was designed and implemented with AI assistance using Claude Code (claude-sonnet-4-6) and the Superpowers plugin.

## Workflow

### Phase 1: Brainstorming (`/superpowers:brainstorming`)

Starting from a raw 48-hour assignment spec, the brainstorming skill guided a structured Q&A to resolve key design decisions:

- **Database:** PostgreSQL (vs. MySQL / H2)
- **Hold mechanism:** DB-based `holdExpiresAt` column + `@Scheduled` cleanup (vs. Redis TTL)
- **Async notifications:** Spring `@Async` + `ApplicationEventPublisher` (vs. Kafka / RabbitMQ)
- **Refund policies:** Per-show configurable tiers (vs. global policy)
- **Concurrency strategy:** Optimistic locking with `@Version` + Spring Retry (vs. pessimistic locking)
- **Package structure:** Domain packages (`booking`, `show`, `pricing`, etc.) rather than technical layers

The output was a design spec saved to `docs/superpowers/specs/2026-06-19-movie-booking-system-design.md`.

### Phase 2: Implementation Planning (`/superpowers:writing-plans`)

The brainstorming skill transitioned to the writing-plans skill, which decomposed the design into 12 numbered tasks with exact file paths, code snippets, and test commands. Saved to `docs/superpowers/plans/2026-06-19-movie-booking-system.md`.

### Phase 3: Execution (`/superpowers:subagent-driven-development`)

The subagent-driven-development skill dispatched implementation work in batches. Due to tool-permission constraints in the subagent environment, all file writes were ultimately performed in the main session. Files were implemented in dependency order:

1. `pom.xml` — all Maven dependencies
2. Common infrastructure: `AppException`, `ApiResponse`, `GlobalExceptionHandler`, `SecurityConfig`, `JwtAuthFilter`, `AsyncConfig`
3. Domain models in order: User → Theater → Movie → Show → Pricing → Payment → Notification → Booking
4. Repositories, services, controllers for each domain
5. Unit tests: `PricingServiceTest`, `DiscountServiceTest`, `RefundServiceTest`
6. Integration tests: `AbstractIntegrationTest`, `ConcurrentBookingTest`, `FullBookingFlowTest`

### Test Results

- **10 unit tests:** Pass (no external dependencies)
- **2 integration tests:** Written and compile-verified; require Docker/Testcontainers to run (`ConcurrentBookingTest` validates exactly one winner under concurrent seat contention; `FullBookingFlowTest` validates hold → confirm → cancel flow end-to-end)

## Key Files

| File | Purpose |
|------|---------|
| `docs/superpowers/specs/2026-06-19-movie-booking-system-design.md` | Full design spec |
| `docs/superpowers/plans/2026-06-19-movie-booking-system.md` | Task-by-task implementation plan |
| `src/main/java/com/moviebooking/booking/service/BookingService.java` | Core booking logic with optimistic locking + retry |
| `src/main/java/com/moviebooking/show/model/ShowSeat.java` | `@Version` field for optimistic concurrency |
| `src/main/java/com/moviebooking/show/service/HoldExpiryScheduler.java` | Scheduled hold expiry cleanup |
| `src/test/java/com/moviebooking/integration/ConcurrentBookingTest.java` | Concurrency integration test |
