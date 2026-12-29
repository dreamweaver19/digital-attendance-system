package com.attendance.dto;

import com.attendance.model.AttendanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

public record BulkRequest(@NotNull Long courseId, @NotNull @PastOrPresent LocalDate date,
                          @Min(1) @Max(24) int period,
                          @NotEmpty @Size(max=500) List<@NotNull @Valid Mark> marks) {
    public record Mark(@NotNull Long studentId, @NotNull AttendanceStatus status) {}
}
