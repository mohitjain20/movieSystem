# Movie Ticket Booking System — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Spring Boot REST API for movie ticket booking with seat-level optimistic locking, per-show refund policies, discount codes, and async notifications.

**Architecture:** Domain packages (booking, theater, show, movie, pricing, payment, user, notification, common). `ShowSeat` has a JPA `@Version Long version` for optimistic locking. `BookingService.holdSeats()` is `@Retryable(OptimisticLockException.class, maxAttempts=3)`. Hold expiry runs via `@Scheduled` every 60s.

**Tech Stack:** Java 21, Spring Boot 3.3, Spring Data JPA, Spring Security 6 (JWT HS256), PostgreSQL 16, Spring Retry, Lombok, Testcontainers (tests), Maven

---

## File Map

```
src/main/java/com/moviebooking/
├── MovieBookingApplication.java
├── common/
│   ├── config/SecurityConfig.java
│   ├── config/AsyncConfig.java
│   ├── config/JwtAuthFilter.java
│   ├── exception/AppException.java
│   ├── exception/GlobalExceptionHandler.java
│   └── dto/ApiResponse.java
├── user/
│   ├── model/User.java               (id, email, passwordHash, role, name)
│   ├── repository/UserRepository.java
│   ├── service/JwtService.java
│   ├── service/UserService.java
│   ├── controller/AuthController.java
│   └── dto/{RegisterRequest, LoginRequest, AuthResponse}.java
├── theater/
│   ├── model/{City, Theater, Screen, Seat}.java
│   ├── repository/{City,Theater,Screen,Seat}Repository.java
│   ├── service/TheaterService.java
│   └── controller/{City,Theater}Controller.java
├── movie/
│   ├── model/Movie.java
│   ├── repository/MovieRepository.java
│   ├── service/MovieService.java
│   └── controller/MovieController.java
├── pricing/
│   ├── model/{PricingTier, DiscountCode, RefundPolicy, RefundPolicyTier}.java
│   ├── repository/{PricingTier,DiscountCode,RefundPolicy}Repository.java
│   ├── service/{PricingService, DiscountService, RefundService}.java
│   └── controller/PricingController.java
├── show/
│   ├── model/Show.java               (id, movie, screen, startTime, endTime, status, basePrice)
│   ├── model/ShowSeat.java           (id, show, seat, status, heldByUser, holdExpiresAt, price, @Version)
│   ├── repository/{Show,ShowSeat}Repository.java
│   ├── service/ShowService.java
│   └── controller/ShowController.java
├── payment/
│   ├── model/Payment.java
│   ├── repository/PaymentRepository.java
│   └── service/MockPaymentService.java
├── notification/
│   ├── model/Notification.java
│   ├── repository/NotificationRepository.java
│   ├── service/NotificationService.java
│   └── event/{BookingConfirmedEvent, BookingCancelledEvent, BookingFailedEvent}.java
└── booking/
    ├── model/{Booking, BookingSeat}.java
    ├── repository/{Booking,BookingSeat}Repository.java
    ├── service/BookingService.java
    └── controller/BookingController.java

src/main/resources/
├── application.properties
└── application-test.properties

src/test/java/com/moviebooking/
├── pricing/{PricingServiceTest, DiscountServiceTest, RefundServiceTest}.java
├── booking/BookingServiceTest.java
└── integration/{ConcurrentBookingTest, FullBookingFlowTest}.java
```

---

### Task 1: Project Bootstrap

**Files:**
- Create: `pom.xml`
- Create: `src/main/resources/application.properties`
- Create: `src/main/java/com/moviebooking/MovieBookingApplication.java`

- [ ] Generate project at [start.spring.io](https://start.spring.io) with: Spring Web, Spring Data JPA, Spring Security, Validation, PostgreSQL Driver, Lombok. Group: `com.moviebooking`, Artifact: `movie-booking-system`, Java 21.

- [ ] Add missing dependencies to `pom.xml`:

```xml
<dependency>
  <groupId>io.jsonwebtoken</groupId><artifactId>jjwt-api</artifactId><version>0.12.6</version>
</dependency>
<dependency>
  <groupId>io.jsonwebtoken</groupId><artifactId>jjwt-impl</artifactId><version>0.12.6</version>
  <scope>runtime</scope>
</dependency>
<dependency>
  <groupId>io.jsonwebtoken</groupId><artifactId>jjwt-jackson</artifactId><version>0.12.6</version>
  <scope>runtime</scope>
</dependency>
<dependency>
  <groupId>org.springframework.retry</groupId><artifactId>spring-retry</artifactId>
</dependency>
<dependency>
  <groupId>org.springframework</groupId><artifactId>spring-aspects</artifactId>
</dependency>
<dependency>
  <groupId>org.testcontainers</groupId><artifactId>postgresql</artifactId><scope>test</scope>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId><artifactId>spring-boot-testcontainers</artifactId>
  <scope>test</scope>
</dependency>
```

- [ ] Configure `application.properties`:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/moviebooking
spring.datasource.username=postgres
spring.datasource.password=postgres
spring.jpa.hibernate.ddl-auto=update
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect

jwt.secret=change-me-in-production-use-256bit-key-here-abcdef123456
jwt.expiration-ms=86400000

seat.hold.duration-minutes=10
```

- [ ] Add `@EnableRetry` to `MovieBookingApplication.java`:

```java
@SpringBootApplication
@EnableRetry
public class MovieBookingApplication {
    public static void main(String[] args) { SpringApplication.run(MovieBookingApplication.class, args); }
}
```

- [ ] Run `./mvnw spring-boot:run` — expect startup failure (no DB yet, that's fine). Verify compilation succeeds.

- [ ] `git add -A && git commit -m "chore: bootstrap Spring Boot project"`

---

### Task 2: Common Layer

**Files:**
- Create: `common/dto/ApiResponse.java`
- Create: `common/exception/AppException.java`
- Create: `common/exception/GlobalExceptionHandler.java`

- [ ] Create `ApiResponse<T>`:

```java
@Data @AllArgsConstructor
public class ApiResponse<T> {
    private boolean success;
    private T data;
    private String message;

    public static <T> ApiResponse<T> ok(T data) { return new ApiResponse<>(true, data, null); }
    public static <T> ApiResponse<T> ok(T data, String msg) { return new ApiResponse<>(true, data, msg); }
    public static <T> ApiResponse<T> error(String msg) { return new ApiResponse<>(false, null, msg); }
}
```

- [ ] Create `AppException`:

```java
@Getter
public class AppException extends RuntimeException {
    private final HttpStatus status;
    public AppException(HttpStatus status, String message) {
        super(message); this.status = status;
    }
}
```

- [ ] Create `GlobalExceptionHandler`:

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<Void>> handle(AppException ex) {
        return ResponseEntity.status(ex.getStatus()).body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handle(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
            .map(e -> e.getField() + ": " + e.getDefaultMessage())
            .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(ApiResponse.error(msg));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handle(Exception ex) {
        return ResponseEntity.internalServerError().body(ApiResponse.error("Unexpected error: " + ex.getMessage()));
    }
}
```

- [ ] `git commit -m "feat: add common ApiResponse, AppException, GlobalExceptionHandler"`

---

### Task 3: User Domain + JWT + Security

**Files:**
- Create: `user/model/User.java`
- Create: `user/repository/UserRepository.java`
- Create: `user/service/JwtService.java`
- Create: `user/service/UserService.java`
- Create: `user/controller/AuthController.java`
- Create: `common/config/JwtAuthFilter.java`
- Create: `common/config/SecurityConfig.java`
- Create: `common/config/AsyncConfig.java`

- [ ] Create `User` entity:

```java
@Entity @Table(name = "users")
@Data @NoArgsConstructor
public class User implements UserDetails {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    private String name;

    public enum Role { ADMIN, CUSTOMER }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
}
```

- [ ] Create `UserRepository`:

```java
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
```

- [ ] Create `JwtService`:

```java
@Service
public class JwtService {
    @Value("${jwt.secret}") private String secret;
    @Value("${jwt.expiration-ms}") private long expirationMs;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(Base64.getEncoder().encodeToString(secret.getBytes())));
    }

    public String generateToken(User user) {
        return Jwts.builder()
            .subject(user.getEmail())
            .claim("role", user.getRole().name())
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + expirationMs))
            .signWith(key())
            .compact();
    }

    public String extractEmail(String token) {
        return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload().getSubject();
    }

    public boolean isValid(String token) {
        try { extractEmail(token); return true; } catch (Exception e) { return false; }
    }
}
```

- [ ] Create `JwtAuthFilter`:

```java
@Component @RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) { chain.doFilter(req, res); return; }
        String token = header.substring(7);
        if (jwtService.isValid(token)) {
            String email = jwtService.extractEmail(token);
            userRepository.findByEmail(email).ifPresent(user -> {
                var auth = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }
        chain.doFilter(req, res);
    }
}
```

- [ ] Create `SecurityConfig`:

```java
@Configuration @EnableWebSecurity @EnableMethodSecurity @RequiredArgsConstructor
public class SecurityConfig {
    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/cities/**", "/api/movies/**", "/api/shows/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public AuthenticationManager authManager(AuthenticationConfiguration cfg) throws Exception {
        return cfg.getAuthenticationManager();
    }
}
```

- [ ] Create `AsyncConfig`:

```java
@Configuration @EnableAsync
public class AsyncConfig implements AsyncConfigurer {
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(5); ex.setMaxPoolSize(20);
        ex.setQueueCapacity(100); ex.setThreadNamePrefix("notification-");
        ex.initialize(); return ex;
    }
}
```

- [ ] Create `UserService` (register + login):

```java
@Service @RequiredArgsConstructor
public class UserService implements UserDetailsService {
    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final AuthenticationManager authManager;

    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail()))
            throw new AppException(HttpStatus.CONFLICT, "Email already registered");
        User user = new User();
        user.setEmail(req.getEmail());
        user.setPasswordHash(encoder.encode(req.getPassword()));
        user.setName(req.getName());
        user.setRole(User.Role.CUSTOMER);
        userRepository.save(user);
        return new AuthResponse(jwtService.generateToken(user), user.getEmail(), user.getRole().name());
    }

    public AuthResponse login(LoginRequest req) {
        authManager.authenticate(new UsernamePasswordAuthenticationToken(req.getEmail(), req.getPassword()));
        User user = userRepository.findByEmail(req.getEmail())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));
        return new AuthResponse(jwtService.generateToken(user), user.getEmail(), user.getRole().name());
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
    }
}
```

- [ ] Create DTOs: `RegisterRequest` (`@NotBlank email, password, name`), `LoginRequest` (`email, password`), `AuthResponse` (`token, email, role`).

- [ ] Create `AuthController`:

```java
@RestController @RequestMapping("/api/auth") @RequiredArgsConstructor
public class AuthController {
    private final UserService userService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(userService.register(req)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(userService.login(req)));
    }
}
```

- [ ] Write unit test `UserServiceTest` — mock `UserRepository`, `PasswordEncoder`, `JwtService`, `AuthenticationManager`. Test: register success, register duplicate email throws 409, login returns token.

- [ ] `./mvnw test -pl . -Dtest=UserServiceTest` — expect PASS.

- [ ] `git commit -m "feat: user domain with JWT auth and Spring Security"`

---

### Task 4: Theater + Movie Domains

**Files:**
- Create: `theater/model/{City,Theater,Screen,Seat}.java`
- Create: `theater/repository/*Repository.java`
- Create: `theater/service/TheaterService.java`
- Create: `theater/controller/{City,Theater}Controller.java`
- Create: `movie/model/Movie.java` + repo + service + controller

- [ ] Create entities:

```java
// City
@Entity @Data @NoArgsConstructor
public class City {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String name;
}

// Theater
@Entity @Data @NoArgsConstructor
public class Theater {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name, address;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "city_id") private City city;
}

// Screen
@Entity @Data @NoArgsConstructor
public class Screen {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    private int totalSeats;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "theater_id") private Theater theater;
}

// Seat — type enum: REGULAR, PREMIUM
@Entity @Data @NoArgsConstructor
public class Seat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String row;
    private int number;
    @Enumerated(EnumType.STRING) private SeatType type;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "screen_id") private Screen screen;
    public enum SeatType { REGULAR, PREMIUM }
}
```

- [ ] Create repositories (extend `JpaRepository`). Add to `ScreenRepository`:

```java
List<Screen> findByTheaterId(Long theaterId);
```

Add to `SeatRepository`:
```java
List<Seat> findByScreenId(Long screenId);
```

- [ ] Create `TheaterService` with methods: `createCity`, `createTheater`, `createScreen`, `addSeatsToScreen`, `getCitiesWithTheaters`. Throw `AppException(NOT_FOUND)` for missing parent entities.

- [ ] Create admin controllers under `/api/admin/`:

```java
@RestController @RequestMapping("/api/admin") @RequiredArgsConstructor
public class CityController {
    private final TheaterService theaterService;
    @PostMapping("/cities") public ResponseEntity<ApiResponse<CityResponse>> create(@Valid @RequestBody CityRequest req) { ... }
    @GetMapping("/cities") public ResponseEntity<ApiResponse<List<CityResponse>>> list() { ... }
}
```

Similarly `TheaterController` for `POST /api/admin/theaters` and `POST /api/admin/theaters/{id}/screens`.

- [ ] Public endpoint `GET /api/cities` and `GET /api/cities/{id}/theaters` — no auth required (configured in SecurityConfig).

- [ ] Create `Movie` entity (`id, title, durationMinutes, genre`), `MovieRepository`, `MovieService`, `MovieController` with `POST /api/admin/movies` and `GET /api/movies`.

- [ ] Write `TheaterServiceTest` — mock repos, test city/theater/screen creation and NOT_FOUND cases.

- [ ] `./mvnw test -Dtest=TheaterServiceTest` — expect PASS.

- [ ] `git commit -m "feat: theater and movie domains with admin + public endpoints"`

---

### Task 5: Pricing Domain

**Files:**
- Create: `pricing/model/{PricingTier,DiscountCode,RefundPolicy,RefundPolicyTier}.java`
- Create: `pricing/repository/*Repository.java`
- Create: `pricing/service/{PricingService,DiscountService,RefundService}.java`
- Create: `pricing/controller/PricingController.java`

- [ ] Create entities:

```java
// PricingTier — tier_type: SEAT_REGULAR, SEAT_PREMIUM, DAY_WEEKEND
@Entity @Data @NoArgsConstructor
public class PricingTier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Enumerated(EnumType.STRING) @Column(unique = true) private TierType tierType;
    private BigDecimal multiplier;
    public enum TierType { SEAT_REGULAR, SEAT_PREMIUM, DAY_WEEKEND }
}

// DiscountCode
@Entity @Data @NoArgsConstructor
public class DiscountCode {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true) private String code;
    @Enumerated(EnumType.STRING) private DiscountType type;
    private BigDecimal value;
    private int usageLimit;
    private int usedCount;
    private LocalDateTime expiresAt;
    public enum DiscountType { PERCENTAGE, FLAT }
}

// RefundPolicy + RefundPolicyTier (one-to-many)
@Entity @Data @NoArgsConstructor
public class RefundPolicy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne @JoinColumn(name = "show_id") private Show show;
    @OneToMany(mappedBy = "refundPolicy", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("hoursBeforeShow DESC")
    private List<RefundPolicyTier> tiers = new ArrayList<>();
}

@Entity @Data @NoArgsConstructor
public class RefundPolicyTier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne @JoinColumn(name = "refund_policy_id") private RefundPolicy refundPolicy;
    private int hoursBeforeShow;
    private int refundPercentage;
}
```

- [ ] Create `PricingTierRepository` with `Optional<PricingTier> findByTierType(TierType type)`.

- [ ] Create `DiscountCodeRepository` with:
```java
Optional<DiscountCode> findByCode(String code);
@Modifying @Query("UPDATE DiscountCode d SET d.usedCount = d.usedCount + 1 WHERE d.id = :id AND d.usedCount < d.usageLimit")
int incrementUsedCount(@Param("id") Long id);
```

- [ ] Create `RefundPolicyRepository` with `Optional<RefundPolicy> findByShowId(Long showId)`.

- [ ] Create `PricingService.computePrice(BigDecimal basePrice, Seat.SeatType seatType, LocalDateTime showTime)`:

```java
public BigDecimal computePrice(BigDecimal basePrice, Seat.SeatType seatType, LocalDateTime showTime) {
    TierType seatTier = seatType == Seat.SeatType.PREMIUM ? TierType.SEAT_PREMIUM : TierType.SEAT_REGULAR;
    BigDecimal seatMultiplier = pricingTierRepository.findByTierType(seatTier)
        .map(PricingTier::getMultiplier).orElse(BigDecimal.ONE);
    DayOfWeek day = showTime.getDayOfWeek();
    BigDecimal weekendMultiplier = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY)
        ? pricingTierRepository.findByTierType(TierType.DAY_WEEKEND)
            .map(PricingTier::getMultiplier).orElse(BigDecimal.ONE)
        : BigDecimal.ONE;
    return basePrice.multiply(seatMultiplier).multiply(weekendMultiplier).setScale(2, RoundingMode.HALF_UP);
}
```

- [ ] Create `DiscountService.apply(DiscountCode code, BigDecimal total)`:

```java
public BigDecimal apply(DiscountCode code, BigDecimal total) {
    if (code.getExpiresAt() != null && code.getExpiresAt().isBefore(LocalDateTime.now()))
        throw new AppException(HttpStatus.BAD_REQUEST, "Discount code has expired");
    return switch (code.getType()) {
        case PERCENTAGE -> total.multiply(BigDecimal.ONE.subtract(code.getValue().divide(BigDecimal.valueOf(100))))
            .setScale(2, RoundingMode.HALF_UP).max(BigDecimal.ZERO);
        case FLAT -> total.subtract(code.getValue()).max(BigDecimal.ZERO);
    };
}
```

- [ ] Create `RefundService.computeRefund(RefundPolicy policy, BigDecimal totalAmount, LocalDateTime showTime)`:

```java
public BigDecimal computeRefund(RefundPolicy policy, BigDecimal totalAmount, LocalDateTime showTime) {
    if (policy == null) return BigDecimal.ZERO;
    long hoursUntilShow = ChronoUnit.HOURS.between(LocalDateTime.now(), showTime);
    // tiers are ordered DESC by hoursBeforeShow
    return policy.getTiers().stream()
        .filter(t -> hoursUntilShow >= t.getHoursBeforeShow())
        .findFirst()
        .map(t -> totalAmount.multiply(BigDecimal.valueOf(t.getRefundPercentage()))
            .divide(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP))
        .orElse(BigDecimal.ZERO);
}
```

- [ ] Create `PricingController` (ADMIN):
  - `POST /api/admin/pricing-tiers` — upsert a PricingTier
  - `POST /api/admin/discount-codes` — create DiscountCode
  - `PUT /api/admin/discount-codes/{id}` — update DiscountCode
  - `POST /api/admin/shows/{showId}/refund-policy` — set RefundPolicy for a show

- [ ] Write unit tests:

```java
// PricingServiceTest — mock PricingTierRepository
@Test void premiumWeekendSeat_stacksMultipliers() {
    // SEAT_PREMIUM multiplier = 1.5, DAY_WEEKEND multiplier = 1.2, base = 200
    // expect 200 * 1.5 * 1.2 = 360.00
}

// DiscountServiceTest
@Test void percentageDiscount_appliesCorrectly() { /* 20% off 500 = 400 */ }
@Test void flatDiscount_doesNotGoBelowZero() { /* FLAT 600 off 500 = 0 */ }
@Test void expiredCode_throwsBadRequest() { /* expires yesterday */ }

// RefundServiceTest
@Test void over24h_returns100Percent() { }
@Test void between4and24h_returns50Percent() { }
@Test void under4h_returns0Percent() { }
@Test void noPolicy_returns0() { }
```

- [ ] `./mvnw test -Dtest=PricingServiceTest,DiscountServiceTest,RefundServiceTest` — expect PASS.

- [ ] `git commit -m "feat: pricing tiers, discount codes, refund policies"`

---

### Task 6: Show Domain

**Files:**
- Create: `show/model/Show.java`
- Create: `show/model/ShowSeat.java`
- Create: `show/repository/{Show,ShowSeat}Repository.java`
- Create: `show/service/ShowService.java`
- Create: `show/controller/ShowController.java`

- [ ] Create `Show` entity:

```java
@Entity @Data @NoArgsConstructor
public class Show {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "movie_id") private Movie movie;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "screen_id") private Screen screen;
    private LocalDateTime startTime, endTime;
    @Enumerated(EnumType.STRING) private ShowStatus status;
    private BigDecimal basePrice;
    public enum ShowStatus { ACTIVE, CANCELLED }
}
```

- [ ] Create `ShowSeat` entity — note the `@Version` field:

```java
@Entity @Data @NoArgsConstructor
@Table(name = "show_seat", indexes = {
    @Index(name = "idx_show_seat_show_status", columnList = "show_id, status"),
    @Index(name = "idx_show_seat_hold_expires", columnList = "status, hold_expires_at")
})
public class ShowSeat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "show_id") private Show show;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "seat_id") private Seat seat;
    @Enumerated(EnumType.STRING) private SeatStatus status;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "held_by_user_id") private User heldByUser;
    private LocalDateTime holdExpiresAt;
    private BigDecimal price;
    @Version private Long version;   // optimistic lock

    public enum SeatStatus { AVAILABLE, HELD, BOOKED }
}
```

- [ ] Create `ShowSeatRepository`:

```java
public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {
    List<ShowSeat> findByShowId(Long showId);
    List<ShowSeat> findByIdInAndShowId(List<Long> ids, Long showId);

    @Modifying @Query("""
        UPDATE ShowSeat s SET s.status = 'AVAILABLE', s.heldByUser = null, s.holdExpiresAt = null
        WHERE s.status = 'HELD' AND s.holdExpiresAt < :now
        """)
    int releaseExpiredHolds(@Param("now") LocalDateTime now);
}
```

- [ ] Create `ShowRepository`:

```java
public interface ShowRepository extends JpaRepository<Show, Long> {
    @Query("SELECT s FROM Show s WHERE (:cityId IS NULL OR s.screen.theater.city.id = :cityId) " +
           "AND (:movieId IS NULL OR s.movie.id = :movieId) " +
           "AND (:date IS NULL OR CAST(s.startTime AS date) = :date) " +
           "AND s.status = 'ACTIVE'")
    List<Show> findByFilters(@Param("cityId") Long cityId, @Param("movieId") Long movieId,
                              @Param("date") LocalDate date);
}
```

- [ ] Create `ShowService.createShow(ShowRequest req)` — in one `@Transactional`:
  1. Look up Movie and Screen, validate they exist
  2. Save the Show
  3. Load all Seats for the screen
  4. For each seat, call `pricingService.computePrice(req.basePrice, seat.type, req.startTime)`, create ShowSeat with status=AVAILABLE
  5. Batch save all ShowSeats

- [ ] Add `ShowService.getShowSeats(Long showId)` — returns list of `ShowSeatResponse` (id, row, number, seatType, status, price). Never exposes `heldByUser`.

- [ ] Create `ShowController`:
  - `POST /api/admin/shows` — ADMIN, calls `showService.createShow`
  - `GET /api/shows` — public, accepts `?cityId=&movieId=&date=`
  - `GET /api/shows/{showId}/seats` — public, returns seat map

- [ ] Write `ShowServiceTest` — test price computation integration in createShow, verify correct ShowSeat count.

- [ ] `./mvnw test -Dtest=ShowServiceTest` — expect PASS.

- [ ] `git commit -m "feat: show domain with ShowSeat @Version optimistic lock"`

---

### Task 7: Payment + Notifications

**Files:**
- Create: `payment/model/Payment.java`
- Create: `payment/repository/PaymentRepository.java`
- Create: `payment/service/MockPaymentService.java`
- Create: `notification/event/{BookingConfirmedEvent,BookingCancelledEvent,BookingFailedEvent}.java`
- Create: `notification/model/Notification.java`
- Create: `notification/repository/NotificationRepository.java`
- Create: `notification/service/NotificationService.java`

- [ ] Create `Payment` entity:

```java
@Entity @Data @NoArgsConstructor
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne @JoinColumn(name = "booking_id") private Booking booking;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING) private PaymentStatus status;
    private String transactionId;
    private LocalDateTime createdAt;
    public enum PaymentStatus { PENDING, SUCCESS, FAILED, REFUNDED }
}
```

- [ ] Create `MockPaymentService`:

```java
@Service
public class MockPaymentService {

    public Payment charge(Booking booking, BigDecimal amount) {
        Payment p = new Payment();
        p.setBooking(booking); p.setAmount(amount);
        p.setCreatedAt(LocalDateTime.now());
        boolean success = Math.random() < 0.95;
        p.setStatus(success ? Payment.PaymentStatus.SUCCESS : Payment.PaymentStatus.FAILED);
        p.setTransactionId(success ? UUID.randomUUID().toString() : null);
        return p;
    }

    public void refund(Payment payment, BigDecimal refundAmount) {
        payment.setStatus(Payment.PaymentStatus.REFUNDED);
    }
}
```

- [ ] Create events (simple POJOs with `@Getter`):

```java
public class BookingConfirmedEvent {
    private final Booking booking;
    public BookingConfirmedEvent(Booking booking) { this.booking = booking; }
    public Booking getBooking() { return booking; }
}
// BookingCancelledEvent and BookingFailedEvent — same pattern
```

- [ ] Create `Notification` entity: `id, type (String), recipientEmail, message, sentAt`.

- [ ] Create `NotificationService`:

```java
@Service @RequiredArgsConstructor @Slf4j
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher publisher;

    @EventListener @Async
    public void onConfirmed(BookingConfirmedEvent event) {
        sendNotification("BOOKING_CONFIRMED",
            event.getBooking().getUser().getEmail(),
            "Your booking #" + event.getBooking().getId() + " is confirmed.");
    }

    @EventListener @Async
    public void onCancelled(BookingCancelledEvent event) {
        sendNotification("BOOKING_CANCELLED",
            event.getBooking().getUser().getEmail(),
            "Your booking #" + event.getBooking().getId() + " has been cancelled.");
    }

    @EventListener @Async
    public void onFailed(BookingFailedEvent event) {
        sendNotification("BOOKING_FAILED",
            event.getBooking().getUser().getEmail(),
            "Payment failed for booking #" + event.getBooking().getId() + ".");
    }

    private void sendNotification(String type, String email, String message) {
        log.info("[NOTIFICATION] {} → {}: {}", type, email, message);
        Notification n = new Notification();
        n.setType(type); n.setRecipientEmail(email);
        n.setMessage(message); n.setSentAt(LocalDateTime.now());
        notificationRepository.save(n);
    }
}
```

- [ ] `git commit -m "feat: mock payment service and async notifications"`

---

### Task 8: Booking — Hold

**Files:**
- Create: `booking/model/{Booking,BookingSeat}.java`
- Create: `booking/repository/{Booking,BookingSeat}Repository.java`
- Create: `booking/service/BookingService.java` (holdSeats method)
- Create: `booking/controller/BookingController.java`

- [ ] Create `Booking` entity:

```java
@Entity @Data @NoArgsConstructor
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id") private User user;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "show_id") private Show show;
    @Enumerated(EnumType.STRING) private BookingStatus status;
    private BigDecimal totalAmount;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "discount_code_id") private DiscountCode discountCode;
    private LocalDateTime createdAt;
    public enum BookingStatus { PENDING, CONFIRMED, CANCELLED }
}
```

- [ ] Create `BookingSeat`: `id, booking (FK), showSeat (FK)`.

- [ ] Add to `BookingRepository`:

```java
List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);
Optional<Booking> findByIdAndUserId(Long id, Long userId);
boolean existsByUserIdAndShowIdAndStatus(Long userId, Long showId, BookingStatus status);
```

- [ ] Create `BookingService.holdSeats(HoldRequest req, User user)` with `@Retryable`:

```java
@Retryable(
    retryFor = OptimisticLockException.class,
    maxAttempts = 3,
    backoff = @Backoff(delay = 50)
)
@Transactional
public HoldResponse holdSeats(HoldRequest req, User user) {
    Show show = showRepository.findById(req.getShowId())
        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Show not found"));
    if (show.getStatus() != Show.ShowStatus.ACTIVE)
        throw new AppException(HttpStatus.BAD_REQUEST, "Show is not active");
    if (bookingRepository.existsByUserIdAndShowIdAndStatus(user.getId(), req.getShowId(), BookingStatus.PENDING))
        throw new AppException(HttpStatus.CONFLICT, "You already have a pending booking for this show");

    List<ShowSeat> seats = showSeatRepository.findByIdInAndShowId(req.getSeatIds(), req.getShowId());
    if (seats.size() != req.getSeatIds().size())
        throw new AppException(HttpStatus.BAD_REQUEST, "One or more seat IDs are invalid");

    List<ShowSeat> unavailable = seats.stream()
        .filter(s -> s.getStatus() != ShowSeat.SeatStatus.AVAILABLE).toList();
    if (!unavailable.isEmpty())
        throw new AppException(HttpStatus.CONFLICT, "Seat(s) no longer available: " +
            unavailable.stream().map(s -> s.getSeat().getRow() + s.getSeat().getNumber()).toList());

    LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(holdDurationMinutes);
    seats.forEach(s -> {
        s.setStatus(ShowSeat.SeatStatus.HELD);
        s.setHeldByUser(user);
        s.setHoldExpiresAt(expiresAt);
    });
    showSeatRepository.saveAll(seats); // triggers @Version check

    BigDecimal total = seats.stream().map(ShowSeat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
    Booking booking = new Booking();
    booking.setUser(user); booking.setShow(show);
    booking.setStatus(BookingStatus.PENDING);
    booking.setTotalAmount(total); booking.setCreatedAt(LocalDateTime.now());
    bookingRepository.save(booking);

    seats.forEach(s -> {
        BookingSeat bs = new BookingSeat();
        bs.setBooking(booking); bs.setShowSeat(s);
        bookingSeatRepository.save(bs);
    });
    return new HoldResponse(booking.getId(), req.getSeatIds(), expiresAt, total);
}

@Recover
public HoldResponse recoverHold(OptimisticLockException ex, HoldRequest req, User user) {
    throw new AppException(HttpStatus.CONFLICT, "Seat(s) no longer available after retries");
}
```

- [ ] Inject `@Value("${seat.hold.duration-minutes:10}") int holdDurationMinutes` in `BookingService`.

- [ ] Create `HoldRequest` (`@NotNull showId, @NotEmpty @Size(min=1,max=10) List<Long> seatIds`) and `HoldResponse` (`bookingId, seatIds, holdExpiresAt, totalAmount`).

- [ ] Create `BookingController`:

```java
@RestController @RequestMapping("/api/bookings") @RequiredArgsConstructor
public class BookingController {
    private final BookingService bookingService;

    @PostMapping("/hold")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<HoldResponse>> hold(
            @Valid @RequestBody HoldRequest req,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.ok(bookingService.holdSeats(req, user)));
    }
}
```

- [ ] Write `BookingServiceTest.holdSeats`:
  - Happy path: 2 seats held, booking PENDING
  - Seat unavailable: throws 409
  - Invalid seat ID: throws 400
  - Inactive show: throws 400

- [ ] `./mvnw test -Dtest=BookingServiceTest#holdSeats*` — expect PASS.

- [ ] `git commit -m "feat: booking hold with optimistic locking and @Retryable"`

---

### Task 9: Booking — Confirm + Cancel + History

**Files:**
- Modify: `booking/service/BookingService.java`
- Modify: `booking/controller/BookingController.java`

- [ ] Add `BookingService.confirmBooking(Long bookingId, ConfirmRequest req, User user)`:

```java
@Transactional
public BookingResponse confirmBooking(Long bookingId, ConfirmRequest req, User user) {
    Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.PENDING)
        throw new AppException(HttpStatus.BAD_REQUEST, "Booking is not in PENDING state");

    List<ShowSeat> seats = bookingSeatRepository.findByBookingId(bookingId)
        .stream().map(BookingSeat::getShowSeat).toList();
    boolean anyExpired = seats.stream().anyMatch(s ->
        s.getHoldExpiresAt() != null && s.getHoldExpiresAt().isBefore(LocalDateTime.now()));
    if (anyExpired) {
        releaseSeats(seats);
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        throw new AppException(HttpStatus.CONFLICT, "Hold has expired. Please start over.");
    }

    BigDecimal total = booking.getTotalAmount();
    if (req.getDiscountCode() != null) {
        DiscountCode code = discountCodeRepository.findByCode(req.getDiscountCode())
            .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Invalid discount code"));
        int updated = discountCodeRepository.incrementUsedCount(code.getId());
        if (updated == 0)
            throw new AppException(HttpStatus.CONFLICT, "Discount code is exhausted");
        total = discountService.apply(code, total);
        booking.setDiscountCode(code);
        booking.setTotalAmount(total);
    }

    Payment payment = mockPaymentService.charge(booking, total);
    paymentRepository.save(payment);

    if (payment.getStatus() == Payment.PaymentStatus.SUCCESS) {
        seats.forEach(s -> s.setStatus(ShowSeat.SeatStatus.BOOKED));
        showSeatRepository.saveAll(seats);
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
        eventPublisher.publishEvent(new BookingConfirmedEvent(booking));
    } else {
        releaseSeats(seats);
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        eventPublisher.publishEvent(new BookingFailedEvent(booking));
        throw new AppException(HttpStatus.PAYMENT_REQUIRED, "Payment failed. Seats released.");
    }
    return toBookingResponse(booking, payment);
}

private void releaseSeats(List<ShowSeat> seats) {
    seats.forEach(s -> { s.setStatus(ShowSeat.SeatStatus.AVAILABLE); s.setHeldByUser(null); s.setHoldExpiresAt(null); });
    showSeatRepository.saveAll(seats);
}
```

- [ ] Add `BookingService.cancelBooking(Long bookingId, User user)`:

```java
@Transactional
public BookingResponse cancelBooking(Long bookingId, User user) {
    Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.CONFIRMED)
        throw new AppException(HttpStatus.BAD_REQUEST, "Only CONFIRMED bookings can be cancelled");

    Payment payment = paymentRepository.findByBookingId(bookingId)
        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Payment record not found"));

    RefundPolicy policy = refundPolicyRepository.findByShowId(booking.getShow().getId()).orElse(null);
    BigDecimal refundAmount = refundService.computeRefund(policy, booking.getTotalAmount(),
        booking.getShow().getStartTime());

    mockPaymentService.refund(payment, refundAmount);
    paymentRepository.save(payment);

    List<ShowSeat> seats = bookingSeatRepository.findByBookingId(bookingId)
        .stream().map(BookingSeat::getShowSeat).toList();
    releaseSeats(seats);

    booking.setStatus(BookingStatus.CANCELLED);
    bookingRepository.save(booking);
    eventPublisher.publishEvent(new BookingCancelledEvent(booking));
    return toBookingResponse(booking, payment);
}
```

- [ ] Add `BookingService.getHistory(User user)` and `BookingService.getBooking(Long id, User user)`.

- [ ] Add to `BookingController`:

```java
@PostMapping("/{id}/confirm")
@PreAuthorize("hasRole('CUSTOMER')")
public ResponseEntity<ApiResponse<BookingResponse>> confirm(@PathVariable Long id,
        @RequestBody ConfirmRequest req, @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(ApiResponse.ok(bookingService.confirmBooking(id, req, user)));
}

@DeleteMapping("/{id}")
@PreAuthorize("hasRole('CUSTOMER')")
public ResponseEntity<ApiResponse<BookingResponse>> cancel(@PathVariable Long id,
        @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(ApiResponse.ok(bookingService.cancelBooking(id, user)));
}

@GetMapping
@PreAuthorize("hasRole('CUSTOMER')")
public ResponseEntity<ApiResponse<List<BookingResponse>>> history(@AuthenticationPrincipal User user) {
    return ResponseEntity.ok(ApiResponse.ok(bookingService.getHistory(user)));
}

@GetMapping("/{id}")
@PreAuthorize("hasRole('CUSTOMER')")
public ResponseEntity<ApiResponse<BookingResponse>> get(@PathVariable Long id,
        @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(ApiResponse.ok(bookingService.getBooking(id, user)));
}
```

- [ ] Add `ConfirmRequest` (`String discountCode` — optional) and `BookingResponse` (`id, showId, movieTitle, seats, status, totalAmount, paymentStatus, transactionId`).

- [ ] Add to `BookingServiceTest`: confirm happy path, confirm with expired hold (409), cancel with full refund, cancel with partial refund.

- [ ] `./mvnw test -Dtest=BookingServiceTest` — expect PASS.

- [ ] `git commit -m "feat: booking confirm and cancel with payment + refund"`

---

### Task 10: Hold Expiry Scheduler

**Files:**
- Create: `show/service/HoldExpiryScheduler.java`

- [ ] Create `HoldExpiryScheduler`:

```java
@Component @RequiredArgsConstructor @Slf4j
public class HoldExpiryScheduler {
    private final ShowSeatRepository showSeatRepository;

    @Scheduled(fixedDelayString = "${seat.hold.cleanup-interval-ms:60000}")
    @Transactional
    public void releaseExpiredHolds() {
        int released = showSeatRepository.releaseExpiredHolds(LocalDateTime.now());
        if (released > 0) log.info("Released {} expired seat holds", released);
    }
}
```

- [ ] Add `@EnableScheduling` to `MovieBookingApplication.java`.

- [ ] `git commit -m "feat: scheduled job to release expired seat holds"`

---

### Task 11: Integration Tests

**Files:**
- Create: `src/test/resources/application-test.properties`
- Create: `integration/ConcurrentBookingTest.java`
- Create: `integration/FullBookingFlowTest.java`

- [ ] Create `application-test.properties`:

```properties
spring.jpa.hibernate.ddl-auto=create-drop
seat.hold.duration-minutes=10
```

- [ ] Create base `AbstractIntegrationTest`:

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
public abstract class AbstractIntegrationTest {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("moviebooking_test").withUsername("test").withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
}
```

- [ ] Write `ConcurrentBookingTest`:

```java
@Test
void twoUsersBookSameSeat_onlyOneSucceeds() throws Exception {
    // Setup: create show with 1 seat, 2 customer users
    // Act: submit 2 concurrent hold requests via ExecutorService (2 threads)
    // Assert: exactly 1 SUCCESS (HTTP 200), exactly 1 CONFLICT (HTTP 409 or OptimisticLockException)
    ExecutorService pool = Executors.newFixedThreadPool(2);
    List<Future<Integer>> results = new ArrayList<>();
    for (User user : List.of(customer1, customer2)) {
        results.add(pool.submit(() -> {
            try {
                bookingService.holdSeats(new HoldRequest(show.getId(), List.of(seat.getId())), user);
                return 200;
            } catch (AppException e) {
                return e.getStatus().value();
            }
        }));
    }
    pool.shutdown(); pool.awaitTermination(10, TimeUnit.SECONDS);
    long successes = results.stream().map(f -> { try { return f.get(); } catch (Exception e) { return 500; }})
        .filter(code -> code == 200).count();
    assertEquals(1, successes, "Exactly one booking should succeed");
}
```

- [ ] Write `FullBookingFlowTest`:

```java
@Test
void holdConfirmCancel_fullFlow() {
    // 1. Hold 2 seats
    HoldResponse hold = bookingService.holdSeats(req, customer);
    assertNotNull(hold.getBookingId());

    // 2. Confirm with discount code
    // Seed a discount code with 100% usage remaining
    BookingResponse confirmed = bookingService.confirmBooking(hold.getBookingId(),
        new ConfirmRequest("SAVE20"), customer);
    assertEquals(BookingStatus.CONFIRMED, confirmed.getStatus());

    // 3. Cancel — verify refund computed per policy
    BookingResponse cancelled = bookingService.cancelBooking(confirmed.getId(), customer);
    assertEquals(BookingStatus.CANCELLED, cancelled.getStatus());
    // Verify ShowSeat status returned to AVAILABLE
    showSeatRepository.findByIdInAndShowId(hold.getSeatIds(), show.getId())
        .forEach(s -> assertEquals(ShowSeat.SeatStatus.AVAILABLE, s.getStatus()));
}

@Test
void discountCodeExhaustion_concurrentConfirms_onlyOneApplied() throws Exception {
    // Seed a discount code with usageLimit=1
    // Hold 2 separate bookings (different seats, same show, 2 different users)
    // Concurrently confirm both with same discount code
    // Assert exactly 1 confirm succeeds, other gets 409 "Discount code is exhausted"
}
```

- [ ] `./mvnw test -Dtest=ConcurrentBookingTest,FullBookingFlowTest` — expect PASS.

- [ ] `git commit -m "test: integration tests for concurrent booking and full flow"`

---

### Task 12: README

**Files:**
- Create: `README.md`
- Create: `AGENTS.md`

- [ ] Write `README.md` covering:
  - Project overview (2-3 sentences)
  - Tech stack with versions
  - How to run locally (prerequisite: PostgreSQL 16 running on port 5432)
  - How to run tests (`./mvnw test`)
  - API overview table (method, path, auth, description) for all endpoints
  - Assumptions section (copy from spec, numbered)
  - Design decisions: why optimistic locking, why DB-based holds, why mock payment

- [ ] Write `AGENTS.md` documenting the AI workflow used (brainstorming → design spec → implementation plan → subagent execution).

- [ ] `git commit -m "docs: README with setup, API reference, and assumptions"`

---

## Self-Review

**Spec coverage check:**

| Spec requirement | Task |
|---|---|
| Multiple cities/theaters/screens | Task 4 |
| Seat-level booking with status | Task 6 |
| Time-bound holds with auto-release | Task 8 + Task 10 |
| Multiple pricing tiers (REGULAR, PREMIUM, WEEKEND) | Task 5 |
| Discount codes (PERCENTAGE, FLAT) | Task 5 |
| Payment + confirmation | Task 9 |
| Refunds on cancellation per configurable policy | Task 9 |
| Concurrent booking protection (no double-allocation) | Task 8 (@Retryable) + Task 11 |
| Async notifications (non-blocking) | Task 7 |
| Admin role: manage catalog + policies | Tasks 4–6 |
| Customer role: browse, book, cancel, history | Tasks 6, 8–9 |
| Input validation | All controllers (@Valid) |
| Unit tests | Tasks 3–9 |
| Integration tests | Task 11 |

**No gaps found.**

**Type consistency check:**
- `ShowSeat.SeatStatus` enum used consistently: AVAILABLE / HELD / BOOKED
- `Booking.BookingStatus`: PENDING / CONFIRMED / CANCELLED
- `PricingTier.TierType`: SEAT_REGULAR / SEAT_PREMIUM / DAY_WEEKEND (matches spec)
- `holdSeats` method signature consistent between service, controller, and test
- `releaseExpiredHolds(@Param("now") LocalDateTime now)` — matches repository JPQL query
