package com.attendance.controller;

import com.attendance.dto.AttendanceRequest;
import com.attendance.dto.AttendanceResponse;
import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.service.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
@Tag(name = "Attendance", description = "Attendance marking, querying, and analytics")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    public java.util.Map<String,Integer> bulk(@Valid @RequestBody com.attendance.dto.BulkRequest request) {
        return java.util.Map.of("saved", attendanceService.bulk(request));
    }

    @GetMapping("/{id}/audit")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    public List<java.util.Map<String,Object>> audit(@PathVariable Long id) {
        return attendanceService.auditTrail(id);
    }

    @PostMapping("/mark")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Mark attendance for a student")
    public AttendanceResponse markAttendance(@Valid @RequestBody AttendanceRequest request) {
        return attendanceService.markAttendance(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACULTY')")
    @Operation(summary = "Edit an existing attendance record")
    public AttendanceResponse editAttendance(@PathVariable Long id, @Valid @RequestBody AttendanceRequest request) {
        return attendanceService.editAttendance(id, request);
    }

    @GetMapping("/mine")
    public List<AttendanceResponse> mine(java.security.Principal principal) {
        return attendanceService.myAttendance(principal.getName());
    }

    @GetMapping("/mine/summary")
    public List<AttendanceSummaryDto> mySummary(java.security.Principal principal) {
        return attendanceService.mySummary(principal.getName());
    }

    @GetMapping("/all")
    @Operation(summary = "Get all attendance records")
    public List<AttendanceResponse> getAll() {
        return attendanceService.getAllAttendance();
    }

    @GetMapping("/student/{studentId}")
    @Operation(summary = "Get attendance for a specific student")
    public List<AttendanceResponse> getByStudent(@PathVariable Long studentId) {
        return attendanceService.getAttendanceByStudent(studentId);
    }

    @GetMapping("/date/{date}")
    @Operation(summary = "Get attendance for a specific date")
    public List<AttendanceResponse> getByDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return attendanceService.getAttendanceByDate(date);
    }

    @GetMapping("/course/{courseId}")
    @Operation(summary = "Get attendance for a specific course")
    public List<AttendanceResponse> getByCourse(@PathVariable Long courseId) {
        return attendanceService.getAttendanceByCourse(courseId);
    }

    @GetMapping("/student/{studentId}/range")
    @Operation(summary = "Get attendance for a student within a date range")
    public List<AttendanceResponse> getByStudentAndDateRange(
            @PathVariable Long studentId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return attendanceService.getAttendanceByStudentAndDateRange(studentId, from, to);
    }

    @GetMapping("/summary")
    @Operation(summary = "Get attendance summary for all students")
    public List<AttendanceSummaryDto> getSummary() {
        return attendanceService.getAttendanceSummary();
    }

    @GetMapping("/summary/student/{studentId}")
    @Operation(summary = "Get attendance summary for a specific student")
    public AttendanceSummaryDto getStudentSummary(@PathVariable Long studentId) {
        return attendanceService.getStudentAttendanceSummary(studentId);
    }
}
