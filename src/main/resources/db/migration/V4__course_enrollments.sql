CREATE TABLE course_enrollments (
    course_id bigint not null references courses(id) on delete cascade,
    student_id bigint not null references students(id) on delete cascade,
    primary key (course_id, student_id)
);
CREATE INDEX idx_enrollment_student ON course_enrollments(student_id, course_id);
