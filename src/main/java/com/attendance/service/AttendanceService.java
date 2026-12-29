package com.attendance.service;

import com.attendance.dto.AttendanceRequest;
import com.attendance.dto.AttendanceResponse;
import com.attendance.dto.AttendanceSummaryDto;
import com.attendance.exception.BadRequestException;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Attendance;
import com.attendance.repository.CourseRepository;
import com.attendance.repository.UserRepository;
import com.attendance.model.Student;
import com.attendance.repository.AttendanceRepository;
import com.attendance.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

@Service
public class AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceService.class);

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;

    private final UserRepository accounts;
    private final CourseRepository courses;
    private final CourseAccess access;
    private final org.springframework.jdbc.core.JdbcTemplate db;

    public AttendanceService(AttendanceRepository attendanceRepository, StudentRepository studentRepository,
                             UserRepository accounts, CourseRepository courses, CourseAccess access,
                             org.springframework.jdbc.core.JdbcTemplate db) {
        this.db = db;
        this.access = access;
        this.courses = courses;
        this.accounts = accounts;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
    }

    private Optional<Student> linkedStudent(String email) {
        return accounts.findByEmail(email).flatMap(user -> studentRepository.findByLinkedUserId(user.getId()));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> myAttendance(String email) {
        return linkedStudent(email).map(student -> getAttendanceByStudent(student.getId())).orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryDto> mySummary(String email) {
        return linkedStudent(email).map(student -> summary(student.getId(), Pageable.unpaged()))
                .orElseGet(List::of);
    }

    @Transactional
    public AttendanceResponse markAttendance(AttendanceRequest request) {
        access.checkEnrollment(request.getCourseId(), request.getStudentId());
        Student student = studentRepository.findById(request.getStudentId())
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + request.getStudentId()));

        var course = courses.findById(request.getCourseId())
                .orElseThrow(() -> new NotFoundException("Course not found"));
        if (!course.isActive()) throw new BadRequestException("This course is inactive");

        if (attendanceRepository.existsByStudentIdAndCourseIdAndDateAndPeriod(
                request.getStudentId(), request.getCourseId(), request.getDate(), request.getPeriod())) {
            throw new BadRequestException(
                    "Attendance already marked for this student, course, and date. Use edit to update.");
        }

        String markedBy = SecurityContextHolder.getContext().getAuthentication().getName();

        session(request.getCourseId(), request.getDate(), request.getPeriod());
        Attendance attendance = new Attendance();
        attendance.setPeriod(request.getPeriod());
        attendance.setStudent(student);
        accounts.findByEmail(markedBy).ifPresent(user -> attendance.setMarkedByUserId(user.getId()));
        attendance.setCourseId(request.getCourseId());
        attendance.setDate(request.getDate());
        attendance.setStatus(request.getStatus());
        attendance.setRemarks(request.getRemarks());

        Attendance saved = attendanceRepository.save(attendance);
        audit(saved, null, null, null, null, null, saved.getMarkedByUserId());
        log.info("Attendance recorded id={}", saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public AttendanceResponse editAttendance(Long id, AttendanceRequest request) {
        Attendance attendance = attendanceRepository.lockMark(id)
                .orElseThrow(() -> new NotFoundException("Attendance record not found with id: " + id));
        access.checkEnrollment(attendance.getCourseId(), attendance.getStudent().getId());
        if (!attendance.getStudent().getId().equals(request.getStudentId())
                || !attendance.getCourseId().equals(request.getCourseId())) {
            throw new BadRequestException("An existing mark cannot be reassigned to another student or course");
        }
        if ((!attendance.getDate().equals(request.getDate()) || attendance.getPeriod() != request.getPeriod())
                && attendanceRepository.existsByStudentIdAndCourseIdAndDateAndPeriod(
                        request.getStudentId(), request.getCourseId(), request.getDate(), request.getPeriod())) {
            throw new BadRequestException("Attendance already exists for this date");
        }
        session(request.getCourseId(), request.getDate(), request.getPeriod());
        var oldStatus = attendance.getStatus().name();
        var oldDate = attendance.getDate();
        var oldPeriod = attendance.getPeriod();
        var oldNotes = attendance.getRemarks();
        attendance.setStatus(request.getStatus());
        attendance.setRemarks(request.getRemarks());
        attendance.setDate(request.getDate());
        attendance.setPeriod(request.getPeriod());
        Attendance saved = attendanceRepository.save(attendance);
        audit(saved, oldStatus, oldDate, oldPeriod, oldNotes, request.getReason(), actor());
        log.info("Attendance edited id={}", id);
        return toResponse(saved);
    }

    private long actor() {
        return accounts.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName())
                .orElseThrow().getId();
    }

    private void session(long course, LocalDate date, int period) {
        // Serialize session creation for one course, including concurrent first marks.
        db.queryForObject("select id from courses where id=? for update", Long.class, course);
        db.update("""
            insert into class_sessions(course_id,class_date,period_no)
            select ?,?,? where not exists (
              select 1 from class_sessions where course_id=? and class_date=? and period_no=?)
            """, course, date, period, course, date, period);
    }

    private static final String AUDIT = """
        insert into attendance_audit(mark_id,actor_id,old_status,new_status,old_date,new_date,
            old_period,new_period,old_remarks,new_remarks,reason) values(?,?,?,?,?,?,?,?,?,?,?)
        """;

    private void audit(Attendance a, String status, LocalDate date, Integer period, String notes,
                       String reason, Long actor) {
        db.update(AUDIT, a.getId(), actor, status, a.getStatus().name(), date, a.getDate(),
                period, a.getPeriod(), notes, a.getRemarks(), reason);
    }

    @Transactional(readOnly = true)
    public List<java.util.Map<String,Object>> auditTrail(Long id) {
        var mark = attendanceRepository.findById(id).orElseThrow(() -> new NotFoundException("Mark not found"));
        access.checkEnrollment(mark.getCourseId(), mark.getStudent().getId());
        return db.queryForList("""
            select u.name as "actor", h.changed_at as "changedAt", h.old_status as "beforeStatus",
                   h.new_status as "afterStatus", h.old_date as "beforeDate", h.new_date as "afterDate",
                   h.old_period as "beforePeriod", h.new_period as "afterPeriod",
                   h.old_remarks as "beforeNotes", h.new_remarks as "afterNotes", h.reason as "reason"
            from attendance_audit h join users u on u.id=h.actor_id where h.mark_id=? order by h.id desc
            """,id);
    }

    @Transactional
    public int bulk(com.attendance.dto.BulkRequest request) {
        long course = request.courseId();
        access.check(course);
        var entity = courses.findById(course).orElseThrow(() -> new NotFoundException("Course not found"));
        if (!entity.isActive()) throw new BadRequestException("This course is inactive");
        session(course, request.date(), request.period());
        var enrolled = new java.util.HashSet<>(db.queryForList(
                "select student_id from course_enrollments where course_id=? for update", Long.class, course));
        var existing = new java.util.HashSet<>(db.queryForList(
                "select student_id from attendance where course_id=? and date=? and period_no=?",
                Long.class, course, request.date(), request.period()));
        var ids = new java.util.HashSet<Long>();
        for (var row : request.marks()) {
            if (!enrolled.contains(row.studentId()))
                throw new org.springframework.security.access.AccessDeniedException("Student outside course roster");
            if (!ids.add(row.studentId()) || existing.contains(row.studentId()))
                throw new BadRequestException("Duplicate mark in this period. Edit existing marks individually.");
        }
        long actor = actor();
        db.batchUpdate("""
            insert into attendance(student_id,course_id,date,period_no,status,marked_by_user_id,created_at)
            values(?,?,?,?,?,?,CURRENT_TIMESTAMP)
            """, request.marks().stream().map(row -> new Object[]{row.studentId(),course,request.date(),
                request.period(),row.status().name(),actor}).toList());
        db.batchUpdate("""
            insert into attendance_audit(mark_id,actor_id,new_status,new_date,new_period)
            select id,marked_by_user_id,status,date,period_no from attendance
            where student_id=? and course_id=? and date=? and period_no=?
            """, request.marks().stream().map(row -> new Object[]{row.studentId(),course,request.date(),
                request.period()}).toList());
        return ids.size();
    }

    private List<AttendanceResponse> history(Specification<Attendance> filter) {
        if (access.faculty()) {
            var ids = access.assignedIds();
            if (ids.isEmpty()) return List.of();
            filter = filter.and((a, q, cb) -> cb.and(a.get("courseId").in(ids),
                    cb.equal(a.join("student").join("enrollments").get("id"), a.get("courseId"))));
        }
        return attendanceRepository.findAll(filter, Sort.by("date", "id").descending())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAllAttendance() {
        return history((a, q, cb) -> cb.conjunction());
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByStudent(Long studentId) {
        access.checkStudent(studentId);
        if (!studentRepository.existsById(studentId)) throw new NotFoundException("Student not found");
        return history((a, q, cb) -> cb.equal(a.get("student").get("id"), studentId));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByDate(LocalDate date) {
        return history((a, q, cb) -> cb.equal(a.get("date"), date));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByCourse(Long courseId) {
        access.check(courseId);
        return history((a, q, cb) -> cb.equal(a.get("courseId"), courseId));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByStudentAndDateRange(Long studentId, LocalDate from, LocalDate to) {
        return history((a, q, cb) -> cb.and(cb.equal(a.get("student").get("id"), studentId),
                cb.between(a.get("date"), from, to)));
    }

    public List<AttendanceSummaryDto> summary(Long studentId, Pageable page) {
        boolean restricted = access.faculty();
        var ids = restricted ? access.assignedIds() : List.of(0L);
        if (ids.isEmpty()) return List.of();
        return attendanceRepository.summarize(studentId, restricted, ids, page);
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryDto> getAttendanceSummary() {
        return summary(null, Pageable.unpaged());
    }

    @Transactional(readOnly = true)
    public AttendanceSummaryDto getStudentAttendanceSummary(Long studentId) {
        return summary(studentId, Pageable.unpaged()).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + studentId));
    }

    public AttendanceResponse toResponse(Attendance a) {
        AttendanceResponse r = new AttendanceResponse();
        r.setId(a.getId());
        r.setStudentId(a.getStudent() != null ? a.getStudent().getId() : null);
        r.setStudentName(a.getStudent() != null ? a.getStudent().getName() : "Unknown");
        r.setStudentEmail(a.getStudent() != null ? a.getStudent().getEmail() : null);
        r.setCourseId(a.getCourseId());
        r.setDate(a.getDate());
        r.setPeriod(a.getPeriod());
        r.setStatus(a.getStatus() != null ? a.getStatus().name() : null);
        r.setRemarks(a.getRemarks());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}
