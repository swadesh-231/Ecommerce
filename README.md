# Ecommerce

REST backend for an e-commerce app.

**Stack:** Java 21, Spring Boot 4.1, Spring Security (JWT), Spring Data JPA, PostgreSQL, ImageKit.

## Run

Needs JDK 21, PostgreSQL and ImageKit. Set the variables used in `src/main/resources/application.yaml` in a `.env` file.

```bash
./gradlew bootRun   # http://localhost:8080/api/v1
./gradlew test      # in-memory H2, no .env needed
```

> **Warning:** the database schema is dropped and recreated on every run.

## API

Protected routes need `Authorization: Bearer <token>`.

| Access | Paths |
| --- | --- |
| Public | `/auth/*`, `/public/*`, `/actuator/health` |
| Signed in | `/users/me`, `/addresses`, `/cart`, `/orders` |
| Seller | `/seller/*` |
| Admin | `/admin/*` |
