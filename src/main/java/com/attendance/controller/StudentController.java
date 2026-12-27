package com.attendance.controller;

import com.attendance.dto.StudentRequest;
import com.attendance.dto.StudentResponse;
import com.attendance.service.StudentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@PreAuthorize("hasRole('ADMIN') or @courseAccess.hasAssignments()")
@RequestMapping("/api/students")
@Tag(name = "Students", description = "Student profile management")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a new student")
    public StudentResponse addStudent(@Valid @RequestBody StudentRequest request) {
        return studentService.addStudent(request);
    }

    @GetMapping
    @Operation(summary = "Get all students")
    public List<StudentResponse> getStudents() {
        return studentService.getStudents();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get student by ID")
    public StudentResponse getStudent(@PathVariable Long id) {
        return studentService.getStudent(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a student")
    public StudentResponse updateStudent(@PathVariable Long id, @Valid @RequestBody StudentRequest request) {
        return studentService.updateStudent(id, request);
    }

    @PutMapping("/{id}/account")
    @PreAuthorize("hasRole('ADMIN')")
    public StudentResponse linkAccount(@PathVariable Long id, @RequestParam boolean linked) {
        return studentService.linkAccount(id, linked);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a student")
    public void deleteStudent(@PathVariable Long id) {
        studentService.deleteStudent(id);
    }

    @GetMapping("/search")
    @Operation(summary = "Search students")
    public List<StudentResponse> searchStudents(@RequestParam(required = false) String q) {
        return studentService.searchStudents(q);
    }

    // Legacy aliases for frontend compatibility
    @PostMapping("/add")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public StudentResponse addStudentLegacy(@Valid @RequestBody StudentRequest request) {
        return studentService.addStudent(request);
    }

    @GetMapping("/all")
    public List<StudentResponse> getStudentsLegacy() {
        return studentService.getStudents();
    }

    @GetMapping("/page")
    public com.attendance.service.ReportService.Window<StudentResponse> browse(
            @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size, @RequestParam(required=false) Long courseId) {
        return studentService.browse(q, page, size, courseId);
    }
}
