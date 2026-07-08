package com.attendance.service;

import com.attendance.dto.DashboardStatsDto;
import com.attendance.model.AttendanceStatus;
import com.attendance.repository.AttendanceRepository;
import com.attendance.repository.CourseRepository;
import com.attendance.repository.StudentRepository;
import com.attendance.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class DashboardService {

    private final StudentRepository studentRepository;
    private final AttendanceRepository attendanceRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    public DashboardService(StudentRepository studentRepository,
                            AttendanceRepository attendanceRepository,
                            CourseRepository courseRepository,
                            UserRepository userRepository) {
        this.studentRepository = studentRepository;
        this.attendanceRepository = attendanceRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStatsDto getStats() {
        LocalDate today = LocalDate.now();

        long totalStudents = studentRepository.count();
        long totalCourses  = courseRepository.count();
        long totalRecords  = attendanceRepository.count();
        long presentToday  = attendanceRepository.countByDateAndStatus(today, AttendanceStatus.PRESENT);
        long absentToday   = attendanceRepository.countByDateAndStatus(today, AttendanceStatus.ABSENT);
        long lateToday     = attendanceRepository.countByDateAndStatus(today, AttendanceStatus.LATE);
        long totalPresent  = attendanceRepository.countByStatus(AttendanceStatus.PRESENT);
        long totalAbsent   = attendanceRepository.countByStatus(AttendanceStatus.ABSENT);
        long totalUsers    = userRepository.count();

        double overallRate = totalRecords > 0
                ? Math.round(((double) totalPresent / totalRecords) * 10000.0) / 100.0 : 0.0;

        long lowAttendance = studentRepository.findAll().stream()
                .filter(s -> {
                    long total   = attendanceRepository.countByStudentId(s.getId());
                    long present = attendanceRepository.countByStudentIdAndStatus(s.getId(), AttendanceStatus.PRESENT);
                    return total > 0 && ((double) present / total) < 0.75;
                }).count();

        DashboardStatsDto dto = new DashboardStatsDto();
        dto.setTotalStudents(totalStudents);
        dto.setTotalCourses(totalCourses);
        dto.setTotalAttendanceRecords(totalRecords);
        dto.setPresentToday(presentToday);
        dto.setAbsentToday(absentToday);
        dto.setLateToday(lateToday);
        dto.setTotalPresent(totalPresent);
        dto.setTotalAbsent(totalAbsent);
        dto.setOverallAttendanceRate(overallRate);
        dto.setLowAttendanceStudents(lowAttendance);
        dto.setTotalUsers(totalUsers);
        return dto;
    }
}
