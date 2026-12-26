package com.attendance.controller;

import com.attendance.service.CourseAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/courses/{courseId}/faculty")
@PreAuthorize("hasRole('ADMIN')")
public class FacultyController {
    private final CourseAccess access;

    public FacultyController(CourseAccess access) { this.access = access; }

    public record Assignment(@Email @NotBlank String email, boolean promote) {}

    @GetMapping
    public List<CourseAccess.Instructor> list(@PathVariable Long courseId) {
        return access.instructors(courseId);
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@PathVariable Long courseId, @Valid @RequestBody Assignment request) {
        access.assign(courseId, request.email(), request.promote());
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable Long courseId, @PathVariable Long userId) {
        access.revoke(courseId, userId);
    }
}
