# Small Banking API

A Java 21 and Spring Boot REST API for user registration, account management, and account transactions. This portfolio project focuses on layered backend design, ownership-aware JWT security, exact monetary values, and transaction safety.

## Highlights

- **Layered design:** controllers handle HTTP, services enforce business rules, repositories persist data, DTOs define the API contract, and entities model PostgreSQL data.
- **Authentication and authorization:** passwords are BCrypt-hashed; stateless JWT authentication protects account and transaction routes. Account lookups and mutations are scoped to the signed-in owner.
- **Financial correctness:** balances and transaction amounts use `BigDecimal`. Transaction operations are `@Transactional`; transfers lock both accounts in a deterministic order and write the audit record in the same transaction.
- **Audit protection:** transaction records are Hibernate-immutable, and a PostgreSQL trigger rejects direct `UPDATE` and `DELETE` statements.
- **Resilience:** request DTOs use Jakarta Validation, and centralized exception handling returns consistent JSON errors without exposing unexpected exception details.
- **API exploration:** springdoc generates OpenAPI documentation and Swagger UI, with a JWT bearer authorization scheme.
- **Automated verification:** JUnit 5 and Mockito unit tests plus Spring integration tests cover the API flow, authorization, validation, rollback, audit immutability, and concurrent withdrawals.

## Technology

Java 21 · Spring Boot 4 · Spring MVC · Spring Security · Spring Data JPA · PostgreSQL · Flyway · JWT · Jakarta Validation · JUnit 5 · Mockito · H2 · Docker Compose · OpenAPI / Swagger UI

## Run with Docker Compose

Prerequisites: Docker Desktop with the Linux container engine running.

From this directory (`backend`):

1. Create your local environment file:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Edit `.env` and set a local database password and a private JWT key. Generate a 256-bit Base64 key in PowerShell with:

   ```powershell
   [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
   ```

   Put the generated value on the `JWT_SECRET` line. `.env` is ignored by Git. Do not commit real credentials.

3. Build and start the API and PostgreSQL:

   ```powershell
   docker compose up --build
   ```

The API listens on `http://localhost:8080` by default. Flyway applies database migrations on startup. PostgreSQL data persists in the `postgres_data` Docker volume. Set `API_PORT` to change the host port. Set `SWAGGER_ENABLED=false` to disable the API docs.

To stop the services, press `Ctrl+C` and run `docker compose down`. To also erase the local database volume, run `docker compose down -v`.

## Run locally without Docker

Install Java 21 and Maven, then provide a running PostgreSQL database and the required environment variables. You can copy `.env.example` to `.env`, set the credentials, and keep `DB_URL` pointed at `localhost`:

```powershell
Copy-Item .env.example .env
```

Edit `.env` with credentials for your local PostgreSQL database and a generated `JWT_SECRET`, then start the app:

```powershell
./mvnw.cmd spring-boot:run
```

On macOS or Linux, use `cp .env.example .env` and `./mvnw spring-boot:run`. The required settings are `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`; `JWT_EXPIRATION_MS` defaults to 24 hours. `.env` is loaded when running from the backend directory. In deployed environments, provide these as environment variables or through a secret manager.

## API overview

| Method | Endpoint | Purpose | Authentication |
|---|---|---|---|
| `POST` | `/api/auth/register` | Register a user | Public |
| `POST` | `/api/auth/login` | Authenticate and receive a JWT | Public |
| `GET` | `/api/account-types` | List active account types available to customers | Bearer JWT |
| `GET` | `/api/admin/account-types` | List all account types, including inactive types | Admin JWT |
| `POST` | `/api/admin/account-types` | Create an account type | Admin JWT |
| `PUT` | `/api/admin/account-types/{id}` | Rename, edit the description, or activate/deactivate an account type | Admin JWT |
| `GET` | `/api/accounts` | List the signed-in user's accounts | Bearer JWT |
| `POST` | `/api/accounts` | Create an account using a configured account type (currently seeded with `SAVINGS` and `CHECKING`) | Bearer JWT |
| `GET` | `/api/accounts/{accountNumber}` | Read an owned account | Bearer JWT |
| `POST` | `/api/transactions/deposit` | Deposit to an owned account | Bearer JWT |
| `POST` | `/api/transactions/withdraw` | Withdraw from an owned account | Bearer JWT |
| `POST` | `/api/transactions/transfer` | Transfer from an owned account to an active account | Bearer JWT |
| `GET` | `/api/transactions` | Page through transactions associated with the user's accounts | Bearer JWT |

Request DTOs document required fields and validation constraints. Admin-created type names are normalized to uppercase; account creation matches names without regard to case or surrounding whitespace. Deactivation prevents new accounts from using a type but preserves the type and all existing account references. Amounts must be positive and support at most two decimal places; account creation permits an optional non-negative initial deposit. Missing or inaccessible accounts return not found, avoiding disclosure of another user's account.

### Bootstrap an administrator

Public registration always assigns the `USER` role. To grant administrator access, first register the intended operator through `/api/auth/register`, then have a trusted database operator promote that account:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
```

The role is loaded from the user record during JWT authentication. Do not add an admin self-registration option to the public API.

In Swagger UI, authorize using that account's JWT and use the `/api/admin/account-types` operations to manage types. Customers can call `GET /api/account-types` to see active options and use the exact `typeName` in `POST /api/accounts` (matching is case-insensitive).

## Explore with Swagger UI

With the app running, open [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html). Register and log in through the auth endpoints, then use **Authorize** with the returned JWT to call protected account and transaction routes. The generated OpenAPI document is available at `/v3/api-docs`.

## Run the tests

From `backend`:

```powershell
./mvnw.cmd test
```

On macOS or Linux, use `./mvnw test`. Tests use an in-memory H2 database in PostgreSQL compatibility mode, so the test suite does not require a running PostgreSQL server. The PostgreSQL-specific audit trigger migration is maintained separately from the H2 test trigger implementation.

## Project structure

```text
src/main/java/com/app/bankingapi/
|-- config/       # Security, JWT, OpenAPI configuration
|-- controller/   # HTTP endpoints
|-- dto/          # Validated request and response records
|-- entity/       # JPA models
|-- exception/    # Domain exceptions and global error mapping
|-- repository/   # Persistence queries
`-- service/      # Transactional business logic
src/main/resources/db/migration/
|-- common/       # Shared Flyway schema migrations
`-- postgresql/   # PostgreSQL-specific migrations
src/test/java/    # Unit and integration tests
```

## Configuration

| Variable | Required | Description |
|---|---|---|
| `DB_URL` | Yes | JDBC URL; local example: `jdbc:postgresql://localhost:5432/bankingdb` |
| `DB_USERNAME` | Yes | PostgreSQL username |
| `DB_PASSWORD` | Yes | PostgreSQL password |
| `JWT_SECRET` | Yes | Base64-encoded key with at least 256 bits for HS256 signing |
| `JWT_EXPIRATION_MS` | No | JWT lifetime in milliseconds; defaults to `86400000` |
| `POSTGRES_DB` | No | Compose database name; defaults to `bankingdb` |
| `API_PORT` | No | Host port for the API; defaults to `8080` |
| `SWAGGER_ENABLED` | No | Enables Swagger UI and OpenAPI endpoints |
