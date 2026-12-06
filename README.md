# SmashBook — Badminton Court Booking & Management API

[![CI Build & Test](https://github.com/LeeAnhs06/badminton-booking-api/actions/workflows/ci.yml/badge.svg)](https://github.com/LeeAnhs06/badminton-booking-api/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.5-brightgreen)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue)
![Redis](https://img.shields.io/badge/Redis-7-red)
![License](https://img.shields.io/badge/License-MIT-lightgrey)

> **Language:** English | [Tiếng Việt](README.vi.md)

A production-oriented RESTful backend service and interactive demo UI for **Badminton Court Discovery, Real-Time Slot Availability, Concurrency-Safe Reservations, Payment Tracking, and Arena Operations Management**, built with **Java 21** and **Spring Boot 3.4**.

---

## Key Engineering Highlights

- **Double-Booking Prevention Under Concurrency**: Uses database **pessimistic write locking (`PESSIMISTIC_WRITE`)** on the target court row inside `@Transactional` boundaries so concurrent requests for the same court, date, and time slot are serialized cleanly with **zero double-bookings** (verified by a multi-threaded `ConcurrencyBookingIntegrationTest`).
- **Dual-Token JWT Auth + Redis Token Revocation**: Separates `ACCESS` and `REFRESH` tokens via explicit `token_type` claims, implements refresh token rotation with replay protection, and blacklists revoked JWTs in **Redis** using remaining-TTL expiration (with automatic in-memory fallback in `demo`/`test` profiles).
- **Zero-N+1 Availability Lookup & Proportional Pricing**: Fetches booked time-slot IDs for a given `(court, date)` in a single batch query (`AVAILABLE`, `BOOKED`, `PAST`, `UNAVAILABLE`) and calculates booking price proportionally from `pricePerHour * slotDuration`.
- **Versioned Schema & Zero-Dependency Instant Demo**: Managed with **Flyway** SQL migrations (`V1__init_schema.sql`, `V2__seed_time_slots.sql`) compatible with both **MySQL 8.0** (production/Docker) and **H2 MySQL-mode** (instant local demo & CI tests).
- **AOP Performance & Audit Logging**: Tracks service execution latency and logs booking lifecycle audit events via Spring AOP (`LoggingAspect`).
- **Built-in Interactive Web Demo UI + OpenAPI 3**: Serves a responsive web demo directly at `/` and interactive Swagger docs at `/swagger-ui.html`.

---

## System Architecture

```mermaid
flowchart LR
    Client["Web Demo UI / Swagger / API Client"] --> Security["Spring Security + JWT Filter"]
    Security --> Controllers["REST Controllers (/api/v1/**)"]
    Controllers --> Aspect["AOP Logging & Audit Aspect"]
    Controllers --> Services["Business Services (@Transactional)"]
    Services --> DB[("MySQL 8 / H2 + Flyway")]
    Services --> Redis[("Redis (Token Blacklist & OTP TTL)")]
    Services --> Cloudinary["Cloudinary (Court Images)"]
    Services --> SMTP["SMTP Mail (Password Reset OTP)"]
```

### Booking & Concurrency Flow

```mermaid
sequenceDiagram
    actor User
    participant API as BookingController
    participant Svc as BookingServiceImpl
    participant DB as MySQL / H2 (Pessimistic Lock)

    User->>API: POST /api/v1/customer/bookings
    API->>Svc: createBooking(userId, request)
    Svc->>DB: SELECT ... FROM courts WHERE id = ? FOR UPDATE
    Svc->>Svc: Validate availability, date, and past-time rules
    Svc->>DB: Check active bookings (PENDING / CONFIRMED)
    alt Slot already occupied
        Svc-->>API: 409 Conflict
    else Slot free
        Svc->>DB: INSERT booking (status=PENDING, payment=UNPAID)
        Svc-->>API: 201 Created (BookingResponse + bookingCode)
    end
```

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language & Runtime | Java 21 |
| Framework | Spring Boot 3.4.5 (Web, Security, Data JPA, Validation, AOP, Actuator) |
| Database & Migrations | MySQL 8.0, H2 (Demo/Test), Flyway |
| Cache & Token Store | Redis 7 (JWT Blacklist & 5-min OTP TTL, with in-memory fallback) |
| Authentication | JJWT 0.12.6 (HMAC-SHA256 Access + Refresh Token Rotation) |
| Media & Email | Cloudinary SDK, Spring Mail (SMTP) |
| API Documentation | Springdoc OpenAPI 3 / Swagger UI (`2.8.6`) |
| Testing | JUnit 5, Mockito, Spring MockMvc, Multi-threaded Concurrency Test |
| DevOps | Docker, Docker Compose, GitHub Actions CI |

---

## Quick Start

### Option 1: Instant Local Demo (Zero External Dependencies)

Requires only **JDK 21** (runs with H2 in-memory DB, Flyway migrations, seeded demo accounts/courts, and built-in Web Demo UI):

```bash
./gradlew bootRun
```

On Windows PowerShell:

```powershell
.\gradlew.bat bootRun
```

Then open:
- **Interactive Web Demo UI**: http://localhost:8080
- **Swagger UI (OpenAPI Docs)**: http://localhost:8080/swagger-ui.html
- **Actuator Health**: http://localhost:8080/actuator/health

#### Pre-seeded Demo Accounts (`demo` profile)

| Role | Username | Password | Capabilities |
| :--- | :--- | :--- | :--- |
| `CUSTOMER` | `customer` | `Customer@123` | Browse courts, book slots, pay, cancel, manage profile |
| `MANAGER` | `manager` | `Manager@123` | Approve/reject/complete bookings, CRUD courts & slots, view KPI stats |
| `ADMIN` | `admin` | `Admin@123` | Full system access + user/role/status management |

---

### Option 2: Full Stack with Docker Compose (MySQL 8 + Redis 7)

1. Copy `.env.example` to `.env` and customize secrets as needed:
   ```bash
   cp .env.example .env
   ```
2. Build and start all services:
   ```bash
   docker compose up --build -d
   ```
3. Verify health:
   ```bash
   curl http://localhost:8080/actuator/health
   ```

---

## API Endpoints Overview

### Authentication (`/api/v1/auth`)
- `POST /api/v1/auth/register` — Register a new customer account
- `POST /api/v1/auth/login` — Authenticate and receive JWT access + refresh tokens
- `POST /api/v1/auth/refresh` — Rotate refresh token and revoke previous refresh token
- `POST /api/v1/auth/logout` — Blacklist active access & refresh tokens
- `POST /api/v1/auth/forgot-password` — Generate 6-digit OTP (5-minute TTL)
- `POST /api/v1/auth/reset-password` — Verify OTP and reset password

### Public Courts & Schedule (`/api/v1`)
- `GET /api/v1/courts` — Search, filter (`keyword`, `courtType`, `minPrice`, `maxPrice`, `availableOnly`), sort & paginate courts
- `GET /api/v1/courts/{id}?date=YYYY-MM-DD` — Court details + real-time slot status (`AVAILABLE`, `BOOKED`, `PAST`, `UNAVAILABLE`)
- `GET /api/v1/time-slots` — List configured time slots

### Customer (`/api/v1/customer`)
- `GET /api/v1/customer/profile` · `PUT /api/v1/customer/profile` · `PUT /api/v1/customer/profile/change-password`
- `POST /api/v1/customer/bookings` — Create reservation (concurrency-locked)
- `GET /api/v1/customer/bookings/my-bookings` — Paginated booking history with status filter
- `GET /api/v1/customer/bookings/{id}` — Booking details (ownership checked)
- `PUT /api/v1/customer/bookings/{id}/cancel` — Cancel reservation & auto-refund if paid
- `POST /api/v1/customer/bookings/{id}/pay` — Record booking payment (`CASH`, `BANK_TRANSFER`, `VNPAY`)

### Manager & Admin (`/api/v1/manager`, `/api/v1/admin`)
- `GET /api/v1/manager/bookings` — Filterable booking queue (`status`, `courtId`, `date`, `keyword`)
- `PUT /api/v1/manager/bookings/{id}/approve` · `reject` · `complete`
- `POST /api/v1/manager/courts` · `PUT /api/v1/manager/courts/{id}` · `DELETE /api/v1/manager/courts/{id}`
- `POST /api/v1/manager/courts/{courtId}/images` · `DELETE /api/v1/manager/courts/{courtId}/images/{imageId}`
- `POST /api/v1/manager/time-slots` · `PUT /api/v1/manager/time-slots/{id}`
- `GET /api/v1/manager/dashboard/stats` — Revenue, booking breakdown, and top courts
- `GET /api/v1/admin/users` · `search` · `/{id}` · `PATCH /{id}/role` · `PATCH /{id}/status` · `DELETE /{id}`

---

## Running Tests

The test suite includes **unit tests** (Mockito), **end-to-end REST & RBAC integration tests** (MockMvc + H2 + Flyway), and a **multi-threaded concurrency test** verifying double-booking prevention:

```bash
./gradlew test --no-daemon
```

---

## Project Structure

```text
src/
├── main/
│   ├── java/com/leeanh/badminton/
│   │   ├── aspect/          # AOP execution time & booking audit logging
│   │   ├── config/          # Security, OpenAPI/Swagger, Cloudinary, DataSeeder
│   │   ├── controller/      # REST API endpoints (/api/v1/**)
│   │   ├── dto/             # Validated request & response payloads
│   │   ├── entity/          # JPA entities & enums (BaseEntity auditing)
│   │   ├── exception/       # Domain exceptions & uniform GlobalExceptionHandler
│   │   ├── repository/      # Spring Data JPA queries + pessimistic locking
│   │   ├── security/        # JWT provider, filter, UserDetailsService
│   │   └── service/         # Business logic + Redis/in-memory abstractions
│   └── resources/
│       ├── db/migration/    # Flyway SQL migrations (V1 schema, V2 time slots)
│       ├── static/          # Interactive Web Demo UI (HTML/CSS/JS)
│       └── application*.yml # Environment-driven profiles (demo, prod, test)
└── test/
    └── java/com/leeanh/badminton/
        ├── service/         # Unit tests (Auth, Booking, Court)
        └── integration/     # MockMvc E2E lifecycle & concurrency tests
```

---

## License

This project is licensed under the [MIT License](LICENSE).
