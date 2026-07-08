-- =========================================================
-- AttendIQ — Development Seed Data  (H2 compatible)
-- Runs AFTER Hibernate creates the schema via ddl-auto
-- =========================================================

-- Admin user: admin@attendiq.com / password123
-- Faculty:    faculty@attendiq.com / password123
-- BCrypt(10) hash of "password123"
INSERT INTO users (name, email, password, role, enabled, created_at, updated_at)
VALUES ('Admin User', 'admin@attendiq.com', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'ADMIN', true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (name, email, password, role, enabled, created_at, updated_at)
VALUES ('Dr. Priya Shah', 'faculty@attendiq.com', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', 'FACULTY', true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Courses
INSERT INTO courses (name, code, description, department, credits, active, created_at, updated_at)
VALUES ('Data Structures & Algorithms', 'CS201', 'Core data structures and algorithm design', 'Computer Science', 4, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO courses (name, code, description, department, credits, active, created_at, updated_at)
VALUES ('Database Systems', 'CS301', 'Relational databases, SQL, normalization', 'Computer Science', 3, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO courses (name, code, description, department, credits, active, created_at, updated_at)
VALUES ('Operating Systems', 'CS302', 'Process management, memory, file systems', 'Computer Science', 4, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO courses (name, code, description, department, credits, active, created_at, updated_at)
VALUES ('Computer Networks', 'CS401', 'TCP/IP, protocols, network architecture', 'Computer Science', 3, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO courses (name, code, description, department, credits, active, created_at, updated_at)
VALUES ('Machine Learning', 'CS501', 'Supervised and unsupervised learning', 'Computer Science', 4, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Students
INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Aisha Khan', 'aisha.khan@college.edu', 'CS2021001', 'Computer Science', '5', 'A', '+911234567890', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Rohan Verma', 'rohan.verma@college.edu', 'CS2021002', 'Computer Science', '5', 'A', '+911234567891', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Meera Joshi', 'meera.joshi@college.edu', 'CS2021003', 'Computer Science', '5', 'A', '+911234567892', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Arjun Nair', 'arjun.nair@college.edu', 'CS2021004', 'Computer Science', '5', 'B', '+911234567893', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Priya Patel', 'priya.patel@college.edu', 'CS2021005', 'Computer Science', '5', 'B', '+911234567894', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Ankit Sharma', 'ankit.sharma@college.edu', 'CS2021006', 'Computer Science', '5', 'A', '+911234567895', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Divya Reddy', 'divya.reddy@college.edu', 'CS2021007', 'Computer Science', '5', 'A', '+911234567896', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Suresh Kumar', 'suresh.kumar@college.edu', 'CS2021008', 'Computer Science', '5', 'B', '+911234567897', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Neha Gupta', 'neha.gupta@college.edu', 'CS2021009', 'Computer Science', '5', 'A', '+911234567898', CURRENT_TIMESTAMP);

INSERT INTO students (name, email, roll_number, department, semester, section, phone, created_at)
VALUES ('Vikram Singh', 'vikram.singh@college.edu', 'CS2021010', 'Computer Science', '5', 'B', '+911234567899', CURRENT_TIMESTAMP);

-- Attendance records — today (CURRENT_DATE)
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (1, 1, CURRENT_DATE, 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (2, 1, CURRENT_DATE, 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (3, 1, CURRENT_DATE, 'ABSENT',  'Sick leave', CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (4, 1, CURRENT_DATE, 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (5, 1, CURRENT_DATE, 'LATE',    'Traffic', CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (1, 2, CURRENT_DATE, 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (2, 2, CURRENT_DATE, 'ABSENT',  NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (3, 2, CURRENT_DATE, 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (6, 2, CURRENT_DATE, 'PRESENT', NULL, CURRENT_TIMESTAMP);

-- Attendance records — yesterday
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (1, 1, DATEADD('DAY', -1, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (2, 1, DATEADD('DAY', -1, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (3, 1, DATEADD('DAY', -1, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (4, 1, DATEADD('DAY', -1, CURRENT_DATE), 'ABSENT',  NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (5, 1, DATEADD('DAY', -1, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (6, 2, DATEADD('DAY', -1, CURRENT_DATE), 'LATE',    NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (7, 2, DATEADD('DAY', -1, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (8, 2, DATEADD('DAY', -1, CURRENT_DATE), 'EXCUSED', 'Medical', CURRENT_TIMESTAMP);

-- Attendance records — 2 days ago
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (1, 3, DATEADD('DAY', -2, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (2, 3, DATEADD('DAY', -2, CURRENT_DATE), 'ABSENT',  NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (3, 3, DATEADD('DAY', -2, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (9, 3, DATEADD('DAY', -2, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (10,3, DATEADD('DAY', -2, CURRENT_DATE), 'LATE',    NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (4, 4, DATEADD('DAY', -2, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (5, 4, DATEADD('DAY', -2, CURRENT_DATE), 'PRESENT', NULL, CURRENT_TIMESTAMP);
INSERT INTO attendance (student_id, course_id, date, status, remarks, created_at) VALUES (7, 4, DATEADD('DAY', -2, CURRENT_DATE), 'ABSENT',  NULL, CURRENT_TIMESTAMP);
