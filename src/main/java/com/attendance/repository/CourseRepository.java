package com.attendance.repository;

import com.attendance.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for course management.
 */
public interface CourseRepository extends JpaRepository<Course, Long> {

    Optional<Course> findByCode(String code);

    boolean existsByCode(String code);

    List<Course> findByActiveTrue();

    List<Course> findByDepartmentIgnoreCase(String department);
}
