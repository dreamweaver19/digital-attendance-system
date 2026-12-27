package com.attendance.service;

import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.exception.BadRequestException;
import com.attendance.model.AttendanceStatus;
import com.attendance.model.Role;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ReportService {
    private final NamedParameterJdbcTemplate db;

    public ReportService(NamedParameterJdbcTemplate db) { this.db = db; }

    public record Window<T>(List<T> items, int page, int size, long total) {}
    public record Mark(long id, long studentId, String studentName, long courseId,
                       String courseName, LocalDate date, String status, String remarks) {}
    public record Overview(long totalStudents, long lowAttendanceStudents, long totalAttendanceRecords,
                           long totalPresent, long totalAbsent, long totalLate, long totalExcused,
                           long presentToday, long absentToday, long lateToday, long excusedToday,
                           double overallAttendanceRate) {}

    // Scope is derived from the authenticated account, never a query parameter.
    private static final String FACULTY_ROSTER = """
            select e.student_id, e.course_id from course_enrollments e
            join faculty_courses fc on fc.course_id=e.course_id
            join users u on u.id=fc.user_id where u.email=:email
            """;

    private Role role(MapSqlParameterSource params) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        var role = Role.valueOf(auth.getAuthorities().iterator().next().getAuthority().substring(5));
        params.addValue("email", auth.getName());
        return role;
    }

    private String scope(MapSqlParameterSource params) {
        return switch (role(params)) {
            case ADMIN -> "1=1";
            case FACULTY -> "(a.student_id, a.course_id) in (" + FACULTY_ROSTER + ")";
            case STUDENT -> "s.linked_user_id=(select u.id from users u where u.email=:email)";
        };
    }

    public static void validate(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE)
            throw new BadRequestException("Use a zero-based page and a size between 1 and 100");
    }

    private MapSqlParameterSource paging(int page, int size) {
        validate(page, size);
        return new MapSqlParameterSource("limit", size).addValue("offset", page * size);
    }

    public Window<Mark> history(int page, int size, LocalDate date, AttendanceStatus status, Long courseId) {
        var p = paging(page, size);
        String from = " from attendance a join students s on s.id=a.student_id join courses c on c.id=a.course_id where " + scope(p);
        if (date != null) { from += " and a.date=:date"; p.addValue("date", date); }
        if (status != null) { from += " and a.status=:status"; p.addValue("status", status.name()); }
        if (courseId != null) { from += " and a.course_id=:course"; p.addValue("course", courseId); }
        long count = db.queryForObject("select count(*)" + from, p, Long.class);
        var rows = db.query("select a.id,s.id,s.name,c.id,c.name,a.date,a.status,a.remarks" + from
                + " order by a.date desc,a.id desc limit :limit offset :offset", p,
                (r, n) -> new Mark(r.getLong(1), r.getLong(2), r.getString(3), r.getLong(4),
                        r.getString(5), r.getObject(6, LocalDate.class), r.getString(7), r.getString(8)));
        return new Window<>(rows, page, size, count);
    }

    private String grouped(MapSqlParameterSource params) {
        // Anchor faculty totals to enrollments so students with no marks remain visible.
        String roster = role(params) == Role.FACULTY
                ? " join (" + FACULTY_ROSTER + ") r on r.student_id=s.id "
                    + "left join attendance a on a.student_id=s.id and a.course_id=r.course_id"
                : " left join attendance a on a.student_id=s.id where " + scope(params);
        return """
            select s.id,s.name,s.email,count(a.id) as marks,
                sum(case when a.status='PRESENT' then 1 else 0 end) as present_count,
                sum(case when a.status='ABSENT' then 1 else 0 end) as absent_count,
                sum(case when a.status='LATE' then 1 else 0 end) as late_count,
                sum(case when a.status='EXCUSED' then 1 else 0 end) as excused_count
            from students s
            """ + roster + " group by s.id,s.name,s.email";
    }

    public Window<AttendanceSummaryDto> summary(int page, int size) {
        var p = paging(page, size);
        String sql = grouped(p);
        long total = db.queryForObject("select count(*) from (" + sql + ") counts", p, Long.class);
        var rows = db.query(sql + " order by s.name,s.id limit :limit offset :offset", p,
                (r, n) -> new AttendanceSummaryDto(r.getLong(1),r.getString(2),r.getString(3),r.getLong(4),
                        r.getLong(5),r.getLong(6),r.getLong(7),r.getLong(8)));
        return new Window<>(rows, page, size, total);
    }

    public Overview overview(LocalDate today) {
        var p = new MapSqlParameterSource("today", today);
        String sql = """
            select count(*), sum(case when present_count*4 < marks*3 then 1 else 0 end),
                sum(marks),sum(present_count),sum(absent_count),sum(late_count),sum(excused_count)
            from (
            """ + grouped(p) + ") counts";
        var totals = db.queryForObject(sql, p, (r,n) -> new long[]{r.getLong(1),r.getLong(2),r.getLong(3),
                r.getLong(4),r.getLong(5),r.getLong(6),r.getLong(7)});
        var daily = db.queryForObject("""
            select sum(case when a.status='PRESENT' then 1 else 0 end),
                   sum(case when a.status='ABSENT' then 1 else 0 end),
                   sum(case when a.status='LATE' then 1 else 0 end),
                   sum(case when a.status='EXCUSED' then 1 else 0 end)
            from attendance a join students s on s.id=a.student_id where a.date=:today and
            """ + scope(p), p, (r,n) -> new long[]{r.getLong(1),r.getLong(2),r.getLong(3),r.getLong(4)});
        return new Overview(totals[0],totals[1],totals[2],totals[3],totals[4],totals[5],totals[6],
                daily[0],daily[1],daily[2],daily[3],totals[2] == 0 ? 0 : totals[3]*100.0/totals[2]);
    }
}
