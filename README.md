# Ecommerce

REST backend for an e-commerce app: accounts, addresses, categories, products, carts, orders and admin analytics.

## Stack

Java 21, Spring Boot 4.1, Spring Security with JWT, Spring Data JPA, PostgreSQL, MapStruct, Lombok and ImageKit.

## Getting started

You need JDK 21, a PostgreSQL database and an ImageKit account.

> **Warning:** the schema is recreated on every start and dropped on shutdown (`ddl-auto: create-drop`). Don't point the app at a database whose data you want to keep.

Create a `.env` file in the project root:

```properties
DB_URL=jdbc:postgresql://localhost:5432/ecommerce?user=postgres&password=change-me
FRONTEND_URL=http://localhost:3000

# secrets need at least 32 characters, expirations are in milliseconds
JWT_ACCESS_SECRET=
JWT_ACCESS_EXPIRATION=900000
JWT_REFRESH_SECRET=
JWT_REFRESH_EXPIRATION=604800000

IMAGEKIT_PUBLIC_KEY=
IMAGEKIT_PRIVATE_KEY=
IMAGEKIT_URL_ENDPOINT=

# accounts created on startup
APP_ADMIN_EMAIL=admin@example.com
APP_ADMIN_PASSWORD=
APP_SELLER_EMAIL=seller@example.com
APP_SELLER_PASSWORD=
APP_DELIVERY_EMAIL=delivery@example.com
APP_DELIVERY_PASSWORD=
```

Then run the app:

```bash
./gradlew bootRun
```

It serves on `http://localhost:8080/api/v1`. Check it with `GET /actuator/health`.

## API

All paths are relative to `/api/v1`. Send the access token as `Authorization: Bearer <token>`.

| Area | Paths | Access |
| --- | --- | --- |
| Auth | `/auth/register`, `/auth/login`, `/auth/refresh` | Public |
| Catalog | `/public/categories`, `/public/products` | Public |
| Addresses | `/addresses`, `/users/addresses` | Signed in |
| Cart | `/carts`, `/cart` | Signed in |
| Orders | `/orders` | Signed in |
| Seller | `/seller/categories`, `/seller/products`, `/seller/orders` | Seller |
| Admin | `/admin/categories`, `/admin/products`, `/admin/orders`, `/admin/app/analytics` | Admin |

Creating or updating a product under `/seller/products` takes `multipart/form-data`: `categoryId`, `productName`, `description`, `quantity`, `price`, `discount` and an `image` file (JPEG, PNG or WebP). The image is required on create and optional on update.

Listing every address or cart (`GET /addresses`, `GET /carts`) is admin only. Registering creates a customer account. Cash on delivery is the only payment method for now.

## Tests

```bash
./gradlew test
```

Tests run on in-memory H2, so they need no database or `.env`.
