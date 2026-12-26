# Digital Attendance Management System

A full-stack attendance management application with a secured Spring Boot API and a modern responsive admin dashboard.

## Features
- JWT authentication with register/login.
- BCrypt password hashing with legacy plaintext-password upgrade on successful login.
- Protected student, attendance, and admin API routes.
- Student roster management with duplicate email validation.
- Attendance marking with status validation.
- Dashboard statistics, recent activity, search, status filtering, empty states, toast messages, compact table mode, and light/dark mode.
- Environment-backed database, CORS, server, and JWT configuration.
- H2-backed automated tests for reliable local and CI runs.

## Tech Stack
- Backend: Java 17, Spring Boot 3.3.2, Spring Web, Spring Security, Spring Data JPA, Bean Validation.
- Database: PostgreSQL for app runtime, H2 for tests.
- Frontend: Dependency-free HTML, CSS, and JavaScript in `attendance-ui`.

## Project Structure
```text
src/main/java/com/attendance
  config/       CORS and application configuration
  controller/   REST API controllers
  dto/          API request and response models
  exception/    Structured API error handling
  model/        JPA entities
  repository/   Spring Data repositories
  security/     JWT and Spring Security configuration
  service/      Business logic
attendance-ui/  Static frontend dashboard
docs/           Analysis and architecture notes
```

## Account access

Public registration creates students only. A new deployment with no enabled administrator
can provision one through the server environment. Set INITIAL_ADMIN_EMAIL to an unused
login and INITIAL_ADMIN_PASSWORD to a random password of at least 16 characters. Change
it after first login in Settings. Existing accounts are never promoted or reset on startup.
Disable sample data in deployments with SQL_INIT_MODE=never.

For personal attendance, register a student account, create the roster profile with the
same email and verify the account holder independently. An administrator can then use
Students → Link account. Unlinking or changing the roster email removes that access.
Students see only their own records via GET /api/attendance/mine and /mine/summary.
Administrators and faculty can mark attendance for a student, course and date.

## Environment Variables
Copy `.env.example` into your environment manager or set these variables before running the backend:

```text
DATABASE_URL=jdbc:postgresql://localhost:5432/attendance_db
DATABASE_USERNAME=postgres
DATABASE_PASSWORD=change-me
JWT_SECRET=replace-with-at-least-32-characters
JWT_EXPIRATION_MS=86400000
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:3000
SERVER_PORT=8080
```

`JWT_SECRET` must be at least 32 characters for HS256 signing.

## Run The Backend
```bash
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

## Run Tests
```bash
./mvnw test
```

On Windows PowerShell:

```powershell
.\mvnw.cmd test
```

## Run The Frontend
Open `attendance-ui/index.html` in a browser. The dashboard defaults to the deployed Render API. You can change the API base URL from the Settings view.

## API Overview
- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/admin/stats`
- `POST /api/student/add`
- `GET /api/student/all`
- `POST /api/attendance/mark`
- `GET /api/attendance/all`

All application API routes except login and registration require an `Authorization: Bearer <token>` header.

## Deployment Notes
- Use PostgreSQL and set all environment variables explicitly.
- Use a strong unique `JWT_SECRET`.
- Restrict `CORS_ALLOWED_ORIGINS` to production frontend domains.
- Replace `spring.jpa.hibernate.ddl-auto=update` with database migrations before production data grows.
- Serve `attendance-ui` from a static host or behind the same reverse proxy as the API.

