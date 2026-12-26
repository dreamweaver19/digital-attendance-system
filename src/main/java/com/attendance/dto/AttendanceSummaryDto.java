package com.attendance.dto;

public class AttendanceSummaryDto {

    private Long studentId;
    private String studentName;
    private String studentEmail;
    private long totalClasses;
    private long presentCount;
    private long absentCount;
    private long lateCount;
    private long excusedCount;
    private double attendancePercentage;
    private boolean lowAttendance;

    public AttendanceSummaryDto() {}

    public AttendanceSummaryDto(Long id, String name, String email, long total, long present,
                                long absent, long late, long excused) {
        studentId = id;
        studentName = name;
        studentEmail = email;
        totalClasses = total;
        presentCount = present;
        absentCount = absent;
        lateCount = late;
        excusedCount = excused;
        attendancePercentage = total == 0 ? 0 : Math.round(present * 10000.0 / total) / 100.0;
        lowAttendance = total > 0 && present * 4 < total * 3;
    }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getStudentEmail() { return studentEmail; }
    public void setStudentEmail(String studentEmail) { this.studentEmail = studentEmail; }

    public long getTotalClasses() { return totalClasses; }
    public void setTotalClasses(long totalClasses) { this.totalClasses = totalClasses; }

    public long getPresentCount() { return presentCount; }
    public void setPresentCount(long presentCount) { this.presentCount = presentCount; }

    public long getAbsentCount() { return absentCount; }
    public void setAbsentCount(long absentCount) { this.absentCount = absentCount; }

    public long getLateCount() { return lateCount; }
    public void setLateCount(long lateCount) { this.lateCount = lateCount; }

    public long getExcusedCount() { return excusedCount; }
    public void setExcusedCount(long excusedCount) { this.excusedCount = excusedCount; }

    public double getAttendancePercentage() { return attendancePercentage; }
    public void setAttendancePercentage(double attendancePercentage) { this.attendancePercentage = attendancePercentage; }

    public boolean isLowAttendance() { return lowAttendance; }
    public void setLowAttendance(boolean lowAttendance) { this.lowAttendance = lowAttendance; }
}
