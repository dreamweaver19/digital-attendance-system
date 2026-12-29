package com.attendance;

import com.attendance.model.*;
import com.attendance.service.AttendanceService;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:reports", "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=OFF"})
@Transactional
class ReportQueryTest {
    @Autowired EntityManager em;
    @Autowired AttendanceService service;
    @Autowired com.attendance.service.DashboardService dashboard;

    @Test
    void summaryStatementCount() {
        Course course = new Course();
        course.setName("Demo course");
        course.setCode("RPT");
        em.persist(course);
        for (int day = 1; day <= 4; day++) {
            em.createNativeQuery("insert into class_sessions values (?, ?, 1)")
                .setParameter(1,course.getId()).setParameter(2,LocalDate.of(2026,1,day)).executeUpdate();
        }
        for (int i = 0; i < 50; i++) {
            Student s = new Student();
            s.setName("Student " + i);
            s.setEmail("report" + i + "@example.com");
            em.persist(s);
            if (i == 0) continue;
            for (AttendanceStatus status : AttendanceStatus.values()) {
                Attendance record = new Attendance();
                record.setStudent(s);
                record.setCourseId(course.getId());
                record.setDate(LocalDate.of(2026, 1, 1).plusDays(status.ordinal()));
                record.setStatus(status);
                em.persist(record);
            }
        }
        em.flush();
        em.clear();
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var report = service.getAttendanceSummary();
        long statements = stats.getPrepareStatementCount();
        System.out.println("Report SQL statements = " + statements);
        assertEquals(50, report.size());
        assertEquals(49, dashboard.getStats().getLowAttendanceStudents());
        assertEquals(1, report.stream().filter(r -> r.getTotalClasses() == 0 && !r.isLowAttendance()).count());
        assertEquals(49, report.stream().filter(r -> r.getTotalClasses() == 4 && r.isLowAttendance()
                && r.getAttendancePercentage() == 25.0 && r.getPresentCount() == 1 && r.getAbsentCount() == 1
                && r.getLateCount() == 1 && r.getExcusedCount() == 1).count());
        assertEquals(1, statements);
    }

    @Test
    void databaseRejectsDuplicateSessionsEvenWithoutServiceChecks() {
        Student s = new Student();
        s.setName("Duplicate example");
        s.setEmail("duplicate@example.com");
        em.persist(s);
        Course c = new Course();
        c.setName("Duplicate course");
        c.setCode("DUP");
        em.persist(c);
        em.createNativeQuery("insert into class_sessions values (?, date '2026-05-01', 1)")
                .setParameter(1,c.getId()).executeUpdate();
        Runnable insert = () -> {
            Attendance a = new Attendance();
            a.setStudent(s);
            a.setCourseId(c.getId());
            a.setDate(LocalDate.of(2026, 5, 1));
            a.setStatus(AttendanceStatus.PRESENT);
            em.persist(a);
            em.flush();
        };
        insert.run();
        assertThrows(org.hibernate.exception.ConstraintViolationException.class, insert::run);
    }
}
