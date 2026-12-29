'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { sampleData, attendanceCsv } = require('../attendance-ui/reports.js');
const request = sampleData('2026-01-03');
const rows = request('GET', '/api/attendance/all');

test('demo has 120 unique sessions over a calendar boundary', () => {
  assert.equal(rows.length, 120);
  assert.equal(new Set(rows.map(r => [r.studentId, r.courseId, r.date].join(':'))).size, 120);
  assert.equal(rows.at(-1).date, '2025-12-25');
});

test('demo routes deny changes and unrelated requests', () => {
  assert.throws(() => request('POST', '/api/students'));
  assert.throws(() => request('GET', '/api/admin/users'));
});

test('report totals reconcile with the attendance log', () => {
  const summary = request('GET', '/api/attendance/summary');
  assert.equal(summary.length, 12);
  for (const s of summary) {
    const myRows = rows.filter(r => r.studentName === s.studentName);
    assert.equal(myRows.length, s.totalClasses);
    assert.equal(s.presentCount + s.absentCount + s.lateCount + s.excusedCount, s.totalClasses);
    assert.equal(s.lowAttendance, s.presentCount / myRows.length < 0.75);
  }
});

test('CSV preserves commas, double quotes and line breaks and quotes formula-like text', () => {
  const csv = attendanceCsv([{ studentName: 'A, "B"', date: '2026-01-03', courseId: 7,
    status: 'LATE', remarks: ' =example\nsecond line' }]);
  assert.equal(csv.split('\r\n')[1], '"A, ""B""","2026-01-03","Course #7","LATE","\' =example\nsecond line","1"');
});

test('CSV exports exactly the supplied subset', () => {
  const absent = rows.filter(r => r.status === 'ABSENT');
  const csv = attendanceCsv(absent);
  assert.ok(absent.length > 0);
  assert.equal(csv.trim().split('\r\n').length, absent.length + 1);
  assert.ok(!csv.includes('"PRESENT"'));
});

const { demoPage, livePageUrl, allPages } = require('../attendance-ui/pages.js');

test('attendance filters apply before paging, including the partial last page', () => {
  const absent = rows.filter(r => r.status === 'ABSENT');
  const page = demoPage('attendance', rows, 1, 10, { status: 'ABSENT' });
  assert.equal(page.total, 15);
  assert.deepEqual(page.items, absent.slice(10));
  const date = absent[0].date;
  assert.deepEqual(demoPage('attendance', rows, 0, 25, {date, status:'ABSENT'}).items,
    absent.filter(r => r.date === date));
});

test('live page URLs encode directory searches and omit unset filters', () => {
  assert.equal(livePageUrl('students', 1, 25, {q:'A & B', date:''}),
    '/api/students/page?page=1&size=25&q=A+%26+B');
});

test('export collects every page and handles empty searches', async () => {
  assert.deepEqual(await allPages(i => demoPage('attendance', rows, i, 100, {})), rows);
  assert.deepEqual(await allPages(i => demoPage('students', [], i, 10, {})), []);
});

test('roster queries keep the course filter across search pages', () => {
  assert.equal(livePageUrl('students', 2, 6, { q: 'Lee', courseId: 42 }),
    '/api/students/page?page=2&size=6&q=Lee&courseId=42');
  assert.equal(livePageUrl('students', 0, 6, { q: '', courseId: null }),
    '/api/students/page?page=0&size=6');
});

test('a new account starts with no filters, searches or previous page state', () => {
  const { resetViewFilters } = require('../attendance-ui/pages.js');
  const fields = Object.fromEntries(['attendanceDateFilter', 'attendanceStatusFilter', 'studentSearch',
    'courseSearch', 'searchInput', 'cmdInput', 'rosterSearch'].map(id => [id, {value: 'old'}]));
  const select = {selectedIndex: 3}, output = {textContent: '11-20 of 30'}, next = {disabled: false};
  const bar = {dataset: {page: '1'}, querySelector: key => ({select, output})[key], querySelectorAll: () => [next]};
  resetViewFilters({getElementById: id => fields[id], querySelectorAll: () => [bar]});
  for (const field of Object.values(fields)) assert.equal(field.value, '');
  assert.equal(select.selectedIndex, 0);
  assert.equal(bar.dataset.page, '0');
  assert.equal(output.textContent, '');
  assert.equal(next.disabled, true);
});
