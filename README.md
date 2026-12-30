# Ecommerce

REST backend for an online store: customers shop and pay, sellers list products, delivery partners deliver paid orders.

## Features

- JWT access tokens with the refresh token in an HttpOnly cookie
- Product catalogue with categories, search and images (ImageKit)
- Addresses, cart and orders with stock control
- Cash on delivery, or online payment through Razorpay
- Delivery workflow with live notifications and a Google Maps link
- Seller product and order management, admin analytics

## Tech stack

Java 21, Spring Boot 4.1.1, Spring Security, Spring Data JPA, PostgreSQL, WebSocket (STOMP), Bean Validation, MapStruct, Lombok, jjwt, Gradle. Tests use JUnit 5 and H2.

## Project structure

```text
src/main/java/com/ecommerce
├── config/       # app setup, account seeding, WebSocket, CORS
├── constants/    # shared constants
├── controller/   # REST endpoints
├── dto/          # request and response records
├── entity/       # JPA entities and enums
├── exception/    # exceptions and global handler
├── lib/          # logged-in user and paging helpers
├── mapper/       # MapStruct mappers
├── repository/   # Spring Data repositories
├── security/     # JWT, filters, auth service, STOMP auth
├── service/      # business logic (impl/ holds implementations)
└── validators/   # custom validation constraints
```

## Getting started

**Prerequisites:** JDK 21, a PostgreSQL database, and ImageKit and Razorpay accounts.

```bash
git clone https://github.com/swadesh-231/Ecommerce.git
cd Ecommerce
# create .env (see below)
./gradlew bootRun    # http://localhost:8080/api/v1
```

## Environment variables

All are required. Put them in a `.env` file in the working directory, or set them in the environment, which takes precedence.

| Variable | Value |
| --- | --- |
| `DB_URL` | PostgreSQL JDBC URL, including the credentials |
| `JWT_ACCESS_SECRET`, `JWT_REFRESH_SECRET` | Signing secrets, at least 32 bytes each |
| `JWT_ACCESS_EXPIRATION`, `JWT_REFRESH_EXPIRATION` | Token lifetimes in milliseconds |
| `APP_COOKIE_SECURE` | `true`, or `false` for local HTTP |
| `APP_COOKIE_SAME_SITE` | SameSite value of the refresh cookie, e.g. `Strict` |
| `FRONTEND_URL` | Allowed CORS and WebSocket origin |
| `IMAGEKIT_PUBLIC_KEY`, `IMAGEKIT_PRIVATE_KEY`, `IMAGEKIT_URL_ENDPOINT` | ImageKit credentials |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | Razorpay credentials |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | Seeded admin account |
| `APP_SELLER_EMAIL`, `APP_SELLER_PASSWORD` | Seeded seller account |
| `APP_DELIVERY_EMAIL`, `APP_DELIVERY_PASSWORD` | Seeded delivery partner account |

## Database migrations

Flyway is not set up and there are no migration scripts. Hibernate creates the schema from the entities on startup and drops it on shutdown (`ddl-auto: create-drop`), so **data does not survive a restart**.

## Authentication and roles

- `POST /auth/register` always creates a `CUSTOMER`. `ADMIN`, `SELLER` and `DELIVERY_PARTNER` accounts are seeded at startup.
- `POST /auth/login` returns an access token and sets the `refreshToken` cookie.
- Send `Authorization: Bearer <token>` on protected routes.
- `POST /auth/refresh` returns a new access token from the cookie, without rotating it.
- `POST /auth/logout` clears the cookie but does not revoke the token.

## API

All paths are under `/api/v1`. There is no Swagger or OpenAPI UI.

Paginated lists (categories, products, orders, deliveries) accept `pageNumber` (default `0`), `pageSize` (default `10`), `sortBy` and `sortOrder`.

### Public

| Method | Path |
| --- | --- |
| POST | `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout` |
| GET | `/public/categories` |
| GET | `/public/products` (filters: `keyword`, `category`) |
| GET | `/public/products/{productId}` |
| GET | `/public/categories/{categoryId}/products` |
| GET | `/actuator/health` |
| POST | `/webhooks/razorpay` (verified by signature) |

### Any signed-in user

| Method | Path |
| --- | --- |
| GET | `/users/me` |
| GET, POST | `/addresses` |
| GET, PUT, DELETE | `/addresses/{addressId}` |
| GET, PUT | `/cart` |
| POST | `/cart/items` |
| PUT | `/cart/items/{productId}?operation=add` or `delete` (quantity ±1) |
| DELETE | `/cart/items/{productId}` |
| GET, POST | `/orders` |
| GET | `/orders/{orderId}` |
| POST | `/orders/{orderId}/payment`, `/orders/{orderId}/payment/verify` |

### Seller

| Method | Path |
| --- | --- |
| GET | `/seller/categories`, `/seller/orders` |
| GET, POST | `/seller/products` (POST is multipart, with `image`) |
| GET, PUT, DELETE | `/seller/products/{productId}` (PUT is multipart, `image` optional) |
| PUT | `/seller/products/{productId}/image` |
| PUT | `/seller/orders/{orderId}/status` (only if every item is the seller's) |

### Delivery partner

| Method | Path |
| --- | --- |
| GET | `/delivery-partner/deliveries`, `/delivery-partner/deliveries/available` |
| GET | `/delivery-partner/deliveries/{deliveryId}` |
| POST | `/delivery-partner/deliveries/{deliveryId}/accept` |
| PUT | `/delivery-partner/deliveries/{deliveryId}/status` |

### Admin

| Method | Path |
| --- | --- |
| POST | `/admin/categories` |
| PUT, DELETE | `/admin/categories/{categoryId}` |
| GET, POST | `/admin/products` |
| PUT, DELETE | `/admin/products/{productId}` |
| PUT | `/admin/products/{productId}/image` |
| GET | `/admin/orders`, `/admin/analytics`, `/admin/carts`, `/admin/addresses` |
| PUT | `/admin/orders/{orderId}/status` |
| DELETE | `/admin/carts/{cartId}/items/{productId}` |

Image uploads accept JPEG, PNG and WebP, up to 10 MB.

## Razorpay payments

In the Razorpay dashboard, turn on automatic capture and add a webhook for `payment.captured` and `payment.failed` pointing to `/api/v1/webhooks/razorpay`, using the same secret as `RAZORPAY_WEBHOOK_SECRET`.

1. `POST /orders` with `paymentMethod` `CARD`, `UPI` or `WALLET` creates a `PENDING` order.
2. `POST /orders/{orderId}/payment` returns the `keyId`, `razorpayOrderId`, `amount` (in paise) and `currency` (`INR`) for Razorpay Checkout.
3. Send `razorpayOrderId`, `razorpayPaymentId` and `razorpaySignature` to `POST /orders/{orderId}/payment/verify`.
4. A captured payment, confirmed by that call or the webhook, moves the order to `ACCEPTED`.

Orders still `PENDING` after 15 minutes are cancelled and restocked. Refunds are not automated; issue them in the Razorpay dashboard.

## Delivery workflow

`CASH_ON_DELIVERY` orders start at `ACCEPTED` and get no delivery record; a seller or admin updates their status. Paid online orders get a delivery:

| Delivery status | Set by | Order status |
| --- | --- | --- |
| `AVAILABLE` | captured payment | `ACCEPTED` |
| `ACCEPTED` | `/accept` | unchanged |
| `PICKED_UP` | `/status` | `SHIPPED` |
| `OUT_FOR_DELIVERY` | `/status` | unchanged |
| `DELIVERED` | `/status` | `DELIVERED` |

The assigned partner of an active delivery sees the customer name, address and a Google Maps link. A seller or admin marking the order `CANCELLED` or `DELIVERED` also closes the delivery.

**Live notifications:** connect with STOMP to `/api/v1/ws`, send `Authorization: Bearer <token>` in the `CONNECT` frame, and subscribe to `/topic/deliveries/available`. Only delivery partners can connect.

## Testing

```bash
./gradlew test
./gradlew test --tests 'com.ecommerce.DeliveryFlowTest'   # one class
```

Tests run on in-memory H2 with their own settings, so they need no PostgreSQL or `.env`.

## Deployment

```bash
./gradlew build
java -jar build/libs/Ecommerce-0.0.1-SNAPSHOT.jar
```

- Set the environment variables on the host, with `APP_COOKIE_SECURE=true`, and serve over HTTPS.
- Use `/api/v1/actuator/health` for health checks.
- Before storing real data, replace `create-drop` and add a way to manage the schema.
- Run a single instance: delivery notifications use an in-memory message broker.
