package com.attendance.dto;

public class DashboardStatsDto {

    private long totalStudents;
    private long totalCourses;
    private long totalAttendanceRecords;
    private long presentToday;
    private long absentToday;
    private long lateToday;
    private long totalPresent;
    private long totalAbsent;
    private double overallAttendanceRate;
    private long lowAttendanceStudents;
    private long totalUsers;

    public DashboardStatsDto() {}

    public long getTotalStudents() { return totalStudents; }
    public void setTotalStudents(long totalStudents) { this.totalStudents = totalStudents; }

    public long getTotalCourses() { return totalCourses; }
    public void setTotalCourses(long totalCourses) { this.totalCourses = totalCourses; }

    public long getTotalAttendanceRecords() { return totalAttendanceRecords; }
    public void setTotalAttendanceRecords(long totalAttendanceRecords) { this.totalAttendanceRecords = totalAttendanceRecords; }

    public long getPresentToday() { return presentToday; }
    public void setPresentToday(long presentToday) { this.presentToday = presentToday; }

    public long getAbsentToday() { return absentToday; }
    public void setAbsentToday(long absentToday) { this.absentToday = absentToday; }

    public long getLateToday() { return lateToday; }
    public void setLateToday(long lateToday) { this.lateToday = lateToday; }

    public long getTotalPresent() { return totalPresent; }
    public void setTotalPresent(long totalPresent) { this.totalPresent = totalPresent; }

    public long getTotalAbsent() { return totalAbsent; }
    public void setTotalAbsent(long totalAbsent) { this.totalAbsent = totalAbsent; }

    public double getOverallAttendanceRate() { return overallAttendanceRate; }
    public void setOverallAttendanceRate(double overallAttendanceRate) { this.overallAttendanceRate = overallAttendanceRate; }

    public long getLowAttendanceStudents() { return lowAttendanceStudents; }
    public void setLowAttendanceStudents(long lowAttendanceStudents) { this.lowAttendanceStudents = lowAttendanceStudents; }

    public long getTotalUsers() { return totalUsers; }
    public void setTotalUsers(long totalUsers) { this.totalUsers = totalUsers; }
}
