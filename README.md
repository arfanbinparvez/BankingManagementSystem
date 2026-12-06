# Small Banking Management System - Backend

A backend project for customer banking workflows, built with Java 21, Spring Boot, and PostgreSQL. It focuses on layered application design, account ownership and authorization, exact monetary handling, safe transaction processing, and stateless authentication with MFA.

The repository contains the backend service, database migrations, Docker setup, API documentation, and automated tests. It does not include a customer-facing frontend.

## Backend highlights

- **Layered design:** HTTP controllers delegate to services; services enforce banking rules; repositories own persistence queries; DTOs define validated request and response contracts; JPA entities map the domain to PostgreSQL.
- **Financial correctness:** Monetary values use `BigDecimal` and `NUMERIC(19,2)`. Deposits, withdrawals, and transfers run transactionally. Transfers lock both accounts in a consistent order to protect balances during concurrent requests.
- **Ownership security:** JWT-protected customer operations scope account and transaction access to the authenticated user. Admin-only operations use role-based authorization.
- **Authentication:** BCrypt password hashing, stateless JWTs, required TOTP MFA, encrypted authenticator secrets, SMS fallback, expiring MFA challenges, and hashed one-time recovery codes.
- **Account lifecycle:** Customers can close zero-balance accounts. Admins can freeze or unfreeze accounts; each status change records an append-only audit event.
- **Audit integrity:** Transaction, account status, MFA reset, and administrator action audit records are immutable through Hibernate and database triggers. PostgreSQL and the H2 test database both enforce this.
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
| Audit protection | Hibernate immutability plus PostgreSQL/H2 triggers for transaction, account status, MFA reset, and admin action records |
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
7. When configured, use `POST /api/auth/mfa/sms/send` and `POST /api/auth/mfa/sms/verify` with the login challenge as an alternative to TOTP.
8. If both factors and recovery codes are unavailable, an administrator can reset MFA using `POST /api/admin/users/{userId}/mfa/reset`. The operation is audited; the user must enroll again at next login. Admins cannot reset their own MFA.

Challenges expire after five minutes and limit failed verification attempts. TOTP codes cannot be reused within the same time step.

### Configure SMS fallback

SMS fallback is off by default. Set `SMS_ENABLED=true`, `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM_NUMBER` in `.env` to enable the Twilio Messages REST API. Phone numbers must use E.164 format, such as `+14155552671`; add or replace one through `PUT /api/users/me/phone` with the current TOTP code, then confirm the SMS code through `POST /api/users/me/phone/verify`. SMS login codes expire after five minutes and can be sent at most three times per login challenge. Twilio may charge for messages and requires a sender enabled for your destination countries. See [Twilio Messages API](https://www.twilio.com/docs/messaging/api/message-resource).

## API surface

The backend currently exposes these main workflows. Swagger UI provides the full request and response schemas.

| Method | Endpoint | Access | Backend operation |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Register a customer and start MFA setup |
| POST | `/api/auth/login` | Public | Verify password and start MFA login/setup |
| POST | `/api/auth/mfa/enrollment` | Challenge | Generate authenticator QR and setup key |
| POST | `/api/auth/mfa/enrollment/verify` | Challenge | Confirm enrollment and issue JWT/recovery codes |
| POST | `/api/auth/mfa/verify` | Challenge | Finish login with TOTP |
| POST | `/api/auth/mfa/sms/send` | Challenge | Send a fallback code to the account phone |
| POST | `/api/auth/mfa/sms/verify` | Challenge | Finish login with SMS code |
| POST | `/api/auth/mfa/recovery/verify` | Challenge | Consume recovery code and require re-enrollment |
| POST | `/api/auth/mfa/re-enrollment` | JWT | Begin replacing an authenticator |
| GET | `/api/users/me` | JWT | Retrieve the signed-in user profile |
| PUT | `/api/users/me/phone` | JWT + current TOTP | Start phone verification for SMS fallback |
| POST | `/api/users/me/phone/verify` | JWT | Confirm the new fallback phone by SMS |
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
| GET | `/api/admin/users?query=...&page=0&size=20` | Admin/Support JWT | Search customers by name or email |
| GET | `/api/admin/users/{userId}` | Admin/Support JWT | View customer profile and account overview |
| POST | `/api/admin/users/{userId}/suspend` | Admin JWT | Suspend customer login, revoke existing JWTs, and audit the reason |
| POST | `/api/admin/users/{userId}/reactivate` | Admin JWT | Restore customer login and audit the reason |
| POST | `/api/admin/users/{userId}/mfa/reset` | Admin JWT | Reset a user's MFA and force setup at next login |
| GET | `/api/admin/users/{userId}/mfa/audit` | Admin JWT | Read immutable MFA reset audit history |
| GET | `/api/admin/transactions?referenceId=...&accountNumber=...&customerId=...&from=...&to=...` | Admin/Support JWT | Search read-only transaction history |
| GET | `/api/admin/audit?targetType=CUSTOMER&targetId=...` | Admin/Support JWT | Read paginated state-changing admin action history |
| POST | `/api/transactions/deposit` | JWT | Deposit into an owned active account |
| POST | `/api/transactions/withdraw` | JWT | Withdraw from an owned active account |
| POST | `/api/transactions/transfer` | JWT | Transfer funds from an owned source account |
| GET | `/api/transactions` | JWT | Read paginated history for owned accounts |
| GET | `/api/transactions/{referenceId}` | JWT | Retrieve a transaction involving an owned account |

Public registration always assigns the `USER` role. To provision an administrator, register the account first, then promote it through a trusted database connection:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
```

Support staff can be provisioned the same way with `role = 'SUPPORT'`. Both roles must complete MFA at login. Support can perform customer and transaction lookups and read admin audit events; only administrators can perform state-changing operations. Customer suspension/reactivation requires a reason in the JSON body, for example `{ "reason": "Verified account takeover report" }`. Transaction investigation is read-only. Admin action audit records are protected against update and deletion by a PostgreSQL trigger.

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
| `SMS_ENABLED` | No | Enables Twilio SMS MFA fallback; defaults to `false` |
| `TWILIO_ACCOUNT_SID` | When SMS enabled | Twilio account SID |
| `TWILIO_AUTH_TOKEN` | When SMS enabled | Twilio API auth token; keep private |
| `TWILIO_FROM_NUMBER` | When SMS enabled | Twilio sender number in E.164 format |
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
