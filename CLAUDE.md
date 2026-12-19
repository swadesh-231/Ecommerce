# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Stack

Spring Boot 4.1.1 REST backend for an e-commerce app. Java 21 (Gradle toolchain), Gradle wrapper, Spring Data JPA on PostgreSQL, Spring Security (+ OAuth2 client), Bean Validation, Lombok, ImageKit for image storage. JWT access/refresh tokens are configured but not implemented yet.

## Commands

```bash
./gradlew bootRun                     # run the app (needs .env / env vars, see below)
./gradlew build                       # compile + test + package
./gradlew compileJava                 # quick compile check
./gradlew test                        # all tests (JUnit 5)
./gradlew test --tests 'com.ecommerce.EcommerceApplicationTests'            # one class
./gradlew test --tests 'com.ecommerce.EcommerceApplicationTests.contextLoads' # one method
```

There is no linter or formatter configured. The only test is a `@SpringBootTest` context-load test, so it needs a reachable database and all env vars set.

## Configuration and secrets

- `EcommerceApplication.main` calls `EnvConfig.load()` **before** Spring starts. It reads `.env` from the working directory (via java-dotenv) and copies each entry into a JVM system property, unless a real env var or system property with that name already exists. Real env vars therefore win over `.env`.
- `src/main/resources/application.yaml` references only placeholders: `DB_URL` (the JDBC URL, with credentials included since there are no separate username/password keys), `JWT_ACCESS_SECRET`/`JWT_ACCESS_EXPIRATION`, `JWT_REFRESH_SECRET`/`JWT_REFRESH_EXPIRATION`, `IMAGEKIT_PUBLIC_KEY`/`IMAGEKIT_PRIVATE_KEY`/`IMAGEKIT_URL_ENDPOINT`, `APP_ADMIN_EMAIL`/`APP_ADMIN_PASSWORD`, `APP_DELIVERY_EMAIL`/`APP_DELIVERY_PASSWORD`.
- `.env` and `.claude/` are gitignored.
- `spring.jpa.hibernate.ddl-auto: update`: there are no migrations. Hibernate creates and alters the schema from the entities, so entity changes are schema changes.
- Multipart uploads are capped at 10MB.

## Architecture

Package root is `com.ecommerce`. It is layered by type: `config/`, `entity/` (+ `entity/enums/`), `repository/`. Controller, service and DTO layers don't exist yet.

**Domain model (JPA entities, all with `IDENTITY` Long ids named `<entity>Id`, except `User.id`):**
- `User` (`users`) has a `Role` (`CUSTOMER` by default, `ADMIN`, `DELIVERY_PARTNER`), plus `imageUrl`/`imageFileId` for an ImageKit profile image. It owns `addresses` (1:N), `products` (1:N, as the seller via `Product.user` → `seller_id`) and `cart` (1:1).
- `Product` belongs to a `Category` and a seller `User`, and stores `price`, `discount` and `specialPrice` as `BigDecimal`.
- `Cart` → `CartItem` (snapshot `productPrice`/`discount`), with `orphanRemoval` on items.
- `Order` → `OrderItem` (snapshot `orderedProductPrice`). An order links to an `Address` and a 1:1 `Payment` (Payment is the inverse side, `mappedBy = "payment"`). `Order.orderStatus` is a free-form String.
- `PaymentMode` / `PaymentStatus` enums exist, but `Payment` currently stores the method and status as plain Strings (`paymentMethod`, `pg*` gateway fields).

**Entity conventions:** use Lombok `@Getter/@Setter/@NoArgsConstructor/@AllArgsConstructor` (never `@Data` on entities). `User` and `Product` override `equals` (id-based, null-safe) and `hashCode` (class-based constant) to stay safe in Hibernate collections; follow that pattern for new entities that go into Sets. Money is always `BigDecimal`.

**Startup seeding:** `config/DataInitializer` is a `CommandLineRunner` that seeds the ADMIN and DELIVERY_PARTNER accounts from `app.admin.*` / `app.delivery-partner.*`. Emails are trimmed and lowercased, and passwords are encoded with an injected `PasswordEncoder`.

**ImageKit:** `config/ImageKitConfig` exposes an `ImageKitClient` bean built from the private key.

## Known issues in the current code

Remove each item once it is fixed.
- No `PasswordEncoder` bean or `SecurityFilterChain` is defined yet, and `DataInitializer` requires the encoder.
