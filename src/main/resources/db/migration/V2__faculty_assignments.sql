CREATE TABLE faculty_courses (
    user_id bigint not null references users(id) on delete cascade,
    course_id bigint not null references courses(id) on delete cascade,
    primary key (user_id, course_id)
);
CREATE INDEX idx_faculty_by_course ON faculty_courses(course_id, user_id);
