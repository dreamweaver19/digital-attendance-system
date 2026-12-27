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

    @org.springframework.data.jpa.repository.Query("""
        select e from Course e where (lower(coalesce(e.name, '')) like lower(concat('%',:q,'%')) or lower(coalesce(e.code, '')) like lower(concat('%',:q,'%')) or lower(coalesce(e.department, '')) like lower(concat('%',:q,'%'))) and (:restricted = false or e.id in :ids)
        order by e.name, e.id
        """)
    org.springframework.data.domain.Page<Course> browse(String q, boolean restricted, List<Long> ids, org.springframework.data.domain.Pageable page);
}
