package com.attendance;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@EnabledIfSystemProperty(named = "postgresTests", matches = "true")
class PostgresTest extends AttendanceAccessTest {
    @Container
    static final PostgreSQLContainer<?> database = new PostgreSQLContainer<>(
            System.getProperty("postgresImage", "postgres:16-alpine"));

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", database::getJdbcUrl);
        registry.add("spring.datasource.username", database::getUsername);
        registry.add("spring.datasource.password", database::getPassword);
        registry.add("spring.datasource.driver-class-name", database::getDriverClassName);
    }

    @Test
    void upgradesNonEmptySchemaAndPreservesHistory() throws Exception {
        var config = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                database.getPassword()).schemas("legacy").baselineOnMigrate(true).baselineVersion("1");
        try (var connection = DriverManager.getConnection(database.getJdbcUrl(), database.getUsername(),
                database.getPassword()); var sql = connection.createStatement()) {
            sql.execute("create schema legacy");
            sql.execute("set search_path to legacy");
            try (var input = getClass().getResourceAsStream("/db/migration/V1__initial_schema.sql")) {
                sql.execute(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
            sql.execute("insert into students(name,email) values ('Demo','sample@example.com')");
            sql.execute("insert into courses(name,code,active) values ('Sample','SAMPLE',true)");
            sql.execute("insert into attendance(student_id, course_id, date, status) values (1,1,current_date,'LATE')");
            var flyway = config.load();
            assertEquals(4, flyway.migrate().migrationsExecuted);
            assertEquals(0, flyway.migrate().migrationsExecuted);
            flyway.validate();
            try (var rs = sql.executeQuery("select count(*) from course_enrollments")) {
                assertTrue(rs.next());
                assertEquals(0, rs.getInt(1));
            }
            try (var rs = sql.executeQuery("select status from attendance")) {
                assertTrue(rs.next());
                assertEquals("LATE", rs.getString(1));
            }
            Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
                    .schemas("destination").load().migrate();
            try (var target = DriverManager.getConnection(database.getJdbcUrl(), database.getUsername(),
                    database.getPassword()); var dest = target.createStatement()) {
                dest.execute("set search_path to destination");
                DatabaseTransfer.copy(connection, target);
                try (var rs = dest.executeQuery("select status, period_no from attendance")) {
                    assertTrue(rs.next());
                    assertEquals("LATE", rs.getString(1));
                    assertEquals(1, rs.getInt(2));
                }
                dest.execute("insert into students(name,email) values ('Next','second@example.com')");
                target.commit();
                assertThrows(java.sql.SQLException.class, () -> DatabaseTransfer.copy(connection, target));
            }
            connection.setAutoCommit(true);
            connection.setReadOnly(false);
            assertThrows(java.sql.SQLException.class, () ->
                sql.execute("insert into attendance(student_id,course_id,date,status) values (1,1,current_date,'PRESENT')"));
        }
    }
}
