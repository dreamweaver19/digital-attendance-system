package com.attendance.model;

/**
 * User roles in the system.
 * ADMIN   — full system access (manage users, courses, departments)
 * FACULTY — manage classes, mark and edit attendance
 * STUDENT — view own attendance records
 */
public enum Role {
    ADMIN,
    FACULTY,
    STUDENT
}
