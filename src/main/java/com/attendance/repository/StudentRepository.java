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

    @Query("""
        select c.id from Student s join s.enrollments c
        where s.linkedUserId = (select u.id from User u where u.email = :email)
        """)
    List<Long> enrolledCourseIds(@Param("email") String email);

    Optional<Student> findByLinkedUserId(Long userId);

    Optional<Student> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRollNumber(String rollNumber);

    List<Student> findByDepartmentIgnoreCase(String department);

    List<Student> findBySemester(String semester);

    @Query("""
        select s from Student s
        where (:restricted = false or exists (
            select c.id from Student st join st.enrollments c
            where st.id = s.id and c.id in :courses))
          and (lower(s.name) like lower(concat('%',:q,'%'))
            or lower(s.email) like lower(concat('%',:q,'%'))
            or lower(coalesce(s.rollNumber,'')) like lower(concat('%',:q,'%'))
            or lower(coalesce(s.department,'')) like lower(concat('%',:q,'%')))
        order by s.name, s.id
        """)
    org.springframework.data.domain.Page<Student> browse(String q, boolean restricted, List<Long> courses,
                                                          org.springframework.data.domain.Pageable page);

    @Query("select count(c) > 0 from Student s join s.enrollments c where s.id=:studentId and c.id in :courses")
    boolean enrolled(Long studentId, List<Long> courses);
}
