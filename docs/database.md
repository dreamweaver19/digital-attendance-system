# PostgreSQL migration and recovery

Use a dedicated PostgreSQL role and an empty private schema outside the Data API. On Supabase use the session pooler on port 5432, the role plus project reference as the login, and a JDBC URL with TLS and currentSchema. Set the role search path to the private schema. Keep secrets in service settings. Do not use the project owner or a public browser key.

## Small database cutover

1. Check database health and take a backup. Deploy V5 on the source with ATTENDIQ_MAINTENANCE=true. Verify the health endpoint is up and API calls return 503. Wait for the previous instance to drain. Pause any other writers.
2. Keep DATABASE_URL, DATABASE_USERNAME and DATABASE_PASSWORD pointed at the source. Set SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME and SPRING_DATASOURCE_PASSWORD to the destination. Set ATTENDIQ_COPY=true, SQL_INIT_MODE=never and SPRING_FLYWAY_BASELINE_ON_MIGRATE=false. Deploy with maintenance still enabled.
3. The transfer applies Flyway on the destination and reads a repeatable snapshot of the source. It refuses populated tables, copies nine application tables in dependency order and advances identity sequences. Every field is compared before committing. The completion marker prevents repeated imports. Flyway history is local to each database. This implementation batches a table in memory. Use a managed migration for large datasets.
4. Check the per-table counts, the completion marker, migration history and service health. Before reopening writes, a failed cutover can be reverted by removing all three SPRING_DATASOURCE overrides and disabling ATTENDIQ_COPY. The original source remains intact.
5. After verification, disable ATTENDIQ_COPY and ATTENDIQ_MAINTENANCE. Redeploy and smoke-test registration, login, enrollment, two periods, edits and restricted exports. Retire the old credentials after the recovery window. After new writes, reconcile changes before any rollback.

## Backups

Use a protected PostgreSQL service file and password file with restricted permissions. Run pg_dump with a compatible client and store backups in encrypted storage outside the host. Rehearse restoration in a separate empty database with a distinct service entry.

```sh
pg_dump --dbname=service=attendiq --schema=attendiq --format=custom --file=attendiq.dump
pg_restore --list attendiq.dump
pg_restore --dbname=service=attendiq_rehearsal --no-owner --no-acl --exit-on-error --single-transaction attendiq.dump
```

Check table counts and identity sequences, validate migrations and verify role isolation on the restored instance. Protect dumps like production data. They contain account hashes and attendance records.
