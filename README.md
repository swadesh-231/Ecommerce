# Ecommerce

REST backend for an online store: customers shop and pay, sellers list products, delivery partners deliver paid orders.

**Stack:** Java 21, Spring Boot 4.1, Spring Security (JWT), Spring Data JPA, PostgreSQL, WebSocket (STOMP), ImageKit, Razorpay.

## Features

- Sign up and login with access tokens and a refresh cookie
- Categories, products with images, and a cart
- Orders with cash on delivery or online payment through Razorpay
- Delivery workflow with live notifications and a Google Maps link
- Roles: customer, seller, delivery partner and admin

## Run

Needs JDK 21, PostgreSQL, and ImageKit and Razorpay accounts. Put every variable named in `src/main/resources/application.yaml` in a `.env` file.

```bash
./gradlew bootRun   # http://localhost:8080/api/v1
./gradlew test      # in-memory H2, no .env needed
```

> The database schema is dropped and recreated on every run.

## API

Send `Authorization: Bearer <token>` on protected routes.

| Access | Paths |
| --- | --- |
| Public | `/auth/*`, `/public/*`, `/actuator/health`, `/webhooks/razorpay` |
| Signed in | `/users/me`, `/addresses`, `/cart`, `/orders` |
| Seller | `/seller/*` |
| Delivery partner | `/delivery-partner/deliveries`, WebSocket `/ws` (topic `/topic/deliveries/available`) |
| Admin | `/admin/*` |

For online payments, turn on automatic capture in Razorpay and point a webhook for `payment.captured` and `payment.failed` to `/api/v1/webhooks/razorpay`.
