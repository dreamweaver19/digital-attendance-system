package com.attendance;

import org.flywaydb.core.Flyway;
import java.sql.*;
import java.util.List;
import java.util.Objects;

/** One-time PostgreSQL cutover for small installations. Run only with source writes paused. */
final class DatabaseTransfer {
    private static final List<String> TABLES = List.of("users", "students", "courses",
            "faculty_courses", "course_enrollments", "class_sessions", "attendance",
            "attendance_audit", "account_codes");

    private static String setting(String name) {
        return Objects.requireNonNull(System.getenv(name), name);
    }

    static void run() {
        String url = setting("SPRING_DATASOURCE_URL");
        String user = setting("SPRING_DATASOURCE_USERNAME");
        String password = setting("SPRING_DATASOURCE_PASSWORD");
        if (!url.startsWith("jdbc:postgresql:") || !url.contains("sslmode=require"))
            throw new IllegalArgumentException("Encrypted PostgreSQL destination required");
        Flyway.configure().dataSource(url, user, password).load().migrate();
        try (var destination = DriverManager.getConnection(url, user, password);
             var check = destination.createStatement();
             var result = check.executeQuery("select to_regclass('attendiq_transfer_complete')")) {
            result.next();
            if (result.getString(1) != null) return;
            try (var source = DriverManager.getConnection(setting("DATABASE_URL"),
                    setting("DATABASE_USERNAME"), setting("DATABASE_PASSWORD"))) {
                copy(source, destination);
            }
        } catch (SQLException ex) {
            // PostgreSQL exception details may include the row being imported.
            throw new IllegalStateException("Transfer failed, SQL state " + ex.getSQLState());
        }
    }

    static void copy(Connection source, Connection target) throws SQLException {
        source.setReadOnly(true);
        source.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        source.setAutoCommit(false);
        target.setAutoCommit(false);
        try (var from = source.createStatement(); var to = target.createStatement()) {
            from.execute("set local time zone 'UTC'");
            to.execute("set local time zone 'UTC'");
            to.execute("create table attendiq_transfer_complete (completed_at timestamptz not null)");
            for (String table : TABLES) {
                try (var existing = to.executeQuery("select 1 from " + table + " limit 1")) {
                    if (existing.next()) throw new SQLException("Destination must be empty");
                }
                String columns;
                try (var empty = to.executeQuery("select * from " + table + " limit 0")) {
                    var meta = empty.getMetaData();
                    var names = new java.util.ArrayList<String>();
                    for (int i = 1; i <= meta.getColumnCount(); i++) names.add(meta.getColumnName(i));
                    columns = String.join(",", names);
                }
                String select = "select " + columns + " from " + table;
                try (var rows = from.executeQuery(select)) {
                    int n = rows.getMetaData().getColumnCount();
                    String params = String.join(",", java.util.Collections.nCopies(n, "?"));
                    try (var insert = target.prepareStatement("insert into " + table + "(" + columns + ") values (" + params + ")")) {
                        while (rows.next()) {
                            for (int i = 1; i <= n; i++) insert.setObject(i, rows.getObject(i));
                            insert.addBatch();
                        }
                        insert.executeBatch();
                    }
                }
                if (List.of("users","students","courses","attendance","attendance_audit").contains(table)) {
                    to.execute("select setval(pg_get_serial_sequence('" + table + "', 'id'), " +
                            "coalesce(max(id),0)+1, false) from " + table);
                }
                // Compare every row using a stable order, including hashes, timestamps and nullable links.
                String ordered = select + (table.equals("class_sessions") ? " order by 1,2,3" : " order by 1,2");
                int count = 0;
                try (var a = from.executeQuery(ordered); var b = to.executeQuery(ordered)) {
                    int n = a.getMetaData().getColumnCount();
                    while (a.next()) {
                        if (!b.next()) throw new SQLException("Missing row");
                        for (int i = 1; i <= n; i++)
                            if (!Objects.equals(a.getString(i), b.getString(i))) throw new SQLException("Mismatch in " + table);
                        count++;
                    }
                    if (b.next()) throw new SQLException("Extra row");
                }
                System.out.println("Transfer verified " + table + " rows=" + count);
            }
            to.execute("insert into attendiq_transfer_complete values (current_timestamp)");
            target.commit();
        } catch (SQLException e) {
            target.rollback();
            throw e;
        } finally {
            source.rollback();
        }
    }
}
