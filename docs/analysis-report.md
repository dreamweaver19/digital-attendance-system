# Engineering notes

## Attendance summary

At [8defa96](https://github.com/dreamweaver19/digital-attendance-system/tree/8defa96), the summary service loaded the roster once and ran five counts per student. The count grew as 1 + 5N even when most students had few records.

The current query joins students to their attendance and groups by student. Counting the joined attendance ID leaves a zero total for students without marks. Conditional sums produce Present, Absent, Late and Excused counts. The dashboard uses a separate grouped threshold query in place of a loop over the roster.

| Fixture | Before | After |
| --- | ---: | ---: |
| 50 students, 196 marks, one student without records | 251 statements | 1 statement |

Run `sh mvnw -Dtest=ReportQueryTest test` and look for the statement count. The fixture flushes inserts, clears the persistence context and resets Hibernate statistics before calling the summary service. The comparison measures prepared statements in H2. It excludes HTTP authentication and rendering. Production latency and capacity remain unmeasured.

## Attendance rules

A session is identified by course, calendar date and period. A student can have one mark per session. V5 assigns existing records to period 1 and starts an audit trail for new writes. Changing status, date or remarks preserves the student and course. A unique key handles concurrent inserts. A course foreign key and explicit service checks preserve history.

The personal endpoints use the signed-in account and an explicit roster link. The public demo uses the same rendering functions with fictional rows and a separate in-browser data source. It never forwards demo operations to the API.

## Deployment checklist and limits

- Before upgrading an existing database, check for duplicate session keys and course references with no matching course. Resolve exceptions with the data owner. Back up the database and verify the new constraints after deployment.
- Flyway manages the schema. CI exercises upgrades on PostgreSQL 16 with Testcontainers. Measure query plans with realistic data before scaling.
- Directory and report tables use server pagination. CSV streams from the API with a buffered browser fallback. Course searches return up to 100 matches. Bulk marking loads up to 500 enrolled students.
- Faculty can access attendance only for assigned courses. An admin must enroll students explicitly. Attendance history never grants access. Removing enrollment hides course records from faculty without deleting them.
- Define data retention, maintain independent encrypted backups in addition to the scheduled in-project restore drills before using real student data. Password recovery stays off until a sender is configured.
