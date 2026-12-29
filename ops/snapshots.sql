-- Run as the project operator in the Supabase SQL editor. No application secrets required.
create extension if not exists pg_cron with schema pg_catalog;
create schema if not exists attendiq_ops authorization postgres;
revoke all on schema attendiq_ops from public, anon, authenticated, attendiq_app;

create table if not exists attendiq_ops.runs (
  snapshot name primary key,
  captured_at timestamptz not null default clock_timestamp(),
  verified_at timestamptz,
  counts jsonb not null,
  fk_count integer not null
);

-- Only accepts the app and operator-created snapshot schemas as sources.
-- Destinations must be new schemas. Never overwrite a running database.
create or replace function attendiq_ops.copy_checked(src name, dst name)
returns jsonb language plpgsql security invoker set search_path = pg_catalog as $fn$
declare
  t text;
  k record;
  n bigint;
  seqsrc text;
  seqdst text;
  next_id bigint;
  info jsonb := '{}'::jsonb;
  differs boolean;
  names text[];
begin
  if src <> 'attendiq' and not exists (select 1 from attendiq_ops.runs where snapshot=src) then
    raise exception 'Unknown source';
  end if;
  if dst !~ '^aq_(snap|restore)_[0-9]{14}$' then raise exception 'Invalid destination'; end if;
  execute format('create schema %I',dst);
  execute format('revoke all on schema %I from public, anon, authenticated, attendiq_app',dst);
  names := array['users','students','courses','faculty_courses','course_enrollments',
    'class_sessions','attendance','attendance_audit','account_codes','flyway_schema_history','attendiq_transfer_complete'];
  if exists(select 1 from pg_tables where schemaname=src and not (tablename=any(names))) then
    raise exception 'Unexpected table in source. Review backup manifest';
  end if;
  foreach t in array names loop
    execute format('create table %I.%I (like %I.%I including all)',dst,t,src,t);
    execute format('insert into %I.%I overriding system value select * from %I.%I',dst,t,src,t);
    get diagnostics n = row_count;
    info := info || jsonb_build_object(t,n);
    execute format('select exists ((table %1$I.%3$I except all table %2$I.%3$I)
                         union all (table %2$I.%3$I except all table %1$I.%3$I))',src,dst,t) into differs;
    if differs then raise exception 'Data mismatch in %',t; end if;
    if t in ('users','students','courses','attendance','attendance_audit') then
      seqsrc := pg_get_serial_sequence(format('%I.%I',src,t),'id');
      seqdst := pg_get_serial_sequence(format('%I.%I',dst,t),'id');
      if seqdst is null or seqsrc is null or seqdst=seqsrc then raise exception 'Missing independent identity'; end if;
      execute format('select last_value + is_called::int from %s',seqsrc::regclass) into next_id;
      execute format('select greatest($1,coalesce(max(id),0)+1) from %I.%I',dst,t) into next_id using next_id;
      perform setval(seqdst::regclass,next_id,false);
    end if;
  end loop;

  -- LIKE copies keys and indexes but PostgreSQL requires foreign keys separately.
  for k in select c.relname, con.conname, pg_get_constraintdef(con.oid) as definition
    from pg_constraint con join pg_class c on c.oid=con.conrelid
    where con.connamespace=src::regnamespace and con.contype='f'
  loop
    execute format('alter table %I.%I add constraint %I %s',dst,k.relname,k.conname,
      replace(k.definition,format('REFERENCES %I.',src),format('REFERENCES %I.',dst)));
  end loop;
  if exists (select 1 from pg_constraint c join pg_class r on r.oid=c.confrelid
    where c.connamespace=dst::regnamespace and c.contype='f'
      and (not c.convalidated or r.relnamespace<>dst::regnamespace)) then
    raise exception 'Restore references an external table';
  end if;
  return info;
end
$fn$;

create or replace function attendiq_ops.capture()
returns void language plpgsql security invoker set search_path=pg_catalog set lock_timeout='5s' as $fn$
declare
  dest name := 'aq_snap_'||to_char(clock_timestamp() at time zone 'UTC','YYYYMMDDHH24MISS');
  counts jsonb;
begin
  if current_setting('transaction_isolation') not in ('repeatable read','serializable') then
    raise exception 'A consistent snapshot is required';
  end if;
  perform pg_advisory_xact_lock(80612004);
  counts := attendiq_ops.copy_checked('attendiq',dest);
  insert into attendiq_ops.runs(snapshot,counts,fk_count)
    select dest,counts,count(*) from pg_constraint where connamespace=dest::regnamespace and contype='f';
end
$fn$;

create or replace function attendiq_ops.verify_latest()
returns void language plpgsql security invoker set search_path=pg_catalog set lock_timeout='5s' as $fn$
declare
  probe name := 'aq_restore_'||to_char(clock_timestamp() at time zone 'UTC','YYYYMMDDHH24MISS');
  backup attendiq_ops.runs%rowtype;
  old name;
  valid_fk integer;
begin
  perform pg_advisory_xact_lock(80612004);
  select * into strict backup from attendiq_ops.runs order by captured_at desc limit 1;
  if backup.captured_at < now()-interval '25 hours' then raise exception 'Stale backup'; end if;
  if attendiq_ops.copy_checked(backup.snapshot,probe) <> backup.counts then raise exception 'Bad counts'; end if;
  select count(*) into valid_fk from pg_constraint where connamespace=probe::regnamespace and contype='f' and convalidated;
  if valid_fk<>backup.fk_count or valid_fk < 11 then raise exception 'Missing foreign keys'; end if;
  -- Rehearsal only. This schema was created within this transaction.
  execute format('drop schema %I cascade',probe);
  update attendiq_ops.runs set verified_at=clock_timestamp() where snapshot=backup.snapshot;
  -- Keep at least seven successful snapshots. Never prune after a failed restore.
  for old in select snapshot from attendiq_ops.runs where verified_at is not null
    and snapshot::text ~ '^aq_snap_[0-9]{14}$' order by captured_at desc offset 7
  loop
    execute format('drop schema %I cascade',old);
    delete from attendiq_ops.runs where snapshot=old;
  end loop;
end
$fn$;
revoke all on all functions in schema attendiq_ops from public, anon, authenticated, attendiq_app;
revoke all on all tables in schema attendiq_ops from public, anon, authenticated, attendiq_app;
select cron.schedule('attendiq-nightly','15 2 * * *',
  'begin isolation level repeatable read; select attendiq_ops.capture(); commit;');
select cron.schedule('attendiq-restore-check','25 2 * * *','select attendiq_ops.verify_latest();');
