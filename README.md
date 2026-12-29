# AttendIQ — Digital Attendance System

[![Verify AttendIQ](https://github.com/dreamweaver19/digital-attendance-system/actions/workflows/verify.yml/badge.svg?branch=main)](https://github.com/dreamweaver19/digital-attendance-system/actions/workflows/verify.yml)

[Explore the demo](https://attendiq-dreamweaver19.onrender.com/?demo=1) · [Sign in](https://attendiq-dreamweaver19.onrender.com/) · [API reference](https://digital-attendance-system-597m.onrender.com/swagger-ui.html) · [Engineering notes](docs/analysis-report.md)

AttendIQ helps faculty record attendance by course and identify students below 75%. Students see their own records after an administrator verifies and links their account.

**Try it in a minute.** Open the read-only demo, choose **Attendance → Absent**, and export the 15 matching rows. Open **Analytics** to compare the four statuses and find two students below the threshold. The demo generates 120 fictional records across 12 students and three courses in your browser. It requires no login or API connection.

[Watch the desktop and mobile walkthrough](docs/walkthrough.mp4)

<img src="docs/desktop.jpg" width="74%" alt="Attendance dashboard with course statistics and recent records"> <img src="docs/mobile.jpg" width="22%" alt="Mobile overview of the same demo">

[Try a larger export](https://attendiq-dreamweaver19.onrender.com/?demo=large) with 1,200 fictional records. In **Attendance**, move to page two and choose **Export CSV**. The file includes all matching pages. The large demo generates its data locally and never writes to the production database.

## How it works

```mermaid
flowchart LR
    UI[HTML, CSS and JavaScript] -->|Bearer token| API[Spring Boot REST API]
    API --> Auth[Spring Security and BCrypt]
    API --> S[Transactional services]
    S --> JPA[Spring Data JPA]
    JPA --> DB[(PostgreSQL)]
    UI -->|Demo only| D[Local sample data]
```

| Role | Access |
| --- | --- |
| Student | View linked attendance, personal analytics and filtered exports |
| Faculty | View enrolled students and manage attendance only for their assigned courses |
| Administrator | Manage courses, link accounts, manage users and access staff reports |

Public registration creates student accounts only. Staff access must be provisioned by an operator. Administrators should verify identity independently before using **Students → Link account** with a matching email. Email changes remove the link.

### Relationships

```mermaid
erDiagram
    USERS |o--o| STUDENTS : links
    USERS ||--o{ FACULTY_COURSES : teaches
    COURSES ||--o{ FACULTY_COURSES : assigns
    STUDENTS ||--o{ COURSE_ENROLLMENTS : joins
    COURSES ||--o{ COURSE_ENROLLMENTS : contains
    COURSES ||--o{ CLASS_SESSIONS : schedules
    CLASS_SESSIONS ||--o{ ATTENDANCE : records
    STUDENTS ||--o{ ATTENDANCE : receives
    ATTENDANCE ||--o{ ATTENDANCE_AUDIT : tracks
    USERS ||--o{ ATTENDANCE_AUDIT : changes
    USERS ||--o{ ACCOUNT_CODES : requests
```

### Engineering highlights

- **Report queries.** A grouped left join keeps students with zero records in the report. For 50 students and 196 marks, the summary service went from **251 prepared SQL statements to 1** in an H2 integration test. [See the test](src/test/java/com/attendance/ReportQueryTest.java).
- **Data integrity.** A database constraint enforces one mark per student, course, date and period (1 to 24). Earlier marks use period 1. Mark class saves up to 500 enrolled students in one transaction. History shows the actor, changes and optional reason for corrections. The API also checks for inactive courses, conflicting edits and deletions that would orphan records.
- **Reporting.** Date and status filters apply to the table and CSV export. The attendance rate counts Present divided by all recorded sessions. Late and Excused have separate counts. Students without records do not trigger a low-attendance warning.

## Local development

Use JDK 17 and Python 3. The Maven wrapper downloads Maven on first use. Run the API from the repository root in a terminal.

```sh
export JWT_SECRET="$(openssl rand -hex 32)"
export INITIAL_ADMIN_EMAIL=owner@example.com
export INITIAL_ADMIN_PASSWORD="$(openssl rand -hex 24)"
sh mvnw spring-boot:run
```

On Windows with PowerShell 7.2 or newer use the following commands.

```powershell
$env:JWT_SECRET = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:INITIAL_ADMIN_EMAIL = 'owner@example.com'
$env:INITIAL_ADMIN_PASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
.\mvnw.cmd spring-boot:run
```

For local admin access, save the generated initial password privately before starting the server or supply your own random value of at least 16 characters. The initializer only creates a new account when there is no enabled administrator and the email is unused. Change the password in Settings after signing in.

Start the dashboard in a second terminal.

```sh
python -m http.server 5173 --directory attendance-ui
```

Open [localhost:5173](http://localhost:5173) and [local Swagger UI](http://localhost:8080/swagger-ui.html). The dashboard defaults to localhost:8080 on local hosts. Open [the sample dashboard](http://localhost:5173/?demo=1) to try the UI without starting Java.

H2 data disappears when the local API stops. For PostgreSQL, set the environment variables listed in [.env.example](.env.example) through your shell or host. Spring does not automatically load that file. Keep SQL_INIT_MODE set to never on persistent databases. CORS_ALLOWED_ORIGINS takes a comma-separated list of exact browser origins.

## Verification

```sh
sh mvnw -B verify
node --check attendance-ui/app.js
node --test tests/reports.test.js
```

Run `sh mvnw -B -DpostgresTests=true verify` with Docker to include PostgreSQL 16 Testcontainers. CI runs this on Java 17, repeats the database suite on PostgreSQL 17, and verifies both fresh installs and upgrades with existing attendance data.

For the Chromium suite, run `npm ci`, `npx playwright install chromium`, then `CI=1 npm run e2e` after Maven verification. The suite starts its own API with an isolated in-memory database and a static server on ports 8080 and 5193. Stop any existing listeners first. Without CI it uses installed Chrome. GitHub Actions also publishes the JaCoCo HTML report.

### Account security

Changing a password invalidates existing sessions. For verification and recovery, set `MAIL_FROM` to a bare verified sender address and set `BREVO_API_KEY` in the hosting environment. Resend remains available through `RESEND_API_KEY` when Brevo is unset. Use only one provider. Leave both keys unset to disable delivery. The readiness flag checks configuration only. A provider failure discards the pending code. No test messages are sent by CI. MailTest captures codes in memory with a mock and checks purpose and single use without sending mail. An email confirmation never grants staff privileges or automatically links a student.

### Course access and reports

An instructor registers first. An admin verifies the person and account, opens **Courses > Faculty**, enters the registered email and confirms the assignment. Linked student accounts cannot be promoted. After promotion the instructor signs in again. Removing the last assignment also revokes roster access. Faculty see the union of their assigned rosters. Each attendance record requires both a course assignment and a current enrollment in that same course.

Admins open **Courses > Roster**, clear **Show enrolled students only**, search and select **Enroll**. Check the box again to review or remove enrollments. V4 starts with empty rosters. Existing marks remain available to admins and linked students. Removing enrollment hides those marks from faculty, and re-enrolling restores access. Admins can still mark attendance without enrolling a student.

Use `PUT` or `DELETE /api/admin/courses/{courseId}/enrollments/{studentId}` to manage membership. Filter `/api/students/page` by `courseId` for one roster.

Use zero-based `page` and `size` (1 to 100) on `/api/students/page`, `/api/courses/page`, `/api/reports/attendance` and `/api/reports/summary`. Directory searches accept `q`. Attendance accepts `date`, `status` and `courseId`. The API streams filtered CSV. The default CSV download works at any size that fits browser memory. For more than 1,000 matches, supported browsers also offer **Stream CSV to disk** to avoid buffering the file. Leave this unchecked in embedded browsers that block native pickers. The large demo also supports this option. It writes 100 records at a time through the same file stream as the API. To test manually, open the large demo in desktop Chrome or Edge, choose Attendance, check Stream CSV to disk, click Export CSV and choose a new file. Compare the saved file with the standard download and confirm 1,200 marks. Changing the filter resets the checkbox.

### Database upgrades

Flyway applies versioned migrations before Hibernate validates the schema. For an existing Hibernate database only, back up and verify it matches V1 before enabling `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` for the first upgrade. Confirm all migrations through V5 succeeded, then disable baselining. Empty databases start at V1 automatically.

Use Node.js 22 or later for the reporting tests. The Java tests cover authentication, access boundaries, enrollment linking, attendance integrity, CORS and query counts. JavaScript tests cover data reconciliation, the read-only demo and CSV formatting.

## Deployment

Render serves the static files from `attendance-ui/` and builds the Spring Boot service from the root Dockerfile. The API connects to PostgreSQL using JDBC. See [database operations](docs/database.md) for migration and recovery. The hosted API may take time to wake up. The read-only demo remains independent of the database.
