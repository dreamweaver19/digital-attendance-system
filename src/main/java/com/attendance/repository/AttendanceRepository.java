package com.attendance.repository;

import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.model.Attendance;
import com.attendance.model.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository for attendance records with optimized query methods.
 */
public interface AttendanceRepository extends JpaRepository<Attendance, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Attendance> {

    List<Attendance> findByStudentIdOrderByDateDesc(Long studentId);

    List<Attendance> findByCourseIdOrderByDateDesc(Long courseId);

    List<Attendance> findByDateOrderByStudentId(LocalDate date);

    List<Attendance> findByStudentIdAndDateBetweenOrderByDateDesc(
            Long studentId, LocalDate from, LocalDate to);

    List<Attendance> findByCourseIdAndDateOrderByStudentId(Long courseId, LocalDate date);

    long countByStatus(AttendanceStatus status);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Attendance a where a.id=:id")
    java.util.Optional<Attendance> lockMark(@Param("id") Long id);

    boolean existsByCourseId(Long courseId);

    boolean existsByStudentId(Long studentId);

    // Keep students with no marks. Count the joined ID, not the outer row.
    @Query("""
            select new com.attendance.dto.AttendanceSummaryDto(
                s.id, s.name, s.email, count(a.id),
                sum(case when a.status = com.attendance.model.AttendanceStatus.PRESENT then 1 else 0 end),
                sum(case when a.status = com.attendance.model.AttendanceStatus.ABSENT then 1 else 0 end),
                sum(case when a.status = com.attendance.model.AttendanceStatus.LATE then 1 else 0 end),
                sum(case when a.status = com.attendance.model.AttendanceStatus.EXCUSED then 1 else 0 end))
            from Student s left join s.enrollments c on :restricted = true and c.id in :courses
            left join Attendance a on a.student.id = s.id and (:restricted = false or a.courseId = c.id)
            where s.id = coalesce(:studentId, s.id)
              and (:restricted = false or c.id is not null)
            group by s.id, s.name, s.email
            order by s.name, s.id
            """)
    List<AttendanceSummaryDto> summarize(@Param("studentId") Long studentId, @Param("restricted") boolean restricted,
                                         @Param("courses") List<Long> courses, org.springframework.data.domain.Pageable page);

    @Query("""
            select count(s) from Student s where s.id in (
                select a.student.id from Attendance a group by a.student.id
                having sum(case when a.status = com.attendance.model.AttendanceStatus.PRESENT
                                then 1 else 0 end) * 4 < count(a.id) * 3)
            """)
    long countBelowThreshold();

    long countByDate(LocalDate date);

    long countByDateAndStatus(LocalDate date, AttendanceStatus status);

    boolean existsByStudentIdAndCourseIdAndDateAndPeriod(Long studentId, Long courseId, LocalDate date, int period);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.student WHERE a.date = :date ORDER BY a.student.name")
    List<Attendance> findByDateWithStudent(@Param("date") LocalDate date);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.student ORDER BY a.date DESC, a.student.name ASC")
    List<Attendance> findAllWithStudent();
}