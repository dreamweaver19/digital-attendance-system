# PostgreSQL migration and recovery

Use a dedicated PostgreSQL role and an empty private schema outside the Data API. On Supabase use the session pooler on port 5432, the role plus project reference as the login, and a JDBC URL with TLS and currentSchema. Set the role search path to the private schema. Keep secrets in service settings. Do not use the project owner or a public browser key.

## Small database cutover

1. Check database health and take a backup. Deploy V5 on the source with ATTENDIQ_MAINTENANCE=true. Verify the health endpoint is up and API calls return 503. Wait for the previous instance to drain. Pause any other writers.
2. Keep DATABASE_URL, DATABASE_USERNAME and DATABASE_PASSWORD pointed at the source. Set SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME and SPRING_DATASOURCE_PASSWORD to the destination. Set ATTENDIQ_COPY=true, SQL_INIT_MODE=never and SPRING_FLYWAY_BASELINE_ON_MIGRATE=false. Deploy with maintenance still enabled.
3. The transfer applies Flyway on the destination and reads a repeatable snapshot of the source. It refuses populated tables, copies nine application tables in dependency order and advances identity sequences. Every field is compared before committing. The completion marker prevents repeated imports. Flyway history is local to each database. This implementation batches a table in memory. Use a managed migration for large datasets.
4. Check the per-table counts, the completion marker, migration history and service health. Before reopening writes, a failed cutover can be reverted by removing all three SPRING_DATASOURCE overrides and disabling ATTENDIQ_COPY. The original source remains intact.
5. After verification, disable ATTENDIQ_COPY and ATTENDIQ_MAINTENANCE. Redeploy and smoke-test registration, login, enrollment, two periods, edits and restricted exports. Retire the old credentials after the recovery window. After new writes, reconcile changes before any rollback.

## Scheduled backups on Supabase

The hosted installation runs [the operator script](../ops/snapshots.sql) outside Flyway. It needs the project operator, pg_cron and the eleven-table cutover schema. Never run this as the browser or application role. On a new installation check the manifest, including the transfer marker, before scheduling. Update the manifest and foreign key checks as the schema evolves.

| Job | UTC | Activity |
| --- | --- | --- |
| attendiq-nightly | 02:15 | Copy all tables at repeatable-read isolation, verify all values, preserve identity counters and rebuild foreign keys in a private schema. |
| attendiq-restore-check | 02:25 | Restore the latest snapshot into a fresh schema, compare every table and validate foreign keys. Remove the rehearsal copy on success. |

After successful verification the seven most recent verified snapshots are retained. Failed checks do not trigger pruning. Review missed runs, unverified copies and free disk space regularly. The scheduler requires a running project. The database operator can inspect recent runs with the following queries.

```sql
select j.jobname, d.start_time, d.end_time, d.status, d.return_message
from cron.job j join cron.job_run_details d using(jobid)
where j.jobname in ('attendiq-nightly','attendiq-restore-check')
order by d.start_time desc limit 14;

select snapshot, captured_at, verified_at, counts, fk_count
from attendiq_ops.runs order by captured_at desc;

select attendiq_ops.verify_latest();
```

For a manual recovery drill, use a new schema name with a 14-digit timestamp. First check that the source exists and has a verification time. The function refuses an existing destination. The rollback removes the rehearsal copy without touching the live schema.

```sql
begin;
select attendiq_ops.copy_checked(
  (select snapshot from attendiq_ops.runs where verified_at is not null order by captured_at desc limit 1),
  ('aq_restore_' || to_char(clock_timestamp() at time zone 'UTC','YYYYMMDDHH24MISS'))::name);
rollback;
```

A recovery cutover is separate. Restrict writes, reconcile newer changes and restore into an isolated database first. Reapply ownership, privileges and any application-specific policies before opening access. Invalidate sessions and outstanding account codes before resuming traffic. The operator job covers the current tables, their indexes, constraints and identities. It does not archive project settings, role definitions, external files or secrets.

## Independent backups

The scheduled snapshots remain in the same database. Loss of the entire project would also remove them. The hosted installation additionally uses a separate local job to encrypt a custom PostgreSQL dump with AES-256-GCM before uploading it to private Google Drive. The account-specific job, credentials and recovery key are outside this repository. Keep an offline copy of the key separate from the backup destination. The computer must be online and the local scheduler and Drive connection available.

A provider-specific column option named `pg_attver` may be unsupported on stock PostgreSQL. During a local rehearsal, strip only its individual ALTER COLUMN directives from pre-data DDL. Preserve data and post-data constraints. Keep the original encrypted archive unchanged.


Use a protected PostgreSQL service file and password file with restricted permissions. Run pg_dump with a compatible client and store backups in encrypted storage outside the host. Rehearse restoration in a separate empty database with a distinct service entry.

```sh
pg_dump --dbname=service=attendiq --schema=attendiq --format=custom --file=attendiq.dump
pg_restore --list attendiq.dump
pg_restore --dbname=service=attendiq_rehearsal --no-owner --no-acl --exit-on-error --single-transaction attendiq.dump
```

Check table counts and identity sequences, validate migrations and verify role isolation on the restored instance. Protect dumps like production data. They contain account hashes and attendance records.
