package com.attendance.service;

import com.attendance.exception.BadRequestException;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Role;
import com.attendance.model.User;
import com.attendance.repository.CourseRepository;
import com.attendance.repository.StudentRepository;
import com.attendance.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class CourseAccess {
    private final UserRepository users;
    private final CourseRepository courses;
    private final StudentRepository students;

    public CourseAccess(UserRepository users, CourseRepository courses, StudentRepository students) {
        this.users = users;
        this.courses = courses;
        this.students = students;
    }

    public boolean faculty() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_FACULTY"));
    }

    public List<Long> assignedIds() {
        return users.assignedIds(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    public boolean admin() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    public List<Long> visibleCourseIds() {
        if (faculty()) return assignedIds();
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT"))) {
            return students.enrolledCourseIds(auth.getName());
        }
        return List.of();
    }

    public boolean hasAssignments() {
        return faculty() && !assignedIds().isEmpty();
    }

    public void check(Long courseId) {
        if (!admin() && !visibleCourseIds().contains(courseId)) {
            throw new AccessDeniedException("Course not assigned");
        }
    }

    public void checkEnrollment(Long courseId, Long studentId) {
        check(courseId);
        if (faculty() && !students.enrolled(studentId, List.of(courseId))) {
            throw new AccessDeniedException("Student outside course roster");
        }
    }

    public void checkStudent(Long studentId) {
        if (faculty()) {
            var ids = assignedIds();
            if (ids.isEmpty() || !students.enrolled(studentId, ids)) {
                throw new NotFoundException("Student not found");
            }
        }
    }

    @Transactional
    public void setEnrollment(Long courseId, Long studentId, boolean enrolled) {
        var course = courses.findById(courseId).orElseThrow(() -> new NotFoundException("Course not found"));
        var student = students.findById(studentId).orElseThrow(() -> new NotFoundException("Student not found"));
        if (enrolled) student.getEnrollments().add(course);
        else student.getEnrollments().remove(course);
    }

    public record Instructor(Long id, String name, String email) {
        Instructor(User user) { this(user.getId(), user.getName(), user.getEmail()); }
    }

    @Transactional(readOnly = true)
    public List<Instructor> instructors(Long courseId) {
        return users.assignedTo(courseId).stream().map(Instructor::new).toList();
    }

    @Transactional
    public void assign(Long courseId, String email, boolean promote) {
        var course = courses.findById(courseId).orElseThrow(() -> new NotFoundException("Course not found"));
        var user = users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new NotFoundException("Register the instructor account first"));
        if (!user.isEnabled() || user.getRole() == Role.ADMIN) {
            throw new BadRequestException("Select an enabled non-admin account");
        }
        if (user.getRole() == Role.STUDENT) {
            if (students.findByLinkedUserId(user.getId()).isPresent()) {
                throw new BadRequestException("Linked students cannot become faculty");
            }
            if (!promote) throw new BadRequestException("Confirm faculty promotion before assigning this account");
            user.setRole(Role.FACULTY);
        }
        user.getCourses().add(course);
    }

    @Transactional
    public void revoke(Long courseId, Long userId) {
        var user = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        user.getCourses().removeIf(course -> course.getId().equals(courseId));
    }
}
