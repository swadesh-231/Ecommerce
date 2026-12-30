# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Stack

Spring Boot 4.1.1 REST backend for an e-commerce app. Java 21 (Gradle toolchain), Gradle wrapper, Spring Data JPA on PostgreSQL, Spring Security (+ OAuth2 client), Bean Validation, Lombok, MapStruct, JWT access/refresh tokens (jjwt), ImageKit for image storage, Razorpay for online payment.

## Commands

```bash
./gradlew bootRun                     # run the app (needs .env / env vars, see below)
./gradlew build                       # compile + test + package
./gradlew compileJava                 # quick compile check
./gradlew test                        # all tests (JUnit 5)
./gradlew test --tests 'com.ecommerce.EcommerceApplicationTests'            # one class
./gradlew test --tests 'com.ecommerce.EcommerceApplicationTests.contextLoads' # one method
```

There is no linter or formatter configured. Tests run on in-memory H2 with dummy settings from `src/test/resources/config/application.yaml`, so they need no database or `.env`.

## Configuration and secrets

- `EcommerceApplication.main` calls `EnvConfig.load()` **before** Spring starts. It reads `.env` from the working directory (via java-dotenv) and copies each entry into a JVM system property, unless a real env var or system property with that name already exists. Real env vars therefore win over `.env`.
- `src/main/resources/application.yaml` references only placeholders: `DB_URL` (the JDBC URL, with credentials included since there are no separate username/password keys), `JWT_ACCESS_SECRET`/`JWT_ACCESS_EXPIRATION`, `JWT_REFRESH_SECRET`/`JWT_REFRESH_EXPIRATION`, `IMAGEKIT_PUBLIC_KEY`/`IMAGEKIT_PRIVATE_KEY`/`IMAGEKIT_URL_ENDPOINT`, `RAZORPAY_KEY_ID`/`RAZORPAY_KEY_SECRET`/`RAZORPAY_WEBHOOK_SECRET`, `APP_ADMIN_EMAIL`/`APP_ADMIN_PASSWORD`, `APP_SELLER_EMAIL`/`APP_SELLER_PASSWORD`, `APP_DELIVERY_EMAIL`/`APP_DELIVERY_PASSWORD`, `FRONTEND_URL` (the allowed CORS origin). `APP_COOKIE_SECURE` (default `true`) and `APP_COOKIE_SAME_SITE` (default `Strict`) are optional.
- `.env` and `.claude/` are gitignored.
- `spring.jpa.hibernate.ddl-auto: create-drop`: there are no migrations. Hibernate creates the schema from the entities on startup and drops it on shutdown, so no data survives a restart.
- Multipart uploads are capped at 10MB.

## Architecture

Package root is `com.ecommerce`. It is layered by type: `controller/`, `service/` (+ `service/impl/`), `repository/`, `entity/` (+ `entity/enums/`), `dto/`, `mapper/`, `exception/`, `config/`, `lib/` (`AuthUtil`, the logged-in `User`) and `security/` (config, JWT filter/service, `UserDetails`, `AuthService`).

**Web and security:** every URL is prefixed with `server.servlet.context-path` (`/api/v1`), so controller mappings and security matchers leave it out. `/auth/**` (register, login, refresh, logout), `GET /public/**`, `GET /actuator/health`, `GET /ws` and `POST /webhooks/razorpay` are public (the webhook is authenticated by its `X-Razorpay-Signature`), everything else needs a `Bearer` access token. `/admin/**` needs `ADMIN`, `/seller/**` needs `SELLER` and `/delivery-partner/**` needs `DELIVERY_PARTNER`. The token subject is the user's email, and authorities are `ROLE_<name>`, one per role. Self-registration always assigns `CUSTOMER`; the other roles only come from startup seeding.

**Refresh token:** it travels only in the `refreshToken` cookie, never in a request or response body. `security/cookie/RefreshTokenCookieService` is the only place the cookie is built and cleared; its path is the context path plus `/auth`. `/auth/refresh` returns a new access token and leaves the cookie alone (no rotation), and logout clears it without revoking the token.

**Mappers:** MapStruct interfaces with `componentModel = "spring"` and `unmappedTargetPolicy = ERROR`. Map between entities and DTOs there, not by hand in services.

**DTOs:** records in the single `dto` package (no sub-packages), named `<Name>Request` / `<Name>Response` with no `Dto` suffix. Validation annotations go on request components, custom constraints and their validators live in the `validators` package, paginated results use `dto/PageResponse<T>`, and not-found/API errors are returned as `dto/ApiResponse<T>` with `ApiError` (the validation handler still returns a field-to-message map).

**Domain model (JPA entities, all with `IDENTITY` Long ids named `<entity>Id`):**
- `User` (`users`) has a set of `Role`s (`CUSTOMER`, `SELLER`, `ADMIN`, `DELIVERY_PARTNER`) in the `user_role` table, plus `imageUrl`/`imageFileId` for an ImageKit profile image. It owns `addresses` (1:N), `products` (1:N, as the seller via `Product.user` → `seller_id`) and `cart` (1:1).
- `Product` belongs to a `Category` and a seller `User`, and stores `price`, `discount` and `specialPrice` as `BigDecimal`.
- `Cart` → `CartItem` (snapshot `productPrice`/`discount`), with `orphanRemoval` on items.
- `Order` → `OrderItem` (snapshot `orderedProductPrice`). An order links to the customer `User`, an `Address` and a 1:1 `Payment` (Payment is the inverse side, `mappedBy = "payment"`). `Order.orderStatus` is an `OrderStatus` enum that only moves forward (or to `CANCELLED`, which restocks). `PENDING` means an online payment is awaited: only the payment code moves it to `ACCEPTED`.
- `CASH_ON_DELIVERY` orders start at `ACCEPTED`. `CARD`, `UPI` and `WALLET` orders start at `PENDING` and are paid through Razorpay. `Payment.paymentStatus` tracks the money and the `pg*` fields hold the gateway ids (`pgOrderId` is unique).

**Entity conventions:** use Lombok `@Getter/@Setter/@NoArgsConstructor/@AllArgsConstructor` (never `@Data` on entities). All entities override `equals` (id-based, null-safe) and `hashCode` (class-based constant) to stay safe in Hibernate collections; follow that pattern for new entities. `@ManyToOne` and owning `@OneToOne` associations are `LAZY`. A hand-written constructor on an entity with `@Builder.Default` fields must call `this()`, or the defaults are lost. Money is always `BigDecimal`.

**Startup seeding:** `config/DataInitializer` is a `CommandLineRunner` that seeds the ADMIN, SELLER and DELIVERY_PARTNER accounts from `app.admin.*` / `app.seller.*` / `app.delivery-partner.*`. Emails are trimmed and lowercased, and passwords are encoded with an injected `PasswordEncoder`.

**Payments:** `PaymentServiceImpl` holds the rules and `RazorpayServiceImpl` is the only class that touches the SDK.
- Stock is taken and the cart emptied when the order is placed. `UnpaidOrderScheduler` cancels and restocks orders still `PENDING` after `AppConstants.UNPAID_ORDER_TIMEOUT` (15 minutes).
- `/orders/{orderId}/payment/verify` and the webhook can arrive in either order or twice. Every payment change happens after `findWithLockByOrderId`, and a `SUCCESS` payment is never downgraded.
- Before the lock, read through projections (`findPaymentSummary`), not entities: open-in-view would hand the locked query the stale copy.
- Razorpay HTTP calls stay outside database transactions.

**Delivery:** `DeliveryServiceImpl` holds the rules.
- `PaymentServiceImpl.recordCapture` creates the `Delivery` when an order moves from `PENDING` to `ACCEPTED`; cash on delivery orders get none. `Delivery` owns the link to `Order`, which has no field for it.
- `Delivery.status` is separate from `Order.orderStatus` and only moves one step at a time. `PICKED_UP` and `DELIVERED` move the order forward, and `OrderServiceImpl.updateStatus` closes the delivery on `CANCELLED` or `DELIVERED`.
- Every delivery change locks the order row (`findWithLockByOrderId`) before loading the `Delivery`.
- `DeliveryResponse` carries no customer details; only the assigned partner of an active delivery gets `DeliveryDetailResponse`.
- `DeliveryNotifier` sends to `/topic/deliveries/available` after commit. STOMP clients are authenticated on `CONNECT` by `security/websocket/StompAuthInterceptor`, not by the HTTP filter.

**ImageKit:** `config/ImageKitConfig` exposes an `ImageKitClient` bean built from the private key.
