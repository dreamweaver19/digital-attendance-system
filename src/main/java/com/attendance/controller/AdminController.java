package com.attendance.controller;

import com.attendance.dto.DashboardStatsDto;
import com.attendance.dto.UserResponse;
import com.attendance.service.AuthService;
import com.attendance.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Admin-only operations: dashboard, user management")
public class AdminController {

    private final DashboardService dashboardService;
    private final AuthService authService;

    public AdminController(DashboardService dashboardService, AuthService authService) {
        this.dashboardService = dashboardService;
        this.authService = authService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Get dashboard statistics")
    public DashboardStatsDto getDashboard() {
        return dashboardService.getStats();
    }

    /** Legacy alias for backward compatibility */
    @GetMapping("/stats")
    @Operation(summary = "Get stats (legacy alias)")
    public Map<String, Object> getStats() {
        DashboardStatsDto stats = dashboardService.getStats();
        return Map.of(
                "totalStudents",   stats.getTotalStudents(),
                "totalAttendance", stats.getTotalAttendanceRecords()
        );
    }

    @GetMapping("/users")
    @Operation(summary = "List all users")
    public List<UserResponse> getAllUsers() {
        return authService.getAllUsers();
    }

    @PatchMapping("/users/{id}/toggle")
    @Operation(summary = "Enable or disable a user account")
    public ResponseEntity<Map<String, String>> toggleUser(@PathVariable Long id) {
        authService.toggleUserEnabled(id);
        return ResponseEntity.ok(Map.of("message", "User status updated"));
    }
}
