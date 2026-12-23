# Java Spring Boot Boilerplate

A production-ready, modular **Java 21 + Spring Boot 3.4** REST API boilerplate built with clean architecture, modern Java paradigms (records, virtual threads, `RestClient`), and ready-to-use enterprise features.

---

## Features

- **Modern Java 21 & Spring Boot 3.4**: Java Records for DTOs/Events, Virtual Threads enabled, graceful shutdown, and response compression.
- **Clean Modular Architecture**: Separated `config`, `common`, `middleware`, `observability`, `messaging`, `scheduler`, and feature `module` packages.
- **REST API & OpenAPI / Swagger**: Versioned routes (`/api/v1/**`), consistent `ApiResponse<T>` / `PageResponse<T>` envelopes, and Swagger UI (`/swagger-ui.html`).
- **Simple CRUD Feature (`Product`)**: Full CRUD with pagination, sorting, keyword/category filtering, validation, soft delete, Redis caching, and Kafka domain events.
- **Database Migration**: Versioned SQL migrations powered by **Flyway** (`PostgreSQL` in dev/prod, `H2` in PostgreSQL mode for tests).
- **Authentication & Authorization**: Stateless **JWT** (access + refresh tokens) with Spring Security 6, BCrypt password hashing, and method-level RBAC (`@PreAuthorize`).
- **Middleware Pipeline**:
  - `CorrelationIdFilter` — propagates or generates `X-Correlation-Id` and `X-Request-Id`, injects into SLF4J MDC, and echoes them in response headers.
  - `SecurityHeadersFilter` — adds `X-API-Version`, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, and `Permissions-Policy`.
  - `RequestLoggingFilter` — logs HTTP method, URI, status, latency (ms), and client IP with correlation context.
  - `RateLimitFilter` — Redis-backed per-IP fixed-window rate limiter with `X-RateLimit-Limit` / `X-RateLimit-Remaining` headers and graceful local fallback.
  - `IdempotencyAspect` (`@Idempotent`) — caches and replays 2xx responses for `Idempotency-Key` requests (Redis-backed with local fallback and `X-Idempotency-Replayed: true`).
- **Redis Integration**: Spring Cache (`@Cacheable`, `@CachePut`, `@CacheEvict`), rate limiting, idempotency storage, and distributed scheduler locks.
- **Kafka Messaging**: `EventPublisher` (with `X-Correlation-Id` header propagation) and `ProductEventConsumer` (with MDC restoration and metrics).
- **Scheduler / Background Jobs**: Cron & fixed-delay `@Scheduled` jobs guarded by a Redis Lua-based `DistributedLockService` for multi-instance safety.
- **External API Integration**: Modern Spring `RestClient` with timeouts, automatic `X-Correlation-Id` forwarding, and **Resilience4j** `@Retry` + `@CircuitBreaker` fallbacks.
- **Observability (Logging & Metrics)**:
  - Structured JSON logging in `prod` (`logstash-logback-encoder`) and colored correlation-aware console logging in `dev`.
  - Spring Boot Actuator (`/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`) + custom `AppMetrics` counters & timers.
- **Global Error Handling**: Centralized `@RestControllerAdvice` returning consistent `ErrorResponse` JSON with error code, correlation ID, and field-level validation details.
- **Common Helpers**: `CryptoHelper`, `DateTimeHelper`, `JsonHelper`, and `StringHelper`.

---

## Project Structure

```text
java-boilerplate/
├── Dockerfile
├── docker-compose.yml
├── Makefile
├── pom.xml
├── mvnw / mvnw.cmd
├── .env.example
├── monitoring/
│   └── prometheus.yml
└── src/
    ├── main/
    │   ├── java/com/boilerplate/app/
    │   │   ├── Application.java
    │   │   ├── config/                 # Security, Redis, Kafka, RestClient, OpenAPI
    │   │   ├── common/
    │   │   │   ├── constant/           # AppConstants, HeaderConstants
    │   │   │   ├── dto/                # ApiResponse, ErrorResponse, PageResponse
    │   │   │   ├── exception/          # AppException hierarchy + GlobalExceptionHandler
    │   │   │   ├── helper/             # CryptoHelper, DateTimeHelper, JsonHelper, StringHelper
    │   │   │   └── model/              # BaseEntity (UUID, auditing, soft delete)
    │   │   ├── messaging/              # KafkaTopics, EventPublisher, ProductEventConsumer
    │   │   ├── middleware/             # Correlation, Logging, SecurityHeaders, RateLimit, Idempotency
    │   │   ├── module/
    │   │   │   ├── auth/               # JWT auth, register/login/refresh/me, RBAC
    │   │   │   ├── health/             # /api/v1/ping, /api/v1/health
    │   │   │   ├── integration/        # ExternalPostClient (RestClient + Resilience4j)
    │   │   │   └── product/            # Full CRUD with Redis cache & Kafka events
    │   │   ├── observability/          # AppMetrics, CustomHealthIndicator
    │   │   └── scheduler/              # DistributedLockService, ScheduledJobs
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       ├── application-prod.yml
    │       ├── logback-spring.xml
    │       └── db/migration/
    │           ├── V1__create_users_table.sql
    │           └── V2__create_products_table.sql
    └── test/
        ├── java/com/boilerplate/app/
        │   ├── ApplicationIntegrationTest.java
        │   ├── common/helper/HelperTests.java
        │   ├── module/auth/AuthServiceTest.java
        │   ├── module/auth/JwtServiceTest.java
        │   ├── module/product/ProductServiceTest.java
        │   └── scheduler/DistributedLockServiceTest.java
        └── resources/
            └── application-test.yml
```

---

## Prerequisites

- **Java 21+** (included Maven Wrapper `./mvnw` means no global Maven install is required)
- **Docker & Docker Compose** (for PostgreSQL, Redis, Kafka, and Prometheus)

---

## Quick Start

### 1. Copy environment variables

```bash
cp .env.example .env
```

### 2. Start infrastructure services (PostgreSQL, Redis, Kafka, Prometheus)

```bash
make up
# or
docker compose up -d
```

### 3. Run the application

```bash
make run
# or
./mvnw spring-boot:run
```

The API will be available at `http://localhost:8080`.
- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **Actuator Health**: `http://localhost:8080/actuator/health`
- **Prometheus Metrics**: `http://localhost:8080/actuator/prometheus`
- **Prometheus UI**: `http://localhost:9090`

---

## API Reference

### Health & System
| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/ping` | Public | Lightweight liveness check (`pong`) |
| `GET` | `/api/v1/health` | Public | Application health summary |
| `GET` | `/actuator/health` | Public | Spring Boot Actuator health probes |
| `GET` | `/actuator/prometheus` | Public | Prometheus scrape metrics |

### Authentication & Authorization
| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Public | Register a new user and issue JWT tokens |
| `POST` | `/api/v1/auth/login` | Public | Authenticate with email/password |
| `POST` | `/api/v1/auth/refresh` | Public | Exchange refresh token for new tokens |
| `GET` | `/api/v1/auth/me` | Bearer | Get current user profile |
| `GET` | `/api/v1/auth/admin-check` | Bearer (`ADMIN`) | Example RBAC-protected endpoint |

### Products CRUD
| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/products` | Public | Paginated list (`page`, `size`, `sortBy`, `sortDir`, `category`, `keyword`) |
| `GET` | `/api/v1/products/{id}` | Public | Fetch product by UUID (cached in Redis) |
| `POST` | `/api/v1/products` | Bearer | Create product (supports `Idempotency-Key` header, publishes Kafka event) |
| `PATCH` | `/api/v1/products/{id}` | Bearer | Partial update (updates cache & publishes Kafka event) |
| `DELETE` | `/api/v1/products/{id}` | Bearer | Soft delete (evicts cache & publishes Kafka event) |

### External API Integration
| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/integrations/posts?limit=5` | Bearer | Fetch posts via `RestClient` with Resilience4j retry & circuit breaker |
| `GET` | `/api/v1/integrations/posts/{id}` | Bearer | Fetch single external post by ID |

---

## Standard HTTP Headers

| Header | Direction | Purpose |
| --- | --- | --- |
| `Authorization` | Request | `Bearer <accessToken>` for protected endpoints |
| `X-Correlation-Id` | Request / Response | End-to-end distributed tracing ID (auto-generated if absent; forwarded to logs, Kafka, and external API calls) |
| `X-Request-Id` | Request / Response | Per-request unique identifier |
| `Idempotency-Key` | Request | Prevents duplicate writes on `@Idempotent` endpoints |
| `X-Idempotency-Replayed` | Response | `true` when response is served from idempotency cache |
| `X-API-Version` | Response | Current API version (`v1`) |
| `X-RateLimit-Limit` | Response | Configured per-minute request limit |
| `X-RateLimit-Remaining` | Response | Remaining requests in current minute window |

---

## Example Requests

### Register & Authenticate

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Jane Doe",
    "email": "jane@example.com",
    "password": "Password123!"
  }'
```

### Create a Product with Idempotency & Correlation ID

```bash
curl -s -X POST http://localhost:8080/api/v1/products \
  -H "Authorization: Bearer <ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: trace-001" \
  -H "Idempotency-Key: create-prod-sku-001" \
  -d '{
    "sku": "SKU-001",
    "name": "Mechanical Keyboard",
    "description": "Wireless low-profile keyboard",
    "price": 149.99,
    "stock": 25,
    "category": "peripherals"
  }'
```

---

## Standard Response Formats

### Success Response
```json
{
  "success": true,
  "message": "Product created successfully",
  "data": { "...": "..." },
  "correlationId": "trace-001",
  "timestamp": "2026-12-23T10:00:00Z"
}
```

### Error Response
```json
{
  "success": false,
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "path": "/api/v1/auth/register",
  "correlationId": "trace-001",
  "timestamp": "2026-12-23T10:00:00Z",
  "errors": [
    {
      "field": "email",
      "message": "Invalid email format",
      "rejectedValue": "not-an-email"
    }
  ]
}
```

---

## Testing

The test suite runs completely standalone (no external Docker services required) using H2 in PostgreSQL compatibility mode with Flyway migrations enabled.

```bash
make test
# or
./mvnw test
```

### Included Tests
- `HelperTests` — unit tests for `CryptoHelper`, `StringHelper`, `DateTimeHelper`, and `JsonHelper`.
- `JwtServiceTest` — unit tests for access/refresh token generation, validation, and tamper rejection.
- `AuthServiceTest` — unit tests for user registration, conflict handling, login, and refresh token validation.
- `ProductServiceTest` — unit tests for CRUD operations, duplicate SKU checks, soft deletion, and Kafka event publishing.
- `DistributedLockServiceTest` — unit tests for lock acquisition and release.
- `ApplicationIntegrationTest` — end-to-end MockMvc integration tests covering Flyway migrations, headers/correlation IDs, JWT auth & RBAC, Product CRUD, `@Idempotent` replay, and validation error responses.

---

## Configuration & Environment Variables

See [`.env.example`](.env.example) for all configurable environment variables:
- `SPRING_PROFILES_ACTIVE`: `dev` (colored logs, Swagger enabled) or `prod` (JSON structured logs, Swagger disabled)
- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`
- `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`
- `KAFKA_BOOTSTRAP_SERVERS`, `KAFKA_ENABLED`
- `JWT_SECRET`, `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`
- `RATE_LIMIT_ENABLED`, `RATE_LIMIT_REQUESTS_PER_MINUTE`
- `SCHEDULER_ENABLED`
- `EXTERNAL_API_BASE_URL`

---

## Docker Production Build

```bash
make docker-build
# or
docker build -t java-boilerplate:latest .
```

The multi-stage `Dockerfile` builds with Eclipse Temurin 21 JDK Alpine and runs on a minimal JRE Alpine image under a non-root user with a built-in Actuator healthcheck.
