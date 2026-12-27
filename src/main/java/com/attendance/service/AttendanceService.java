package com.attendance.service;

import com.attendance.dto.AttendanceRequest;
import com.attendance.dto.AttendanceResponse;
import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.exception.BadRequestException;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Attendance;
import com.attendance.repository.CourseRepository;
import com.attendance.repository.UserRepository;
import com.attendance.model.Student;
import com.attendance.repository.AttendanceRepository;
import com.attendance.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

@Service
public class AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceService.class);

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;

    private final UserRepository accounts;
    private final CourseRepository courses;
    private final CourseAccess access;

    public AttendanceService(AttendanceRepository attendanceRepository, StudentRepository studentRepository,
                             UserRepository accounts, CourseRepository courses, CourseAccess access) {
        this.access = access;
        this.courses = courses;
        this.accounts = accounts;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
    }

    private Optional<Student> linkedStudent(String email) {
        return accounts.findByEmail(email).flatMap(user -> studentRepository.findByLinkedUserId(user.getId()));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> myAttendance(String email) {
        return linkedStudent(email).map(student -> getAttendanceByStudent(student.getId())).orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryDto> mySummary(String email) {
        return linkedStudent(email).map(student -> summary(student.getId(), Pageable.unpaged()))
                .orElseGet(List::of);
    }

    @Transactional
    public AttendanceResponse markAttendance(AttendanceRequest request) {
        access.checkEnrollment(request.getCourseId(), request.getStudentId());
        Student student = studentRepository.findById(request.getStudentId())
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + request.getStudentId()));

        var course = courses.findById(request.getCourseId())
                .orElseThrow(() -> new NotFoundException("Course not found"));
        if (!course.isActive()) throw new BadRequestException("This course is inactive");

        if (attendanceRepository.existsByStudentIdAndCourseIdAndDate(
                request.getStudentId(), request.getCourseId(), request.getDate())) {
            throw new BadRequestException(
                    "Attendance already marked for this student, course, and date. Use edit to update.");
        }

        String markedBy = SecurityContextHolder.getContext().getAuthentication().getName();

        Attendance attendance = new Attendance();
        attendance.setStudent(student);
        accounts.findByEmail(markedBy).ifPresent(user -> attendance.setMarkedByUserId(user.getId()));
        attendance.setCourseId(request.getCourseId());
        attendance.setDate(request.getDate());
        attendance.setStatus(request.getStatus());
        attendance.setRemarks(request.getRemarks());

        Attendance saved = attendanceRepository.save(attendance);
        log.info("Attendance recorded id={}", saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public AttendanceResponse editAttendance(Long id, AttendanceRequest request) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Attendance record not found with id: " + id));
        access.checkEnrollment(attendance.getCourseId(), attendance.getStudent().getId());
        if (!attendance.getStudent().getId().equals(request.getStudentId())
                || !attendance.getCourseId().equals(request.getCourseId())) {
            throw new BadRequestException("An existing mark cannot be reassigned to another student or course");
        }
        if (!attendance.getDate().equals(request.getDate())
                && attendanceRepository.existsByStudentIdAndCourseIdAndDate(
                        request.getStudentId(), request.getCourseId(), request.getDate())) {
            throw new BadRequestException("Attendance already exists for this date");
        }
        attendance.setStatus(request.getStatus());
        attendance.setRemarks(request.getRemarks());
        attendance.setDate(request.getDate());
        Attendance saved = attendanceRepository.save(attendance);
        log.info("Attendance edited id={}", id);
        return toResponse(saved);
    }

    private List<AttendanceResponse> history(Specification<Attendance> filter) {
        if (access.faculty()) {
            var ids = access.assignedIds();
            if (ids.isEmpty()) return List.of();
            filter = filter.and((a, q, cb) -> cb.and(a.get("courseId").in(ids),
                    cb.equal(a.join("student").join("enrollments").get("id"), a.get("courseId"))));
        }
        return attendanceRepository.findAll(filter, Sort.by("date", "id").descending())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAllAttendance() {
        return history((a, q, cb) -> cb.conjunction());
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByStudent(Long studentId) {
        access.checkStudent(studentId);
        if (!studentRepository.existsById(studentId)) throw new NotFoundException("Student not found");
        return history((a, q, cb) -> cb.equal(a.get("student").get("id"), studentId));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByDate(LocalDate date) {
        return history((a, q, cb) -> cb.equal(a.get("date"), date));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByCourse(Long courseId) {
        access.check(courseId);
        return history((a, q, cb) -> cb.equal(a.get("courseId"), courseId));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByStudentAndDateRange(Long studentId, LocalDate from, LocalDate to) {
        return history((a, q, cb) -> cb.and(cb.equal(a.get("student").get("id"), studentId),
                cb.between(a.get("date"), from, to)));
    }

    public List<AttendanceSummaryDto> summary(Long studentId, Pageable page) {
        boolean restricted = access.faculty();
        var ids = restricted ? access.assignedIds() : List.of(0L);
        if (ids.isEmpty()) return List.of();
        return attendanceRepository.summarize(studentId, restricted, ids, page);
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryDto> getAttendanceSummary() {
        return summary(null, Pageable.unpaged());
    }

    @Transactional(readOnly = true)
    public AttendanceSummaryDto getStudentAttendanceSummary(Long studentId) {
        return summary(studentId, Pageable.unpaged()).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + studentId));
    }

    public AttendanceResponse toResponse(Attendance a) {
        AttendanceResponse r = new AttendanceResponse();
        r.setId(a.getId());
        r.setStudentId(a.getStudent() != null ? a.getStudent().getId() : null);
        r.setStudentName(a.getStudent() != null ? a.getStudent().getName() : "Unknown");
        r.setStudentEmail(a.getStudent() != null ? a.getStudent().getEmail() : null);
        r.setCourseId(a.getCourseId());
        r.setDate(a.getDate());
        r.setStatus(a.getStatus() != null ? a.getStatus().name() : null);
        r.setRemarks(a.getRemarks());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}
