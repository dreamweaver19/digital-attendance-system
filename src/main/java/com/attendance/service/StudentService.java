package com.attendance.service;

import com.attendance.dto.StudentRequest;
import com.attendance.dto.StudentResponse;
import com.attendance.exception.BadRequestException;
import com.attendance.repository.AttendanceRepository;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Student;
import com.attendance.model.Role;
import com.attendance.repository.UserRepository;
import com.attendance.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class StudentService {

    private static final Logger log = LoggerFactory.getLogger(StudentService.class);

    private final StudentRepository studentRepository;

    private final UserRepository accounts;

    private final AttendanceRepository attendance;

    private final CourseAccess access;

    public StudentService(CourseAccess access, AttendanceRepository attendance, StudentRepository studentRepository, UserRepository accounts) {
        this.access = access;
        this.accounts = accounts;
        this.attendance = attendance;
        this.studentRepository = studentRepository;
    }

    @Transactional
    public StudentResponse addStudent(StudentRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (studentRepository.existsByEmail(email)) {
            throw new BadRequestException("A student with this email already exists");
        }
        if (request.getRollNumber() != null && !request.getRollNumber().isBlank()
                && studentRepository.existsByRollNumber(request.getRollNumber().trim())) {
            throw new BadRequestException("A student with this roll number already exists");
        }

        Student student = new Student();
        student.setName(request.getName().trim());
        student.setEmail(email);
        student.setRollNumber(request.getRollNumber() != null ? request.getRollNumber().trim() : null);
        student.setDepartment(request.getDepartment());
        student.setSemester(request.getSemester());
        student.setSection(request.getSection());
        student.setPhone(request.getPhone());

        Student saved = studentRepository.save(student);
        log.info("Added student id={}", saved.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> getStudents() {
        return searchStudents("");
    }

    @Transactional(readOnly = true)
    public StudentResponse getStudent(Long id) {
        access.checkStudent(id);
        return studentRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + id));
    }

    @Transactional
    public StudentResponse updateStudent(Long id, StudentRequest request) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + id));
        String newEmail = normalizeEmail(request.getEmail());
        if (!student.getEmail().equals(newEmail) && studentRepository.existsByEmail(newEmail)) {
            throw new BadRequestException("A student with this email already exists");
        }
        student.setName(request.getName().trim());
        if (!student.getEmail().equals(newEmail)) student.setLinkedUserId(null);
        student.setEmail(newEmail);
        student.setRollNumber(request.getRollNumber() != null ? request.getRollNumber().trim() : null);
        student.setDepartment(request.getDepartment());
        student.setSemester(request.getSemester());
        student.setSection(request.getSection());
        student.setPhone(request.getPhone());
        Student saved = studentRepository.save(student);
        log.info("Updated student id={}", id);
        return toResponse(saved);
    }

    @Transactional
    public StudentResponse linkAccount(Long id, boolean linked) {
        Student student = getStudentEntityById(id);
        if (linked) {
            var account = accounts.findByEmail(student.getEmail())
                    .filter(user -> user.isEnabled() && user.getRole() == Role.STUDENT)
                    .orElseThrow(() -> new BadRequestException("No active student account for this email"));
            student.setLinkedUserId(account.getId());
        } else {
            student.setLinkedUserId(null);
        }
        return toResponse(student);
    }

    @Transactional
    public void deleteStudent(Long id) {
        if (!studentRepository.existsById(id)) {
            throw new NotFoundException("Student not found with id: " + id);
        }
        if (attendance.existsByStudentId(id)) {
            throw new BadRequestException("Cannot delete a student with attendance history");
        }
        studentRepository.deleteById(id);
        log.info("Deleted student id={}", id);
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> searchStudents(String query) {
        return directory(query == null ? "" : query, null, org.springframework.data.domain.Pageable.unpaged())
                .stream().map(this::toResponse).toList();
    }

    private org.springframework.data.domain.Page<Student> directory(String q, Long courseId,
                                                                    org.springframework.data.domain.Pageable page) {
        boolean restricted = courseId != null || access.faculty();
        if (courseId != null) access.check(courseId);
        var ids = courseId != null ? List.of(courseId) : access.faculty() ? access.assignedIds() : List.of(0L);
        if (ids.isEmpty()) return org.springframework.data.domain.Page.empty(page);
        return studentRepository.browse(q.trim(), restricted, ids, page);
    }

    @Transactional(readOnly = true)
    public Student getStudentEntityById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + id));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public StudentResponse toResponse(Student s) {
        StudentResponse r = new StudentResponse();
        r.setId(s.getId());
        r.setLinked(s.getLinkedUserId() != null);
        r.setName(s.getName());
        r.setEmail(s.getEmail());
        r.setRollNumber(s.getRollNumber());
        r.setDepartment(s.getDepartment());
        r.setSemester(s.getSemester());
        r.setSection(s.getSection());
        r.setPhone(s.getPhone());
        r.setCreatedAt(s.getCreatedAt());
        return r;
    }

    @Transactional(readOnly = true)
    public ReportService.Window<StudentResponse> browse(String q, int page, int size, Long courseId) {
        ReportService.validate(page, size);
        var result = directory(q, courseId, org.springframework.data.domain.PageRequest.of(page, size));
        return new ReportService.Window<>(result.stream().map(this::toResponse).toList(), page, size, result.getTotalElements());
    }
}
