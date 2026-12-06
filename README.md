# Small Banking Management System - Backend

A backend project for customer banking workflows, built with Java 21, Spring Boot, and PostgreSQL. It focuses on layered application design, account ownership and authorization, exact monetary handling, safe transaction processing, and stateless authentication with mandatory authenticator-based MFA.

The repository contains the backend service, database migrations, Docker setup, API documentation, and automated tests. It does not include a customer-facing frontend.

## Backend highlights

- **Layered design:** HTTP controllers delegate to services; services enforce banking rules; repositories own persistence queries; DTOs define validated request and response contracts; JPA entities map the domain to PostgreSQL.
- **Financial correctness:** Monetary values use `BigDecimal` and `NUMERIC(19,2)`. Deposits, withdrawals, and transfers run transactionally. Transfers lock both accounts in a consistent order to protect balances during concurrent requests.
- **Ownership security:** JWT-protected customer operations scope account and transaction access to the authenticated user. Admin-only operations use role-based authorization.
- **Authentication:** BCrypt password hashing, stateless JWTs, required TOTP MFA, encrypted authenticator secrets, expiring MFA challenges, and hashed one-time recovery codes.
- **Account lifecycle:** Customers can close zero-balance accounts. Admins can freeze or unfreeze accounts; each status change records an append-only audit event.
- **Audit integrity:** Transaction and account status audit records are immutable through Hibernate and database triggers.
- **Resilience:** Jakarta Validation checks incoming requests. A centralized exception handler returns consistent JSON errors and appropriate HTTP statuses.
- **Database evolution:** Flyway migrations manage the PostgreSQL schema. H2 migrations exercise the shared schema and audit behavior in tests.

## Architecture

```mermaid
flowchart LR
    Client[Client or Swagger UI] --> Security[Spring Security and JWT]
    Security --> Controller[REST Controllers]
    Controller --> DTO[Validated DTOs]
    DTO --> Service[Application Services]
    Service --> Repo[Spring Data Repositories]
    Repo --> DB[(PostgreSQL)]
    Service --> Audit[Transaction and status audit]
    Audit --> DB
    Flyway[Flyway migrations] --> DB
```

### Important implementation decisions

| Concern | Implementation |
|---|---|
| Money | `BigDecimal` in Java and fixed-precision PostgreSQL numeric columns |
| Transfer consistency | `@Transactional` service operation, pessimistic account locks, stable lock order |
| Authorization | Stateless JWT authentication, ownership checks, and `ADMIN` role checks |
| MFA secret storage | AES-GCM encrypted TOTP secrets; separate `MFA_ENCRYPTION_KEY` is supported |
| Recovery codes | Returned once, stored as BCrypt hashes, consumed once |
| Audit protection | Hibernate immutability plus PostgreSQL/H2 triggers for update/delete prevention |
| Schema changes | Versioned Flyway migrations separated into common and database-specific migrations |
| API contract | Request/response DTOs, Jakarta Validation, centralized JSON exception mapping, OpenAPI docs |

## Technology stack

Java 21 | Spring Boot | Spring MVC | Spring Security | Spring Data JPA | PostgreSQL | Flyway | JWT | BCrypt | Jakarta Validation | OpenAPI/Swagger UI | JUnit 5 | Mockito | H2 | Docker Compose

## Run the backend with Docker Compose

Prerequisite: Docker Desktop with its Linux container engine running.

From the `backend` directory, create the local environment file:

```powershell
Copy-Item .env.example .env
```

Set `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` in `.env`. Generate a Base64 256-bit key in PowerShell:

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Generate and set a separate key for `MFA_ENCRYPTION_KEY`. It encrypts authenticator secrets stored in the database. Keep `.env` private and back up this key securely; changing it prevents existing MFA secrets from being decrypted.

Start PostgreSQL and the Spring Boot backend together:

```powershell
docker compose up --build
```

The backend listens at `http://localhost:8080`. Swagger UI is at `http://localhost:8080/swagger-ui.html`. Flyway applies migrations at startup, and PostgreSQL data is stored in a Docker volume. Stop with `Ctrl+C`, then run `docker compose down`. Use `docker compose down -v` only when you also want to delete the database volume and its data.

## Run locally

Install Java 21 and PostgreSQL. Copy `.env.example` to `.env` and configure `DB_URL` to point to your local database (usually `localhost`). Then, from `backend`:

```powershell
./mvnw.cmd spring-boot:run
```

The `.env` file is loaded from the `backend` working directory. For hosted environments, provide configuration through environment variables or a secret manager.

## Authentication and MFA flow

Registration and password login do not issue a JWT by themselves. They return a short-lived MFA challenge that must be completed before protected backend operations are available.

1. Register through `POST /api/auth/register`; save the returned `challengeId`.
2. Send the challenge to `POST /api/auth/mfa/enrollment`. Scan the returned `qrCodeDataUri` in an authenticator app, or use `manualEntryKey`.
3. Send the challenge and current six-digit TOTP code to `POST /api/auth/mfa/enrollment/verify`. Save the JWT and recovery codes; recovery codes are only returned at enrollment.
4. For later sessions, call `POST /api/auth/login`, then complete the returned challenge with `POST /api/auth/mfa/verify`.
5. If the authenticator is unavailable, `POST /api/auth/mfa/recovery/verify` consumes a recovery code and requires authenticator enrollment again before issuing a JWT.
6. To replace an active authenticator, authorize with the current JWT, call `POST /api/auth/mfa/re-enrollment` with the current code, and complete the new enrollment challenge.

Challenges expire after five minutes and limit failed verification attempts. TOTP codes cannot be reused within the same time step.

## API surface

The backend currently exposes these main workflows. Swagger UI provides the full request and response schemas.

| Method | Endpoint | Access | Backend operation |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Register a customer and start MFA setup |
| POST | `/api/auth/login` | Public | Verify password and start MFA login/setup |
| POST | `/api/auth/mfa/enrollment` | Challenge | Generate authenticator QR and setup key |
| POST | `/api/auth/mfa/enrollment/verify` | Challenge | Confirm enrollment and issue JWT/recovery codes |
| POST | `/api/auth/mfa/verify` | Challenge | Finish login with TOTP |
| POST | `/api/auth/mfa/recovery/verify` | Challenge | Consume recovery code and require re-enrollment |
| POST | `/api/auth/mfa/re-enrollment` | JWT | Begin replacing an authenticator |
| GET | `/api/users/me` | JWT | Retrieve the signed-in user profile |
| GET | `/api/account-types` | JWT | List active account types |
| GET | `/api/admin/account-types` | Admin JWT | List all account types |
| POST | `/api/admin/account-types` | Admin JWT | Create an account type |
| PUT | `/api/admin/account-types/{id}` | Admin JWT | Update or deactivate an account type |
| GET | `/api/accounts` | JWT | List owned accounts |
| POST | `/api/accounts` | JWT | Open an account using an active account type |
| GET | `/api/accounts/{accountNumber}` | JWT | Retrieve an owned account |
| POST | `/api/accounts/{accountNumber}/close` | Owner JWT | Close an owned zero-balance account |
| GET | `/api/admin/accounts/{accountNumber}` | Admin JWT | Retrieve an account |
| POST | `/api/admin/accounts/{accountNumber}/freeze` | Admin JWT | Freeze an account and record status history |
| POST | `/api/admin/accounts/{accountNumber}/unfreeze` | Admin JWT | Unfreeze an account and record status history |
| GET | `/api/admin/accounts/{accountNumber}/status-history` | Admin JWT | Read account status audit history |
| POST | `/api/transactions/deposit` | JWT | Deposit into an owned active account |
| POST | `/api/transactions/withdraw` | JWT | Withdraw from an owned active account |
| POST | `/api/transactions/transfer` | JWT | Transfer funds from an owned source account |
| GET | `/api/transactions` | JWT | Read paginated history for owned accounts |
| GET | `/api/transactions/{referenceId}` | JWT | Retrieve a transaction involving an owned account |

Public registration always assigns the `USER` role. To provision an administrator, register the account first, then promote it through a trusted database connection:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
```

## Swagger and OpenAPI

Open `http://localhost:8080/swagger-ui.html` to explore the backend’s operations, schemas, validation constraints, and Bearer JWT security. Use the authentication flow above to get a JWT, click **Authorize**, and paste the token. The OpenAPI document is available at `/v3/api-docs`.

## Configuration

| Variable | Required | Purpose |
|---|---|---|
| `DB_URL` | Yes | PostgreSQL JDBC URL |
| `DB_USERNAME` | Yes | PostgreSQL username |
| `DB_PASSWORD` | Yes | PostgreSQL password |
| `JWT_SECRET` | Yes | Base64 JWT signing key of at least 256 bits |
| `MFA_ENCRYPTION_KEY` | Recommended | Separate Base64 key of at least 256 bits for stored authenticator secrets; defaults to `JWT_SECRET` if omitted |
| `JWT_EXPIRATION_MS` | No | JWT lifetime; defaults to 24 hours |
| `POSTGRES_DB` | No | Compose database name; defaults to `bankingdb` |
| `API_PORT` | No | Host port; defaults to `8080` |
| `SWAGGER_ENABLED` | No | Enable Swagger/OpenAPI; defaults to `true` |

## Automated tests

Run from `backend`:

```powershell
./mvnw.cmd test
```

The suite uses H2 and covers service logic, request validation, authentication and authorization, transactional rollback, audit immutability, concurrent withdrawals, MFA recovery, and Swagger route documentation.

## Repository layout

```text
src/main/java/com/app/bankingapi/
|-- config/       # JWT, security and OpenAPI setup
|-- controller/   # HTTP boundary and request mapping
|-- dto/          # Validated backend request/response contracts
|-- entity/       # Banking and authentication persistence models
|-- exception/    # Domain exceptions and JSON error mapping
|-- repository/   # Persistence access and scoped queries
`-- service/      # Banking, authentication, MFA and lifecycle rules

src/main/resources/db/migration/  # Shared and PostgreSQL migrations
src/test/                         # Unit/integration tests and H2 migrations
```