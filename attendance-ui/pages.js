'use strict';

const endpoints = {
  students: '/api/students/page', courses: '/api/courses/page',
  attendance: '/api/reports/attendance', summary: '/api/reports/summary'
};

function livePageUrl(kind, page, size, filters) {
  const params = new URLSearchParams({ page, size });
  for (const [key, value] of Object.entries(filters)) if (value) params.set(key, value);
  return endpoints[kind] + '?' + params;
}

function demoPage(kind, source, page, size, filters) {
  const query = filters.q?.trim().toLowerCase();
  const rows = source.filter(r =>
    (!filters.status || filters.status === r.status) &&
    (!filters.date || filters.date === r.date) &&
    (!query || [r.name, r.email, r.department, r.code, r.rollNumber]
      .some(v => v?.toLowerCase().includes(query))));
  return { page, size, total: rows.length, items: rows.slice(page * size, (page + 1) * size) };
}

function requestPage(kind, page, size, filters = {}) {
  if (!demo) return api('GET', livePageUrl(kind, page, size, filters));
  const sources = { attendance: 'attendance/all', summary: 'attendance/summary', students: 'students', courses: 'courses' };
  return demoPage(kind, demo('GET', '/api/' + sources[kind]), page, size, filters);
}

async function allPages(fetchPage) {
  const rows = [];
  for (let index = 0; ; index++) {
    const result = await fetchPage(index);
    rows.push(...result.items);
    if (rows.length >= result.total || !result.items.length) return rows;
  }
}

const requests = {};
async function loadTable(kind, page, render, filters = {}) {
  const ticket = requests[kind] = Symbol();
  const body = document.getElementById(kind + 'TableBody');
  const toolbar = document.getElementById(kind + 'Pager');
  const size = Number(toolbar.querySelector('select').value);
  const session = State.token;
  toolbar.querySelectorAll('button').forEach(b => b.disabled = true);
  toolbar.querySelector('output').textContent = 'Loading…';
  showLoading(body.id, body.closest('table').querySelectorAll('th').length);
  try {
    const result = await requestPage(kind, page, size, filters);
    if (ticket !== requests[kind] || session !== State.token) return;
    if (page && page * size >= result.total) return loadTable(kind, 0, render, filters);
    if (kind !== 'summary') State[kind] = result.items;
    render(result.items);
    const start = result.total ? page * size + 1 : 0;
    toolbar.querySelector('output').textContent = start + '–' + Math.min((page + 1) * size, result.total) + ' of ' + result.total;
    toolbar.dataset.page = page;
    toolbar.querySelector('.prev').disabled = page === 0;
    toolbar.querySelector('.next').disabled = (page + 1) * size >= result.total;
    if (kind === 'attendance') {
      State.attendanceTotal = result.total;
      const choice = document.getElementById('streamChoice');
      choice.hidden = !!demo || result.total <= 1000 || typeof window.showSaveFilePicker !== 'function';
      if (choice.hidden) document.getElementById('streamCsv').checked = false;
      document.getElementById('exportCsv').disabled = !result.total;
    }
  } catch (e) {
    if (ticket !== requests[kind] || session !== State.token) return;
    body.replaceChildren();
    if (e.status === 403 && kind === 'students' && State.user?.role === 'FACULTY') {
      State.students = [];
      const cell = body.insertRow().insertCell();
      cell.colSpan = 7;
      cell.className = 'table-empty';
      cell.textContent = 'A course assignment is required to view enrolled students. Contact your administrator.';
      toolbar.querySelector('output').textContent = 'No roster access';
      return;
    }
    toolbar.querySelector('output').textContent = 'Unable to load records';
    toast(e.message, 'error');
  }
}

function resetViewFilters(root = document) {
  for (const id of ['attendanceDateFilter', 'attendanceStatusFilter', 'studentSearch',
                    'courseSearch', 'searchInput', 'cmdInput', 'rosterSearch']) {
    root.getElementById(id).value = '';
  }
  for (const bar of root.querySelectorAll('.page-controls')) {
    bar.dataset.page = '0';
    bar.querySelector('select').selectedIndex = 0;
    bar.querySelector('output').textContent = '';
    bar.querySelectorAll('button').forEach(button => button.disabled = true);
  }
  for (const key of Object.keys(requests)) delete requests[key];
}

function initPages() {
  const loaders = {students: loadStudents, courses: loadCourses, attendance: loadAttendance, summary: loadAnalytics};
  for (const [kind, load] of Object.entries(loaders)) {
    const bar = document.createElement('div');
    bar.className = 'page-controls';
    bar.id = kind + 'Pager';
    bar.innerHTML = '<label>Rows <select aria-label="Rows per page"><option>10</option><option>25</option><option>50</option><option>100</option></select></label>' +
      '<output aria-live="polite"></output><button disabled class="btn btn-secondary btn-sm prev">Previous</button>' +
      '<button disabled class="btn btn-secondary btn-sm next">Next</button>';
    document.getElementById(kind + 'TableBody').closest('.table-wrap').after(bar);
    bar.querySelector('.prev').onclick = () => load(Number(bar.dataset.page) - 1);
    bar.querySelector('.next').onclick = () => load(Number(bar.dataset.page) + 1);
    bar.querySelector('select').onchange = () => load(0);
  }
}
if (typeof module !== 'undefined') module.exports = { demoPage, livePageUrl, allPages, resetViewFilters };
