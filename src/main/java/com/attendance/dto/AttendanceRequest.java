package com.attendance.dto;

import com.attendance.model.AttendanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class AttendanceRequest {

    @NotNull(message = "Student ID is required")
    private Long studentId;

    @NotNull(message = "Course ID is required")
    private Long courseId;

    @NotNull(message = "Date is required")
    @jakarta.validation.constraints.PastOrPresent
    private LocalDate date;

    @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(24)
    private int period = 1;
    public int getPeriod() { return period; }
    public void setPeriod(int period) { this.period = period; }

    @NotNull(message = "Status is required")
    private AttendanceStatus status;

    @Size(max = 255, message = "Remarks must be at most 255 characters")
    private String remarks;

    @Size(max = 255)
    private String reason;
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public AttendanceStatus getStatus() { return status; }
    public void setStatus(AttendanceStatus status) { this.status = status; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
