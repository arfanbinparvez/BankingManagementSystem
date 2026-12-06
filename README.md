# Small Banking API

A Java 21 and Spring Boot REST API for customer accounts and banking transactions. It uses a layered controller, service, repository, DTO, and entity structure, PostgreSQL, Flyway migrations, BCrypt, stateless JWT authentication, and mandatory authenticator-app MFA.

## Capabilities

- Customer registration, password authentication, authenticator enrollment, TOTP login, and one-time recovery codes.
- Account ownership checks, configurable account types, account creation, and owner-initiated closure of zero-balance accounts.
- Admin account lookup, freeze/unfreeze controls, and append-only account status history.
- Deposits, withdrawals, and transfers using `BigDecimal`, transactional processing, and account locks for concurrent safety.
- Transaction history and reference lookup scoped to accounts owned by the signed-in user.
- Current-user profile retrieval, request validation, centralized JSON error responses, and Swagger UI.
- Flyway-managed schemas and database triggers protecting transaction and account-status audit records from updates/deletes.

## Run with Docker Compose

Prerequisites: Docker Desktop with its Linux container engine running.

From `backend`:

```powershell
Copy-Item .env.example .env
```

Set `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` in `.env`. Generate a Base64 256-bit key in PowerShell:

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Use a separate generated key for `MFA_ENCRYPTION_KEY`; this key encrypts TOTP secrets stored in the database. Keep `.env` private and back up the MFA key securely. Changing it makes existing enrolled authenticators unusable.

Start the services:

```powershell
docker compose up --build
```

The API is available at `http://localhost:8080`; Swagger UI is at `http://localhost:8080/swagger-ui.html`. Flyway runs at startup. Stop with `Ctrl+C`, then `docker compose down`. Add `-v` only if you intend to remove the persisted PostgreSQL volume and its data.

## Run locally

Install Java 21 and PostgreSQL, copy `.env.example` to `.env`, and configure `DB_URL` to use `localhost` plus valid database credentials. Then:

```powershell
./mvnw.cmd spring-boot:run
```

The `.env` file is loaded from the `backend` working directory. In hosted environments, provide secrets as environment variables or through a secret manager.

## Authentication walkthrough

Registration and password login do not return a JWT. They return a short-lived challenge (`MFA_SETUP_REQUIRED` or `MFA_REQUIRED`). Complete the challenge before calling protected routes.

1. Call `POST /api/auth/register` with `fullName`, `email`, `password`, and `confirmPassword`. Save the returned `challengeId`.
2. Call `POST /api/auth/mfa/enrollment` with that challenge ID. Scan `qrCodeDataUri` with an authenticator app, or enter `manualEntryKey` manually. The enrollment response also includes an `otpauthUri`.
3. Call `POST /api/auth/mfa/enrollment/verify` with `challengeId` and the six-digit code. Save the returned JWT and recovery codes securely. Recovery codes are shown once.
4. For later sessions, call `POST /api/auth/login` with email/password, then `POST /api/auth/mfa/verify` with the returned challenge ID and current six-digit code. Use `POST /api/auth/mfa/recovery/verify` with a recovery code if the authenticator is unavailable; recovery forces authenticator setup again before issuing a JWT.
5. To replace a working authenticator, authorize with the current JWT and call `POST /api/auth/mfa/re-enrollment` with the current code, then complete the returned enrollment challenge as in steps 2–3.
6. In Swagger UI, click **Authorize** and paste the JWT value. Swagger sends it as a Bearer token to protected endpoints.

MFA challenges expire after five minutes and allow a limited number of failed codes. TOTP codes are single-use per time step.

## API endpoints

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Create a customer and start MFA enrollment |
| POST | `/api/auth/login` | Public | Verify password and start MFA login/setup |
| POST | `/api/auth/mfa/enrollment` | Challenge | Get QR code and authenticator setup key |
| POST | `/api/auth/mfa/enrollment/verify` | Challenge | Confirm enrollment; return JWT and recovery codes |
| POST | `/api/auth/mfa/verify` | Challenge | Complete login with TOTP; return JWT |
| POST | `/api/auth/mfa/recovery/verify` | Challenge | Consume recovery code and require MFA re-enrollment |
| POST | `/api/auth/mfa/re-enrollment` | JWT | Verify current TOTP and begin authenticator replacement |
| GET | `/api/users/me` | JWT | Read the signed-in user profile |
| GET | `/api/account-types` | JWT | List active account types |
| GET | `/api/admin/account-types` | Admin JWT | List all account types |
| POST | `/api/admin/account-types` | Admin JWT | Create an account type |
| PUT | `/api/admin/account-types/{id}` | Admin JWT | Update or deactivate an account type |
| GET | `/api/accounts` | JWT | List the signed-in user's accounts |
| POST | `/api/accounts` | JWT | Open an account using an active account type |
| GET | `/api/accounts/{accountNumber}` | JWT | Read an owned account |
| POST | `/api/accounts/{accountNumber}/close` | Owner JWT | Close an owned account with a zero balance |
| GET | `/api/admin/accounts/{accountNumber}` | Admin JWT | Read any account |
| POST | `/api/admin/accounts/{accountNumber}/freeze` | Admin JWT | Freeze an account and append status history |
| POST | `/api/admin/accounts/{accountNumber}/unfreeze` | Admin JWT | Reactivate a frozen account and append status history |
| GET | `/api/admin/accounts/{accountNumber}/status-history` | Admin JWT | Read account status audit events |
| POST | `/api/transactions/deposit` | JWT | Deposit to an owned active account |
| POST | `/api/transactions/withdraw` | JWT | Withdraw from an owned active account |
| POST | `/api/transactions/transfer` | JWT | Transfer between accounts under the applicable ownership rules |
| GET | `/api/transactions` | JWT | Read paginated history for owned accounts |
| GET | `/api/transactions/{referenceId}` | JWT | Read a transaction if one of its accounts is owned by the caller |

Admin endpoints require an account whose database role is `ADMIN`. Public registration always creates `USER`; provision an administrator through a trusted database connection, for example:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
```

## Swagger UI

Open `http://localhost:8080/swagger-ui.html`. The generated OpenAPI document is at `/v3/api-docs`. Swagger exposes request/response schemas, validation constraints, and the Bearer JWT **Authorize** control. Follow the authentication walkthrough above to obtain a token; registration/password login alone do not produce one.

## Configuration

| Variable | Required | Purpose |
|---|---|---|
| `DB_URL` | Yes | PostgreSQL JDBC URL |
| `DB_USERNAME` | Yes | PostgreSQL username |
| `DB_PASSWORD` | Yes | PostgreSQL password |
| `JWT_SECRET` | Yes | Base64-encoded JWT signing key (at least 256 bits) |
| `MFA_ENCRYPTION_KEY` | Recommended | Separate Base64 key (at least 256 bits) for encrypted authenticator secrets; defaults to `JWT_SECRET` if omitted |
| `JWT_EXPIRATION_MS` | No | JWT lifetime; defaults to 24 hours |
| `POSTGRES_DB` | No | Compose database name; defaults to `bankingdb` |
| `API_PORT` | No | Host API port; defaults to `8080` |
| `SWAGGER_ENABLED` | No | Enable Swagger/OpenAPI; defaults to `true` |

## Tests

Run from `backend`:

```powershell
./mvnw.cmd test
```

Tests use H2 and cover service behavior, API authentication/authorization, validation, rollback, audit immutability, and concurrent withdrawals.

## Structure

```text
src/main/java/com/app/bankingapi/
|-- config/       # Security, JWT and OpenAPI configuration
|-- controller/   # REST endpoints
|-- dto/          # Request and response models
|-- entity/       # Persistence entities
|-- exception/    # Domain exceptions and JSON error mapping
|-- repository/   # Persistence queries
`-- service/      # Business rules and transactions

src/main/resources/db/migration/  # Common and PostgreSQL Flyway migrations
src/test/                         # Unit and integration tests, H2 migrations
```
