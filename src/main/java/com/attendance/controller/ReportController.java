package com.attendance.controller;

import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.model.AttendanceStatus;
import com.attendance.service.ReportService;
import com.attendance.service.ReportService.*;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;
    public ReportController(ReportService reports) { this.reports = reports; }

    @GetMapping("/attendance")
    public Window<Mark> history(@RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(required=false) LocalDate date, @RequestParam(required=false) AttendanceStatus status,
            @RequestParam(required=false) Long courseId) {
        return reports.history(page, size, date, status, courseId);
    }

    @GetMapping("/summary")
    public Window<AttendanceSummaryDto> summary(@RequestParam(defaultValue="0") int page,
                                               @RequestParam(defaultValue="20") int size) {
        return reports.summary(page, size);
    }

    @GetMapping("/overview")
    public Overview overview(@RequestParam(required=false) LocalDate today) {
        return reports.overview(today == null ? LocalDate.now() : today);
    }
}
