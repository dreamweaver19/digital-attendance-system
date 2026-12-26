package com.attendance.service;

import com.attendance.dto.AttendanceRequest;
import com.attendance.dto.AttendanceResponse;
import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.exception.BadRequestException;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Attendance;
import com.attendance.model.AttendanceStatus;
import com.attendance.model.Student;
import com.attendance.repository.AttendanceRepository;
import com.attendance.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceService.class);

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;

    private final com.attendance.repository.UserRepository accounts;

    public AttendanceService(AttendanceRepository attendanceRepository, StudentRepository studentRepository,
                             com.attendance.repository.UserRepository accounts) {
        this.accounts = accounts;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
    }

    private java.util.Optional<Student> linkedStudent(String email) {
        return accounts.findByEmail(email).flatMap(user -> studentRepository.findByLinkedUserId(user.getId()));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> myAttendance(String email) {
        return linkedStudent(email).map(student -> getAttendanceByStudent(student.getId())).orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryDto> mySummary(String email) {
        return linkedStudent(email).stream().map(this::buildSummary).toList();
    }

    @Transactional
    public AttendanceResponse markAttendance(AttendanceRequest request) {
        Student student = studentRepository.findById(request.getStudentId())
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + request.getStudentId()));

        if (attendanceRepository.existsByStudentIdAndCourseIdAndDate(
                request.getStudentId(), request.getCourseId(), request.getDate())) {
            throw new BadRequestException(
                    "Attendance already marked for this student, course, and date. Use edit to update.");
        }

        String markedBy = SecurityContextHolder.getContext().getAuthentication().getName();

        Attendance attendance = new Attendance();
        attendance.setStudent(student);
        attendance.setCourseId(request.getCourseId());
        attendance.setDate(request.getDate());
        attendance.setStatus(request.getStatus());
        attendance.setRemarks(request.getRemarks());

        Attendance saved = attendanceRepository.save(attendance);
        log.info("Attendance marked: student={}, course={}, date={}, status={} by {}",
                student.getName(), request.getCourseId(), request.getDate(), request.getStatus(), markedBy);
        return toResponse(saved);
    }

    @Transactional
    public AttendanceResponse editAttendance(Long id, AttendanceRequest request) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Attendance record not found with id: " + id));
        attendance.setStatus(request.getStatus());
        attendance.setRemarks(request.getRemarks());
        if (request.getDate() != null) attendance.setDate(request.getDate());
        Attendance saved = attendanceRepository.save(attendance);
        log.info("Attendance edited: id={}, new status={}", id, request.getStatus());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAllAttendance() {
        return attendanceRepository.findAllWithStudent().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByStudent(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new NotFoundException("Student not found with id: " + studentId);
        }
        return attendanceRepository.findByStudentIdOrderByDateDesc(studentId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByDate(LocalDate date) {
        return attendanceRepository.findByDateWithStudent(date).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByCourse(Long courseId) {
        return attendanceRepository.findByCourseIdOrderByDateDesc(courseId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByStudentAndDateRange(Long studentId, LocalDate from, LocalDate to) {
        return attendanceRepository.findByStudentIdAndDateBetweenOrderByDateDesc(studentId, from, to)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryDto> getAttendanceSummary() {
        List<Student> students = studentRepository.findAll();
        List<AttendanceSummaryDto> summaries = new ArrayList<>();
        for (Student student : students) {
            summaries.add(buildSummary(student));
        }
        return summaries;
    }

    @Transactional(readOnly = true)
    public AttendanceSummaryDto getStudentAttendanceSummary(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + studentId));
        return buildSummary(student);
    }

    private AttendanceSummaryDto buildSummary(Student student) {
        long total   = attendanceRepository.countByStudentId(student.getId());
        long present = attendanceRepository.countByStudentIdAndStatus(student.getId(), AttendanceStatus.PRESENT);
        long absent  = attendanceRepository.countByStudentIdAndStatus(student.getId(), AttendanceStatus.ABSENT);
        long late    = attendanceRepository.countByStudentIdAndStatus(student.getId(), AttendanceStatus.LATE);
        long excused = attendanceRepository.countByStudentIdAndStatus(student.getId(), AttendanceStatus.EXCUSED);
        double pct   = total > 0 ? Math.round(((double) present / total) * 10000.0) / 100.0 : 0.0;

        AttendanceSummaryDto dto = new AttendanceSummaryDto();
        dto.setStudentId(student.getId());
        dto.setStudentName(student.getName());
        dto.setStudentEmail(student.getEmail());
        dto.setTotalClasses(total);
        dto.setPresentCount(present);
        dto.setAbsentCount(absent);
        dto.setLateCount(late);
        dto.setExcusedCount(excused);
        dto.setAttendancePercentage(pct);
        dto.setLowAttendance(pct < 75.0 && total > 0);
        return dto;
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
