package com.attendance.repository;

import com.attendance.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Repository for student data with search and lookup queries.
 */
public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByLinkedUserId(Long userId);

    Optional<Student> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRollNumber(String rollNumber);

    List<Student> findByDepartmentIgnoreCase(String department);

    List<Student> findBySemester(String semester);

    @Query("""
            SELECT s FROM Student s
            WHERE LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(COALESCE(s.rollNumber, '')) LIKE LOWER(CONCAT('%', :query, '%'))
            ORDER BY s.name ASC
            """)
    List<Student> searchByNameOrEmailOrRollNumber(@Param("query") String query);

    @org.springframework.data.jpa.repository.Query("""
        select e from Student e where (lower(coalesce(e.name, '')) like lower(concat('%',:q,'%')) or lower(coalesce(e.email, '')) like lower(concat('%',:q,'%')) or lower(coalesce(e.rollNumber, '')) like lower(concat('%',:q,'%')) or lower(coalesce(e.department, '')) like lower(concat('%',:q,'%')))
        order by e.name, e.id
        """)
    org.springframework.data.domain.Page<Student> browse(String q, org.springframework.data.domain.Pageable page);
}
