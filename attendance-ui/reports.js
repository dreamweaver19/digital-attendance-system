'use strict';

// Pure reporting functions shared by the static dashboard and the Node tests.
function attendanceCsv(rows, includeHeader = true) {
  function cell(value) {
    let text = String(value ?? '');
    if (/^\s*[=+@-]|^[\t\r\n]/.test(text)) text = "'" + text;
    return '"' + text.replaceAll('"', '""') + '"';
  }
  const data = rows.map(r => [r.studentName, r.date, r.courseName || 'Course #' + r.courseId, r.status, r.remarks, r.period || 1]);
  if (includeHeader) data.unshift(['Student', 'Date', 'Course', 'Status', 'Remarks', 'Period']);
  return data.map(row => row.map(cell).join(',')).join('\r\n') + '\r\n';
}

function sampleData(today, large = false) {
  const students = ['Aarav Sen', 'Maya Kapoor', 'Noor Khan', 'Rohan Patel', 'Isha Mehta', 'Dev Rao',
    'Leela Shah', 'Aditi Singh', 'Zoya Das', 'Neil Kumar', 'Anya Jain', 'Kabir Bose'].map((name, i) => ({
    id: i + 1, name, rollNumber: 'CS-' + (101 + i), email: 'sample' + (i + 1) + '@example.com',
    department: 'Computer Science', semester: '4', section: 'A'
  }));
  const courses = ['Data Structures', 'Database Systems', 'Computer Networks'].map((name, i) => ({
    id: i + 1, name, code: 'CS' + (201 + i), department: 'Computer Science', credits: 4, active: true
  }));
  const records = [];
  for (let day = 0; day < (large ? 100 : 10); day++) {
    const date = new Date(today + 'T00:00:00Z');
    date.setUTCDate(date.getUTCDate() - day);
    const course = courses[day % courses.length];
    students.forEach((s, i) => {
      const score = (i * 7 + day * 3) % 17;
      const status = score === 0 ? 'EXCUSED' : score === 1 ? 'LATE'
        : score === 2 || (i % 5 === 2 && day % 3 === 0) ? 'ABSENT' : 'PRESENT';
      records.push({ id: records.length + 1, studentId: s.id, studentName: s.name,
        courseId: course.id, courseName: course.name, date: date.toISOString().slice(0, 10), status });
    });
  }
  const summary = students.map(s => {
    const rows = records.filter(r => r.studentId === s.id);
    const count = status => rows.filter(r => r.status === status).length;
    const attendancePercentage = 100 * count('PRESENT') / rows.length;
    return { studentName: s.name, totalClasses: rows.length, presentCount: count('PRESENT'),
      absentCount: count('ABSENT'), lateCount: count('LATE'), excusedCount: count('EXCUSED'),
      attendancePercentage, lowAttendance: attendancePercentage < 75 };
  });
  const routes = { '/api/students': students, '/api/courses': courses,
    '/api/attendance/all': records, '/api/attendance/summary': summary };
  return (method, path) => {
    if (method !== 'GET' || !Object.hasOwn(routes, path)) throw new Error('This demo is read-only.');
    return routes[path];
  };
}

if (typeof module !== 'undefined') module.exports = { attendanceCsv, sampleData };
