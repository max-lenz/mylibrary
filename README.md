# Library Management System Service

[![CI](https://github.com/max-lenz/mylibrary/actions/workflows/ci.yml/badge.svg)](https://github.com/max-lenz/mylibrary/actions/workflows/ci.yml)

A RESTful API service for library database operations: managing books, readers and book issuance.
Built on Spring Boot 3 with a focus on security, performance profiling and observability.

*Kurzbeschreibung (Deutsch):* REST-API zur Bibliotheksverwaltung (Bücher, Leser, Ausleihen) mit Java 21 und Spring Boot 3. Schwerpunkte: Authentifizierung und Rollen mit Spring Security, Datenbankmigration mit Flyway und Monitoring mit Spring Boot Actuator und Prometheus.

## Tech Stack

| Area | Technologies |
|---|---|
| Core | Java 21, Spring Boot 3.5.x |
| Data access | Spring Data JPA, Hibernate, JDBC Template, HikariCP |
| Databases | H2 (in-memory, dev), PostgreSQL (int/prod) |
| Migrations | Flyway |
| Security | Spring Security (HTTP Basic), BCrypt |
| Resiliency and performance | Spring AOP (performance logging), Spring Retry |
| Observability and logging | Spring Boot Actuator, Micrometer, Prometheus, Logstash Logback Encoder (JSON output) |
| Testing | JUnit 5, Mockito, AssertJ |
| DevOps | Docker, Docker Compose, GitHub Actions |
| Build tools | Maven, Lombok, Git Commit ID Plugin |

## Features

**Book management** (`/api/books`)
- Paginated and sorted queries
- Filtering by title, author, ISBN, publication year range and availability
- CRUD operations with validation

**Reader management** (`/api/readers`)
- Reader registration and profile updates
- Validation of unique contact credentials (email, phone)

**Loan tracking** (`/api/loans`)
- Book issuance and return workflows
- Tracking of overdue (`/overdue`) and lost (`/lost`) items
- Full loan history per reader

**Analytics and health metrics**
- Aggregated library statistics (`/api/statistics`)
- Custom `DatabaseHealthIndicator` monitoring DB connectivity latency and metadata
- Prometheus metric exports

## Access Control and Roles

The API uses stateless authentication via Spring Security (HTTP Basic).

| Role | Permissions |
|---|---|
| `ROLE_ADMIN` | Full access to all endpoints, including DELETE operations and Actuator endpoints |
| `ROLE_LIBRARIAN` | Operational access (read, write, update), no deletion rights |

Demo credentials (dev and int profiles only, for local testing):
- Admin: `admin` / `admin123`
- Librarian: `librarian` / `admin123`

In `prod` there are no default passwords: the password hashes are supplied via environment variables.

## REST API Reference

### Books (`/api/books`)

| Method | Endpoint | Roles | Description |
|---|---|---|---|
| GET | `/api/books` | LIBRARIAN, ADMIN | List books with pagination (`page`, `size`, `sortBy`, `direction`) |
| GET | `/api/books/search` | LIBRARIAN, ADMIN | Search by `title`, `author`, `isbn`, `yearFrom`, `yearTo`, `availableOnly` |
| GET | `/api/books/{id}` | LIBRARIAN, ADMIN | Get book details by ID |
| POST | `/api/books` | LIBRARIAN, ADMIN | Create a new book |
| PUT | `/api/books/{id}` | LIBRARIAN, ADMIN | Update book details |
| DELETE | `/api/books/{id}` | ADMIN | Delete book record |

### Readers (`/api/readers`)

| Method | Endpoint | Roles | Description |
|---|---|---|---|
| GET | `/api/readers` | LIBRARIAN, ADMIN | List readers with pagination |
| GET | `/api/readers/{id}` | LIBRARIAN, ADMIN | Get reader details by ID |
| POST | `/api/readers` | LIBRARIAN, ADMIN | Register new reader |
| PUT | `/api/readers/{id}` | LIBRARIAN, ADMIN | Update reader information |
| DELETE | `/api/readers/{id}` | ADMIN | Delete reader profile |

### Book Loans (`/api/loans`)

| Method | Endpoint | Roles | Description |
|---|---|---|---|
| POST | `/api/loans` | LIBRARIAN, ADMIN | Issue a book loan |
| GET | `/api/loans/reader/{readerId}` | LIBRARIAN, ADMIN | Loan history for a specific reader |
| GET | `/api/loans/overdue` | LIBRARIAN, ADMIN | List overdue loans |
| GET | `/api/loans/lost` | LIBRARIAN, ADMIN | List lost loans |
| PUT | `/api/loans/{id}/return` | LIBRARIAN, ADMIN | Return a borrowed book |
| PUT | `/api/loans/{id}/renew` | LIBRARIAN, ADMIN | Renew (extend) a loan |
| PUT | `/api/loans/{id}/lost` | LIBRARIAN, ADMIN | Mark a loan as lost |

### Analytics and Monitoring

| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/statistics` | LIBRARIAN, ADMIN | Overall system statistics |
| GET | `/actuator/health` | Public | System and DB health status |
| GET | `/actuator/prometheus` | ADMIN | Prometheus metrics endpoint (int profile only) |
| GET | `/actuator/info` | ADMIN | Build and Git commit metadata |
| GET | `/h2-console` | Public | H2 web console (dev profile only) |

## Environment Profiles

**dev** (default)
- Embedded H2 database (`jdbc:h2:mem:devdb`)
- Automatic schema creation and seed data from `data.sql`
- H2 console at `/h2-console`, all Actuator endpoints exposed
- Seed users: `admin` / `admin123` and `librarian` / `admin123`

**int**
- PostgreSQL with HikariCP connection pooling, schema migrations via Flyway
- Prometheus endpoint (`/actuator/prometheus`) enabled
- Default database settings and demo password hashes for local testing
- Retries transient database failures using `@RetryOnDatabaseError`

**prod**
- PostgreSQL, schema migrations via Flyway, all credentials supplied via environment variables
- Only `jvm.memory.used`, `http.server.requests` and the custom `library.*` metrics are collected
- No Prometheus endpoint, health details hidden, warn-level JSON logging

## Local Setup and Run

**Prerequisites:** JDK 21 (the Maven Wrapper is included, no separate Maven installation needed)

1. Clone the repository:

   ```bash
   git clone https://github.com/max-lenz/mylibrary.git
   cd mylibrary
   ```

2. Build the application and run the tests:

   ```bash
   ./mvnw clean verify
   ```

3. Run in dev mode (H2 database, no further setup):

   ```bash
   java -jar target/mylibrary-0.0.1-SNAPSHOT.jar
   ```

   The API is then available at `http://localhost:8080`, log in with `admin` / `admin123`.

4. Run in production mode (PostgreSQL). Password hashes are BCrypt hashes, for example generated with
   `docker run --rm httpd:2.4 htpasswd -nbBC 10 admin 'your-password'` (use the part after `admin:`):

   ```bash
   export DB_URL="jdbc:postgresql://localhost:5432/library"
   export DB_USER="library_user"
   export DB_PASSWORD="secure_password"
   export ADMIN_PASSWORD_HASH='<bcrypt-hash>'
   export LIBRARIAN_PASSWORD_HASH='<bcrypt-hash>'
   java -jar target/mylibrary-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
   ```

## Tests

```bash
./mvnw test
```

Unit tests cover `BookService` (Mockito) and the validation rules of the book payloads (Bean Validation).
The same build runs on every push via GitHub Actions.

## Docker

1. Copy `.env.example` to `.env` and fill in the database password and the two BCrypt password hashes
   (keep the hashes in single quotes).
2. Start the application with PostgreSQL:

   ```bash
   docker compose up --build
   ```

3. The API runs on `http://localhost:8080` with the `prod` profile. Stop with `docker compose down`
   (add `-v` to delete the database volume).

## About this project

A practice project that I designed and built myself to deepen my knowledge of the Java backend stack
(Spring Boot, JPA, Spring Security, Flyway, Actuator). It follows a three-layer architecture
(controller, service, repository).