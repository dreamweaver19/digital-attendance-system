package com.attendance.service;

import com.attendance.dto.CourseRequest;
import com.attendance.dto.CourseResponse;
import com.attendance.exception.BadRequestException;
import com.attendance.repository.AttendanceRepository;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Course;
import com.attendance.repository.CourseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class CourseService {

    private static final Logger log = LoggerFactory.getLogger(CourseService.class);

    private final CourseRepository courseRepository;

    private final AttendanceRepository attendance;

    private final CourseAccess access;

    public CourseService(AttendanceRepository attendance, CourseRepository courseRepository, CourseAccess access) {
        this.access = access;
        this.attendance = attendance;
        this.courseRepository = courseRepository;
    }

    @Transactional
    public CourseResponse createCourse(CourseRequest request) {
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (courseRepository.existsByCode(code)) {
            throw new BadRequestException("A course with this code already exists: " + code);
        }
        Course course = new Course();
        course.setName(request.getName().trim());
        course.setCode(code);
        course.setDescription(request.getDescription());
        course.setDepartment(request.getDepartment());
        course.setCredits(request.getCredits());
        course.setActive(request.isActive());
        Course saved = courseRepository.save(course);
        log.info("Created course: {} ({})", saved.getName(), saved.getCode());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> getAllCourses() {
        var visible = access.admin() ? courseRepository.findAll()
                : courseRepository.findAllById(access.visibleCourseIds());
        return visible.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> getActiveCourses() {
        return getAllCourses().stream().filter(CourseResponse::isActive).toList();
    }

    @Transactional(readOnly = true)
    public CourseResponse getCourse(Long id) {
        access.check(id);
        return courseRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Course not found with id: " + id));
    }

    @Transactional
    public CourseResponse updateCourse(Long id, CourseRequest request) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Course not found with id: " + id));
        String newCode = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (!course.getCode().equals(newCode) && courseRepository.existsByCode(newCode)) {
            throw new BadRequestException("A course with this code already exists: " + newCode);
        }
        course.setName(request.getName().trim());
        course.setCode(newCode);
        course.setDescription(request.getDescription());
        course.setDepartment(request.getDepartment());
        course.setCredits(request.getCredits());
        course.setActive(request.isActive());
        Course saved = courseRepository.save(course);
        log.info("Updated course: {} (id={})", saved.getName(), id);
        return toResponse(saved);
    }

    @Transactional
    public void deleteCourse(Long id) {
        if (!courseRepository.existsById(id)) {
            throw new NotFoundException("Course not found with id: " + id);
        }
        if (attendance.existsByCourseId(id)) {
            throw new BadRequestException("Cannot delete a course with attendance history");
        }
        courseRepository.deleteById(id);
        log.info("Deleted course id={}", id);
    }

    public CourseResponse toResponse(Course c) {
        CourseResponse r = new CourseResponse();
        r.setId(c.getId());
        r.setName(c.getName());
        r.setCode(c.getCode());
        r.setDescription(c.getDescription());
        r.setDepartment(c.getDepartment());
        r.setCredits(c.getCredits());
        r.setActive(c.isActive());
        r.setCreatedAt(c.getCreatedAt());
        return r;
    }

    @Transactional(readOnly = true)
    public ReportService.Window<CourseResponse> browse(String q, int page, int size) {
        ReportService.validate(page, size);
        boolean restricted = !access.admin();
        var ids = restricted ? access.visibleCourseIds() : List.of(0L);
        if (ids.isEmpty()) return new ReportService.Window<>(List.of(), page, size, 0);
        var result = courseRepository.browse(q.trim(), restricted, ids, org.springframework.data.domain.PageRequest.of(page, size));
        return new ReportService.Window<>(result.stream().map(this::toResponse).toList(), page, size, result.getTotalElements());
    }
}
