CREATE INDEX idx_history_date ON attendance(date desc, id desc);
CREATE INDEX idx_history_student ON attendance(student_id, date desc, id desc);
CREATE INDEX idx_history_course ON attendance(course_id, date desc, id desc);
