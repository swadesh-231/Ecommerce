# Ecommerce

REST backend for an e-commerce app.

**Stack:** Java 21, Spring Boot 4.1, Spring Security (JWT), Spring Data JPA, PostgreSQL, ImageKit, Razorpay.

## Run

Needs JDK 21, PostgreSQL, ImageKit and Razorpay. Set the variables used in `src/main/resources/application.yaml` in a `.env` file.

```bash
./gradlew bootRun   # http://localhost:8080/api/v1
./gradlew test      # in-memory H2, no .env needed
```

> **Warning:** the database schema is dropped and recreated on every run.

## API

Protected routes need `Authorization: Bearer <token>`.

| Access | Paths |
| --- | --- |
| Public | `/auth/*`, `/public/*`, `/actuator/health`, `/webhooks/razorpay` (signed by Razorpay) |
| Signed in | `/users/me`, `/addresses`, `/cart`, `/orders` |
| Seller | `/seller/*` |
| Delivery partner | `/delivery-partner/*`, WebSocket `/ws` |
| Admin | `/admin/*` |

## Authentication

| Endpoint | Request | Success |
| --- | --- | --- |
| `POST /auth/register` | `userName`, `email`, `password` | 201 with the new user |
| `POST /auth/login` | `email`, `password` | 200 with `accessToken` and the refresh cookie |
| `POST /auth/refresh` | refresh cookie | 200 with a new `accessToken` |
| `POST /auth/logout` | nothing | 204 and the cookie is cleared |

The refresh token is only ever sent in the `refreshToken` cookie (`HttpOnly`, `Secure`, `SameSite=Strict`, path `/api/v1/auth`). Browser clients must send `login`, `refresh` and `logout` with credentials included.

- `APP_COOKIE_SECURE` (default `true`): set to `false` only if your browser drops the cookie on plain-HTTP localhost.
- `APP_COOKIE_SAME_SITE` (default `Strict`): `Strict` and `Lax` need the frontend and API on the same site. A frontend on another site needs `None`, with `Secure` left on.

Logout clears the cookie but does not revoke the token: a copy taken earlier works until it expires.

## Online payment

`CASH_ON_DELIVERY` orders are accepted at once. `CARD`, `UPI` and `WALLET` orders stay `PENDING` until paid, and are cancelled and restocked after 15 minutes.

1. `POST /orders` with an online `paymentMethod`.
2. `POST /orders/{orderId}/payment` returns `keyId`, `razorpayOrderId`, `amount` (paise) and `currency`. Call it again to retry.
3. Open [Razorpay Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/) with those values.
4. `POST /orders/{orderId}/payment/verify` with `razorpayOrderId`, `razorpayPaymentId` and `razorpaySignature` from Checkout.

Set up in the Razorpay dashboard:

- Turn on automatic payment capture.
- Add a webhook to `https://<your-host>/api/v1/webhooks/razorpay` for `payment.captured` and `payment.failed`, with the secret in `RAZORPAY_WEBHOOK_SECRET`. Local testing needs a public tunnel.

Refunds are manual. A payment that arrives for a cancelled order is stored as `SUCCESS` on that order so you can refund it from the dashboard.

## Delivery

A delivery is created when Razorpay captures the payment of an online order. Cash on delivery orders get none.

| Endpoint | Success |
| --- | --- |
| `GET /delivery-partner/deliveries/available` | page of unclaimed deliveries |
| `POST /delivery-partner/deliveries/{deliveryId}/accept` | the delivery is yours, or 409 if it is taken |
| `GET /delivery-partner/deliveries` | page of your deliveries |
| `GET /delivery-partner/deliveries/{deliveryId}` | customer name, address and `navigationUrl` |
| `PUT /delivery-partner/deliveries/{deliveryId}/status` | body `{"status": "PICKED_UP"}` |

Status moves one step at a time: `ACCEPTED`, `PICKED_UP`, `OUT_FOR_DELIVERY`, `DELIVERED`. `PICKED_UP` marks the order `SHIPPED` and `DELIVERED` marks it `DELIVERED`. Cancelling an order cancels its delivery. The address is shown only to the assigned partner, and only until the delivery ends.

Addresses take optional `latitude` and `longitude` (send both or neither). Without them `navigationUrl` searches for the written address.

### Notifications

Connect a STOMP client to `ws://localhost:8080/api/v1/ws` with the header `Authorization: Bearer <token>` on the `CONNECT` frame, then subscribe to `/topic/deliveries/available`. Only delivery partners can connect, and clients cannot send messages. Each message holds `deliveryId`, `orderId`, `status` and timestamps. Messages are not stored, so load the available list after connecting.
