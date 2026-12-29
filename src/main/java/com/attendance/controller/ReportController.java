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

    @GetMapping("/export")
    public void export(@RequestParam(required=false) LocalDate date,
                       @RequestParam(required=false) AttendanceStatus status,
                       jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=attendance.csv");
        reports.export(date,status,response.getWriter());
    }

    @GetMapping("/trends")
    public java.util.List<Trend> trends() { return reports.trends(); }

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
