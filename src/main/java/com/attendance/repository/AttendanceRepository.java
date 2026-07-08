package com.attendance.repository;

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
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    List<Attendance> findByStudentIdOrderByDateDesc(Long studentId);

    List<Attendance> findByCourseIdOrderByDateDesc(Long courseId);

    List<Attendance> findByDateOrderByStudentId(LocalDate date);

    List<Attendance> findByStudentIdAndDateBetweenOrderByDateDesc(
            Long studentId, LocalDate from, LocalDate to);

    List<Attendance> findByCourseIdAndDateOrderByStudentId(Long courseId, LocalDate date);

    long countByStatus(AttendanceStatus status);

    long countByStudentIdAndStatus(Long studentId, AttendanceStatus status);

    long countByDate(LocalDate date);

    long countByDateAndStatus(LocalDate date, AttendanceStatus status);

    long countByStudentId(Long studentId);

    boolean existsByStudentIdAndCourseIdAndDate(Long studentId, Long courseId, LocalDate date);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.student WHERE a.date = :date ORDER BY a.student.name")
    List<Attendance> findByDateWithStudent(@Param("date") LocalDate date);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.student ORDER BY a.date DESC, a.student.name ASC")
    List<Attendance> findAllWithStudent();
}