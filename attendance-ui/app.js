/* =========================================================
   AttendIQ — Main Application JavaScript
   Premium Digital Attendance Management System
   ========================================================= */

'use strict';

// =========================================================
// CONFIG & STATE
// =========================================================
const Config = {
  apiBase: (['localhost', '127.0.0.1'].includes(location.hostname)
    ? 'http://localhost:8080' : 'https://digital-attendance-system-597m.onrender.com'),
};

const demoMode = new URLSearchParams(location.search).get('demo');
const demo = ['1','large'].includes(demoMode) ? sampleData(localDate(), demoMode === 'large') : null;
const State = {
  token:   demo ? null : localStorage.getItem('token') || null,
  user:    demo ? {name: 'Sample workspace', role: 'DEMO'} : JSON.parse(localStorage.getItem('user') || 'null'),
  students:[],
  courses: [],
  attendance: [],
  editingStudentId: null,
  editingAttendanceId: null,
  editingCourseId: null,
  donutChart: null,
  barChart:   null,
  pieChart:   null,
};

// =========================================================
// API HELPER
// =========================================================
async function api(method, path, body = null) {
  if (demo) return demo(method, path);
  const headers = { 'Content-Type': 'application/json' };
  if (State.token) headers['Authorization'] = 'Bearer ' + State.token;

  const opts = { method, headers };
  if (body) opts.body = JSON.stringify(body);

  const session = State.token;
  const res = await fetch(Config.apiBase + path, opts);
  if (session !== State.token) throw new Error('Session changed');

  if (res.status === 401 && path === '/api/auth/login') {
    throw new Error('Invalid email or password');
  }
  if (res.status === 401 && State.token) {
    logout();
    throw new Error('Session expired — please log in again');
  }

  const text = await res.text();
  if (session !== State.token) throw new Error('Session changed');
  const data = text ? JSON.parse(text) : null;

  if (!res.ok) {
    const msg = Object.values(data?.fieldErrors || {})[0] || data?.message || data?.error || `HTTP ${res.status}`;
    throw Object.assign(new Error(msg), {status: res.status});
  }

  return data;
}

// =========================================================
// TOAST
// =========================================================
function toast(message, type = 'info') {
  const icons = {
    success: 'check-circle',
    error:   'alert-circle',
    info:    'info',
  };
  const container = document.getElementById('toastContainer');
  const el = document.createElement('div');
  el.className = `toast ${type}`;
  el.innerHTML = `<i data-lucide="${icons[type]}"></i><span>${escHtml(message)}</span>`;
  container.appendChild(el);
  lucide.createIcons({ nodes: [el] });

  setTimeout(() => {
    el.classList.add('out');
    setTimeout(() => el.remove(), 250);
  }, 3500);
}

// =========================================================
// UTILS
// =========================================================
function escHtml(str) {
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function fmtDate(d) {
  if (!d) return '—';
  return new Date(d).toLocaleDateString('en-IN', { year: 'numeric', month: 'short', day: 'numeric' });
}

function fmtDateLocal(dateStr) {
  if (!dateStr) return '—';
  return dateStr; // already YYYY-MM-DD
}

function statusBadge(status) {
  const classes = { PRESENT:'present', ABSENT:'absent', LATE:'late', EXCUSED:'excused' };
  return `<span class="badge badge-${(classes[status] || 'outline')}">${escHtml(status || '—')}</span>`;
}

function pctBar(pct) {
  const cls = pct >= 75 ? 'high' : pct >= 50 ? 'mid' : 'low';
  return `<div class="pct-bar-wrap">
    <div class="pct-bar"><div class="pct-bar-fill ${cls}" style="width:${Math.min(100,pct)}%"></div></div>
    <span>${pct.toFixed(1)}%</span>
  </div>`;
}

function showLoading(tbodyId, cols) {
  const tbody = document.getElementById(tbodyId);
  if (!tbody) return;
  tbody.innerHTML = `<tr><td colspan="${cols}" class="table-empty">
    <div class="skeleton-list" style="max-width:300px;margin:auto">
      <div class="skeleton-item"></div>
      <div class="skeleton-item"></div>
      <div class="skeleton-item"></div>
    </div>
  </td></tr>`;
}

// =========================================================
// AUTH
// =========================================================
let authMode = 'login';

function initAuth() {
  document.querySelectorAll('.tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      authMode = btn.dataset.authMode;
      document.querySelectorAll('.tab-btn').forEach(b => {
        b.classList.toggle('active', b === btn);
        b.setAttribute('aria-selected', b === btn);
      });
      document.getElementById('nameFieldGroup').style.display = authMode === 'register' ? '' : 'none';
      document.getElementById('authSubmitText').textContent = authMode === 'register' ? 'Create Account' : 'Sign In';
      document.getElementById('loginFormTitle').textContent = authMode === 'register' ? 'Create account' : 'Welcome back';
      document.getElementById('loginFormSub').textContent  = authMode === 'register' ? 'Register as a student' : 'Sign in to your workspace';
      document.getElementById('authError').style.display = 'none';
    });
  });

  document.getElementById('togglePassword').addEventListener('click', () => {
    const input = document.getElementById('authPassword');
    const icon  = document.getElementById('eyeIcon');
    const isText = input.type === 'text';
    input.type = isText ? 'password' : 'text';
    icon.setAttribute('data-lucide', isText ? 'eye' : 'eye-off');
    lucide.createIcons({ nodes: [icon] });
  });

  document.getElementById('authForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const submitBtn = document.getElementById('authSubmit');
    const spinner   = document.getElementById('authSpinner');
    const errEl     = document.getElementById('authError');
    errEl.style.display = 'none';

    submitBtn.disabled = true;
    spinner.classList.remove('hidden');

    const payload = {
      email:    document.getElementById('authEmail').value.trim(),
      password: document.getElementById('authPassword').value,
    };

    if (authMode === 'register') {
      payload.name = document.getElementById('authName').value.trim();
    }

    try {
      const data = await api('POST', `/api/auth/${authMode}`, payload);
      State.token = data.token;
      State.user  = { id: data.id, name: data.name, email: data.email, role: data.role };
      localStorage.setItem('token', data.token);
      localStorage.setItem('user', JSON.stringify(State.user));
      enterApp();
    } catch (err) {
      errEl.textContent = err.message;
      errEl.style.display = 'block';
    } finally {
      submitBtn.disabled = false;
      spinner.classList.add('hidden');
    }
  });
}

function enterApp() {
  resetViewFilters();
  document.getElementById('loginPage').classList.add('hidden');
  document.getElementById('appShell').classList.remove('hidden');

  // Set user info in sidebar
  const name = State.user?.name || 'User';
  const role = State.user?.role || 'USER';
  document.getElementById('sidebarUserName').textContent = name;
  document.getElementById('sidebarUserRole').textContent = role.charAt(0) + role.slice(1).toLowerCase();
  document.getElementById('userAvatar').textContent = name.charAt(0).toUpperCase();
  document.getElementById('accountEmail').textContent = State.user?.email || '—';
  document.getElementById('accountRole').textContent  = role;

  document.body.dataset.role = role;
  const personal = role === 'STUDENT';
  for (const [id, title, subtitle] of [
    ['kpiStudents', 'Present', 'Classes attended'],
    ['kpiLow', 'Absent', 'Classes missed']
  ]) {
    const card = document.getElementById(id);
    for (const [selector, label] of [['.kpi-label', title], ['.kpi-sub', subtitle]]) {
      const node = card.querySelector(selector);
      node.dataset.original ??= node.textContent;
      node.textContent = personal ? label : node.dataset.original;
    }
  }
  document.getElementById('authForm').reset();
  navigateTo('dashboard');
  lucide.createIcons();
}

function logout() {
  if (demo) return location.replace('./');
  resetViewFilters();
  for (const key of ['barChart', 'pieChart', 'donutChart']) {
    State[key]?.destroy();
    State[key] = null;
  }
  document.querySelectorAll('.modal').forEach(modal => closeModal(modal.id));
  document.querySelectorAll('#rosterList, #facultyList, #mAttStudent, #mAttCourse').forEach(el => el.replaceChildren());
  document.getElementById('courseTrends').replaceChildren();
  document.getElementById('bulkRows').replaceChildren();
  document.getElementById('auditRows').replaceChildren();
  State.students = [];
  State.courses = [];
  State.attendance = [];
  document.querySelectorAll('tbody, #activityFeed').forEach(node => node.replaceChildren());
  State.token = null;
  State.user  = null;
  localStorage.removeItem('token');
  localStorage.removeItem('user');
  document.getElementById('appShell').classList.add('hidden');
  document.getElementById('loginPage').classList.remove('hidden');
  lucide.createIcons();
}

// =========================================================
// NAVIGATION
// =========================================================
const viewTitles = {
  dashboard:  ['Dashboard', 'Overview'],
  students:   ['Students', 'Manage Profiles'],
  attendance: ['Attendance', 'Records & Marking'],
  courses:    ['Courses', 'Course Catalogue'],
  analytics:  ['Analytics', 'Performance Insights'],
  settings:   ['Settings', 'Workspace'],
};

function navigateTo(view) {
  document.querySelectorAll('.nav-item').forEach(item => {
    item.classList.toggle('active', item.dataset.view === view);
  });

  document.querySelectorAll('.view').forEach(v => {
    v.classList.toggle('active', v.id === `${view}View`);
    v.classList.toggle('hidden', v.id !== `${view}View`);
  });

  const [eyebrow, title] = viewTitles[view] || [view, ''];
  document.getElementById('topbarEyebrow').textContent = eyebrow;
  document.getElementById('topbarTitle').textContent   = title;

  // Load data
  if (view === 'dashboard') loadDashboard();
  if (view === 'students')   loadStudents();
  if (view === 'attendance') loadAttendance();
  if (view === 'courses')    loadCourses();
  if (view === 'analytics') { loadAnalytics(); loadTrends(); }

  // Close mobile sidebar
  document.getElementById('sidebar').classList.remove('open');
  document.getElementById('sidebarOverlay').classList.add('hidden');
}

// =========================================================
// DASHBOARD
// =========================================================
function localDate() {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

async function overview() {
  if (!demo) return api('GET', '/api/reports/overview?today=' + localDate());
  const summary = demo('GET', '/api/attendance/summary');
  return { ...recordStats(demo('GET', '/api/attendance/all')), totalStudents: summary.length,
    lowAttendanceStudents: summary.filter(s => s.lowAttendance).length };
}

function recordStats(records) {
  const today = localDate();
  const count = (status, daily = false) =>
    records.filter(r => r.status === status && (!daily || r.date === today)).length;
  const present = count('PRESENT');
  return {
    totalAttendanceRecords: records.length,
    totalPresent: present, totalAbsent: count('ABSENT'), totalLate: count('LATE'), totalExcused: count('EXCUSED'),
    presentToday: count('PRESENT', true), absentToday: count('ABSENT', true), lateToday: count('LATE', true), excusedToday: count('EXCUSED', true),
    overallAttendanceRate: records.length ? 100 * present / records.length : 0,
  };
}

async function loadDashboard() {
  const token = State.token;
  const personal = State.user.role === 'STUDENT';
  document.getElementById('linkNotice').classList.add('hidden');
  document.getElementById('activityFeed').replaceChildren();
  document.getElementById('todayDate').textContent = new Date().toLocaleDateString('en-IN', {
    weekday: 'short', month: 'short', day: 'numeric'
  });

  try {
    const [recent, stats] = await Promise.all([requestPage('attendance', 0, 12), overview()]);
    if (token !== State.token) return;
    const firstCount = personal ? stats.totalPresent : stats.totalStudents;
    const lastCount = personal ? stats.totalAbsent : stats.lowAttendanceStudents;
    document.getElementById('linkNotice').classList.toggle('hidden', !personal || stats.totalStudents > 0);
    renderActivityFeed(recent.items);
    animateNumber(document.getElementById('kpiStudentVal'), firstCount);
    animateNumber(document.getElementById('kpiRecordVal'), stats.totalAttendanceRecords);

    const rate = stats.overallAttendanceRate || 0;
    document.getElementById('kpiRateVal').textContent = rate.toFixed(1) + '%';
    animateNumber(document.getElementById('kpiLowVal'), lastCount);

    document.getElementById('todayPresent').textContent = stats.presentToday;
    document.getElementById('todayAbsent').textContent  = stats.absentToday;
    document.getElementById('todayLate').textContent    = stats.lateToday;

    document.getElementById('todayExcused').textContent = stats.excusedToday;
    const total = stats.presentToday + stats.absentToday + stats.lateToday + stats.excusedToday;
    const pct   = total > 0 ? Math.round((stats.presentToday / total) * 100) : 0;
    document.getElementById('donutPct').textContent = pct + '%';
    renderDonut(stats.presentToday, stats.absentToday, stats.lateToday, stats.excusedToday);
  } catch (e) {
    if (token === State.token) toast(e.message, 'error');
  }


}

function animateNumber(el, target) {
  if (!el) return;
  const session = State.token;
  const start = 0;
  const duration = 800;
  const startTime = performance.now();
  function update(now) {
    if (session !== State.token) return;
    const elapsed = now - startTime;
    const progress = Math.min(elapsed / duration, 1);
    const eased = 1 - Math.pow(1 - progress, 3); // ease-out-cubic
    el.textContent = Math.round(start + (target - start) * eased).toLocaleString();
    if (progress < 1) requestAnimationFrame(update);
  }
  requestAnimationFrame(update);
}

function renderDonut(present, absent, late, excused) {
  const canvas = document.getElementById('donutChart');
  if (!canvas) return;
  if (State.donutChart) State.donutChart.destroy();

  State.donutChart = new Chart(canvas, {
    type: 'doughnut',
    data: {
      labels: ['Present', 'Absent', 'Late', 'Excused'],
      datasets: [{
        data: [present, absent, late, excused],
        backgroundColor: ['#22c55e', '#f04c4c', '#f59e0b', '#818cf8'],
        borderWidth: 0,
        hoverOffset: 4,
      }]
    },
    options: {
      responsive: true,
      cutout: '72%',
      plugins: {
        legend: { display: false },
        tooltip: {
          callbacks: {
            label: ctx => ` ${ctx.label}: ${ctx.parsed}`
          }
        }
      }
    }
  });
}

function renderActivityFeed(records) {
  const feed = document.getElementById('activityFeed');
  try {

    const recent = records.slice(0, 12);
    if (!recent.length) {
      feed.innerHTML = '<p style="color:var(--c-text-3);font-size:0.85rem;padding:8px 0">No attendance records yet.</p>';
      return;
    }
    feed.innerHTML = recent.map(r => `
      <div class="activity-item">
        <div class="activity-dot ${r.status?.toLowerCase()}"></div>
        <div>
          <div class="activity-name">${escHtml(r.studentName || '—')}</div>
          <div class="activity-meta">${escHtml(r.status || '—')} · ${fmtDateLocal(r.date)} · Course #${r.courseId || '?'}</div>
        </div>
      </div>
    `).join('');
  } catch (e) {
    feed.innerHTML = '<p style="color:var(--c-text-3);font-size:0.85rem;padding:8px 0">Unable to load activity.</p>';
  }
}

// =========================================================
// STUDENTS
// =========================================================
function loadStudents(page = 0) {
  return loadTable('students', page, renderStudentsTable, { q: document.getElementById('studentSearch').value });
}

function renderStudentsTable(students) {
  const tbody = document.getElementById('studentsTableBody');
  if (!students.length) {
    tbody.innerHTML = `<tr><td colspan="7" class="table-empty">No matching students.</td></tr>`;
    return;
  }
  tbody.innerHTML = students.map(s => `
    <tr>
      <td class="cell-primary">${escHtml(s.name)}</td>
      <td>${escHtml(s.email)}</td>
      <td class="cell-mono">${escHtml(s.rollNumber || '—')}</td>
      <td>${escHtml(s.department || '—')}</td>
      <td>${escHtml(s.semester || '—')}</td>
      <td>${escHtml(s.section || '—')}</td>
      <td>
        <div class="table-actions">
          ${State.user.role === 'ADMIN' ? `<button class="btn btn-secondary btn-sm" onclick="linkStudent(${s.id})">
            ${s.linked ? 'Unlink' : 'Link account'}
          </button>` : ''}
          <button class="btn btn-secondary btn-sm" aria-label="Edit student" onclick="openEditStudent(${s.id})">
            <i data-lucide="pencil"></i>
          </button>
          <button class="btn btn-danger btn-sm" aria-label="Delete student" onclick="confirmDeleteStudent(${s.id})">
            <i data-lucide="trash-2"></i>
          </button>
        </div>
      </td>
    </tr>
  `).join('');
  lucide.createIcons();
}

async function linkStudent(id) {
  const student = State.students.find(s => s.id === id);
  if (!student) return;
  const action = student.linked ? 'Remove access for ' : 'Verify the student’s identity before granting attendance access to ';
  if (!confirm(action + student.email + '?')) return;
  try {
    await api('PUT', '/api/students/' + id + '/account?linked=' + !student.linked);
    await loadStudents();
    toast(student.linked ? 'Account unlinked' : 'Account linked', 'success');
  } catch (e) {
    toast(e.message, 'error');
  }
}

function openAddStudent() {
  State.editingStudentId = null;
  document.getElementById('studentModalTitle').textContent = 'Add Student';
  document.getElementById('studentModalSubmit').textContent = 'Add Student';
  document.getElementById('studentModalForm').reset();
  document.getElementById('studentModalError').classList.add('hidden');
  openModal('studentModal');
}

function openEditStudent(id) {
  const s = State.students.find(x => x.id === id);
  if (!s) return;
  State.editingStudentId = id;
  document.getElementById('studentModalTitle').textContent = 'Edit Student';
  document.getElementById('studentModalSubmit').textContent = 'Save Changes';
  document.getElementById('mStudentName').value    = s.name || '';
  document.getElementById('mStudentEmail').value   = s.email || '';
  document.getElementById('mStudentRoll').value    = s.rollNumber || '';
  document.getElementById('mStudentPhone').value   = s.phone || '';
  document.getElementById('mStudentDept').value    = s.department || '';
  document.getElementById('mStudentSem').value     = s.semester || '';
  document.getElementById('mStudentSection').value = s.section || '';
  document.getElementById('studentModalError').classList.add('hidden');
  openModal('studentModal');
}

async function confirmDeleteStudent(id) {
  const name = State.students.find(row => row.id === id)?.name;
  if (!confirm(`Delete student "${name}"? This action cannot be undone.`)) return;
  try {
    await api('DELETE', `/api/students/${id}`);
    toast(`Student "${name}" deleted`, 'success');
    loadStudents();
  } catch (e) {
    toast(e.message, 'error');
  }
}

document.getElementById('studentModalForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const errEl = document.getElementById('studentModalError');
  errEl.classList.add('hidden');

  const payload = {
    name:       document.getElementById('mStudentName').value.trim(),
    email:      document.getElementById('mStudentEmail').value.trim(),
    rollNumber: document.getElementById('mStudentRoll').value.trim() || null,
    phone:      document.getElementById('mStudentPhone').value.trim() || null,
    department: document.getElementById('mStudentDept').value.trim() || null,
    semester:   document.getElementById('mStudentSem').value.trim() || null,
    section:    document.getElementById('mStudentSection').value.trim() || null,
  };

  const btn = document.getElementById('studentModalSubmit');
  btn.disabled = true;
  try {
    if (State.editingStudentId) {
      await api('PUT', `/api/students/${State.editingStudentId}`, payload);
      toast('Student updated successfully', 'success');
    } else {
      await api('POST', '/api/students', payload);
      toast('Student added successfully', 'success');
    }
    closeModal('studentModal');
    loadStudents();
  } catch (e) {
    errEl.textContent = e.message;
    errEl.classList.remove('hidden');
  } finally {
    btn.disabled = false;
  }
});

// Student search
document.getElementById('studentSearch').addEventListener('input', debounce(() => loadStudents(), 250));

// =========================================================
// ATTENDANCE
// =========================================================
function historyFilters() {
  return {date: document.getElementById('attendanceDateFilter').value,
    status: document.getElementById('attendanceStatusFilter').value};
}

function loadAttendance(page = 0) {
  document.getElementById('exportCsv').disabled = true;
  document.getElementById('streamChoice').hidden = true;
  document.getElementById('streamCsv').checked = false;
  return loadTable('attendance', page, renderAttendanceTable, historyFilters());
}

function renderAttendanceTable(records) {
  const tbody = document.getElementById('attendanceTableBody');
  if (!records.length) {
    tbody.innerHTML = `<tr><td colspan="6" class="table-empty">No attendance records yet.</td></tr>`;
    return;
  }
  tbody.innerHTML = records.map(r => `
    <tr>
      <td class="cell-primary">${escHtml(r.studentName || '—')}</td>
      <td>${fmtDateLocal(r.date)} · P${r.period || 1}</td>
      <td>${escHtml(r.courseName || 'Course #' + r.courseId)}</td>
      <td>${statusBadge(r.status)}</td>
      <td>${escHtml(r.remarks || '—')}</td>
      <td>
        <div class="table-actions">
          <button class="btn btn-secondary btn-sm" onclick="showAudit(${r.id})">History</button>
          <button class="btn btn-secondary btn-sm" aria-label="Edit attendance" onclick="openEditAttendance(${r.id})">
            <i data-lucide="pencil"></i>
          </button>
        </div>
      </td>
    </tr>
  `).join('');
  lucide.createIcons();
}

// Export the complete filtered result, independent of the visible page.
document.getElementById('exportCsv').addEventListener('click', async event => {
  const button = event.currentTarget;
  const filters = historyFilters();
  const session = State.token;
  button.disabled = true;
  let blob;
  try {
    if (!demo) {
      await exportMarks(filters, session);
      return;
    }
    const rows = await allPages(page => requestPage('attendance', page, 100, filters));
    if (!rows.length || session !== State.token) return;
    blob = new Blob(['\uFEFF', attendanceCsv(rows)], {type: 'text/csv;charset=utf-8'});
  } catch (e) {
    if (e.name !== 'AbortError') toast(e.message, 'error');
    return;
  } finally {
    button.disabled = !State.attendance.length;
  }
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = 'attendance-' + localDate() + '.csv';
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 30000);
});

document.getElementById('attendanceDateFilter').addEventListener('change', () => loadAttendance());
document.getElementById('attendanceStatusFilter').addEventListener('change', () => loadAttendance());

async function openMarkAttendanceModal() {
  State.editingAttendanceId = null;
  document.getElementById('mAttStudent').disabled = false;
  document.getElementById('mAttCourse').disabled = false;
  document.getElementById('attendanceModalTitle').textContent = 'Mark Attendance';
  document.getElementById('attendanceModalSubmit').textContent = 'Mark';
  document.getElementById('attendanceModalForm').reset();
  document.getElementById('mAttDate').value = localDate();
  prepareMarkFields(false);
  document.getElementById('attendanceModalError').classList.add('hidden');

  await populateCourseSelect('mAttCourse');
  await populateStudentSelect('mAttStudent');
  openModal('attendanceModal');
}

async function openEditAttendance(id) {
  const r = State.attendance.find(x => x.id === id);
  if (!r) return;
  State.editingAttendanceId = id;
  document.getElementById('mAttStudent').disabled = true;
  document.getElementById('mAttCourse').disabled = true;
  document.getElementById('attendanceModalTitle').textContent = 'Edit Attendance';
  document.getElementById('attendanceModalSubmit').textContent = 'Save Changes';
  document.getElementById('attendanceModalError').classList.add('hidden');

  prepareMarkFields(true);
  document.getElementById('mAttCourse').replaceChildren(new Option(r.courseName, r.courseId));
  document.getElementById('mAttStudent').replaceChildren(new Option(r.studentName, r.studentId));
  document.getElementById('mAttPeriod').value = r.period || 1;
  document.getElementById('mAttDate').value    = r.date;
  document.getElementById('mAttStatus').value  = r.status;
  document.getElementById('mAttRemarks').value = r.remarks || '';
  openModal('attendanceModal');
}

document.getElementById('attendanceModalForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const errEl = document.getElementById('attendanceModalError');
  errEl.classList.add('hidden');

  const payload = {
    studentId: Number(document.getElementById('mAttStudent').value),
    courseId:  Number(document.getElementById('mAttCourse').value),
    date:      document.getElementById('mAttDate').value,
    status:    document.getElementById('mAttStatus').value,
    period:    Number(document.getElementById('mAttPeriod').value),
    reason:    document.getElementById('editReason').value.trim() || null,
    remarks:   document.getElementById('mAttRemarks').value.trim() || null,
  };

  const btn = document.getElementById('attendanceModalSubmit');
  btn.disabled = true;
  try {
    if (State.editingAttendanceId) {
      await api('PUT', `/api/attendance/${State.editingAttendanceId}`, payload);
      toast('Attendance updated', 'success');
    } else {
      await api('POST', '/api/attendance/mark', payload);
      toast('Attendance marked', 'success');
    }
    closeModal('attendanceModal');
    loadAttendance();
    if (document.getElementById('dashboardView').classList.contains('active')) {
      loadDashboard();
    }
  } catch (e) {
    errEl.textContent = e.message;
    errEl.classList.remove('hidden');
  } finally {
    btn.disabled = false;
  }
});

let studentRequest;
document.getElementById('mAttCourse').addEventListener('change', () => {
  if (State.user?.role === 'FACULTY') populateStudentSelect('mAttStudent');
});

async function populateStudentSelect(selectId) {
  const sel = document.getElementById(selectId);
  const current = sel.value;
  sel.innerHTML = '<option value="">Select a student…</option>';
  try {
    const ticket = studentRequest = Symbol();
    const scoped = State.user?.role === 'FACULTY';
    const courseId = document.getElementById('mAttCourse').value;
    if (scoped && !courseId) {
      sel.options[0].textContent = 'Select a course first';
      return;
    }
    const {items: students, total} = await requestPage('students', 0, 100, {
      q: document.getElementById('findStudent').value, courseId: scoped ? courseId : null
    });
    if (total > 100) sel.options[0].textContent = 'First 100 shown. Search to narrow.';
    if (ticket !== studentRequest) return;
    if (!students.length) sel.options[0].textContent = 'No students available';
    students.forEach(s => {
      const opt = document.createElement('option');
      opt.value = s.id;
      opt.textContent = `${s.name} (${s.rollNumber || s.email})`;
      sel.appendChild(opt);
    });
    if (current && !scoped) sel.value = current;
  } catch (e) { toast(e.message, 'error'); }
}

async function populateCourseSelect(selectId) {
  await findCourses(selectId, 'findCourse');
}

// =========================================================
// COURSES
// =========================================================
function loadCourses(page = 0) {
  return loadTable('courses', page, renderCoursesTable, { q: document.getElementById('courseSearch').value });
}

function renderCoursesTable(courses) {
  const tbody = document.getElementById('coursesTableBody');
  if (!courses.length) {
    tbody.innerHTML = `<tr><td colspan="6" class="table-empty">No matching courses available.</td></tr>`;
    return;
  }
  tbody.innerHTML = courses.map(c => `
    <tr>
      <td class="cell-primary">${escHtml(c.name)}</td>
      <td class="cell-mono">${escHtml(c.code)}</td>
      <td>${escHtml(c.department || '—')}</td>
      <td>${c.credits ?? '—'}</td>
      <td><span class="badge ${c.active ? 'badge-active' : 'badge-inactive'}">${c.active ? 'Active' : 'Inactive'}</span></td>
      <td>
        <div class="table-actions">
          <button class="btn btn-secondary btn-sm" onclick="openRoster(${c.id})">Roster</button>
          <button class="btn btn-secondary btn-sm" onclick="openFaculty(${c.id})">Faculty</button>
          <button class="btn btn-secondary btn-sm" aria-label="Edit course" onclick="openEditCourse(${c.id})">
            <i data-lucide="pencil"></i>
          </button>
          <button class="btn btn-danger btn-sm" aria-label="Delete course" onclick="confirmDeleteCourse(${c.id})">
            <i data-lucide="trash-2"></i>
          </button>
        </div>
      </td>
    </tr>
  `).join('');
  lucide.createIcons();
}

function openAddCourse() {
  State.editingCourseId = null;
  document.getElementById('courseModalTitle').textContent = 'Add Course';
  document.getElementById('courseModalSubmit').textContent = 'Add Course';
  document.getElementById('courseModalForm').reset();
  document.getElementById('courseModalError').classList.add('hidden');
  openModal('courseModal');
}

function openEditCourse(id) {
  const c = State.courses.find(x => x.id === id);
  if (!c) return;
  State.editingCourseId = id;
  document.getElementById('courseModalTitle').textContent = 'Edit Course';
  document.getElementById('courseModalSubmit').textContent = 'Save Changes';
  document.getElementById('mCourseName').value    = c.name || '';
  document.getElementById('mCourseCode').value    = c.code || '';
  document.getElementById('mCourseDept').value    = c.department || '';
  document.getElementById('mCourseCredits').value = c.credits || '';
  document.getElementById('mCourseDesc').value    = c.description || '';
  document.getElementById('courseModalError').classList.add('hidden');
  openModal('courseModal');
}

async function confirmDeleteCourse(id) {
  const name = State.courses.find(row => row.id === id)?.name;
  if (!confirm(`Delete course "${name}"? This action cannot be undone.`)) return;
  try {
    await api('DELETE', `/api/courses/${id}`);
    toast(`Course "${name}" deleted`, 'success');
    loadCourses();
  } catch (e) {
    toast(e.message, 'error');
  }
}

document.getElementById('courseModalForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const errEl = document.getElementById('courseModalError');
  errEl.classList.add('hidden');

  const payload = {
    name:        document.getElementById('mCourseName').value.trim(),
    code:        document.getElementById('mCourseCode').value.trim(),
    department:  document.getElementById('mCourseDept').value.trim() || null,
    credits:     Number(document.getElementById('mCourseCredits').value) || null,
    description: document.getElementById('mCourseDesc').value.trim() || null,
    active:      true,
  };

  const btn = document.getElementById('courseModalSubmit');
  btn.disabled = true;
  try {
    if (State.editingCourseId) {
      await api('PUT', `/api/courses/${State.editingCourseId}`, payload);
      toast('Course updated', 'success');
    } else {
      await api('POST', '/api/courses', payload);
      toast('Course created', 'success');
    }
    closeModal('courseModal');
    loadCourses();
  } catch (e) {
    errEl.textContent = e.message;
    errEl.classList.remove('hidden');
  } finally {
    btn.disabled = false;
  }
});

// Course search
document.getElementById('courseSearch').addEventListener('input', debounce(() => loadCourses(), 250));

// =========================================================
// ANALYTICS
// =========================================================
async function loadAnalytics(page = 0) {
  try {
    await loadTable('summary', page, renderSummaryTable);
    const stats = await overview();
    if (stats) {
      renderBarChart(stats);
      renderPieChart(stats);
    }
  } catch (e) {
    toast(e.message, 'error');
  }
}

function renderSummaryTable(summary) {
  const tbody = document.getElementById('summaryTableBody');
  if (!summary.length) {
    tbody.innerHTML = `<tr><td colspan="8" class="table-empty">No data available yet.</td></tr>`;
    return;
  }
  tbody.innerHTML = summary.map(s => `
    <tr>
      <td class="cell-primary">${escHtml(s.studentName)}</td>
      <td>${s.totalClasses}</td>
      <td>${s.presentCount}</td>
      <td>${s.absentCount}</td>
      <td>${s.lateCount}</td>
      <td>${s.excusedCount}</td>
      <td>${pctBar(s.attendancePercentage)}</td>
      <td>${!s.totalClasses ? 'No records' : s.lowAttendance
        ? '<span class="badge badge-absent">⚠ Low</span>'
        : '<span class="badge badge-active">Good</span>'}</td>
    </tr>
  `).join('');
}

function renderBarChart(stats) {
  const canvas = document.getElementById('barChart');
  if (!canvas) return;
  if (State.barChart) State.barChart.destroy();

  State.barChart = new Chart(canvas, {
    type: 'bar',
    data: {
      labels: ['Present', 'Absent', 'Late', 'Excused'],
      datasets: [{
        label: 'Total',
        data: [stats.totalPresent, stats.totalAbsent, stats.totalLate, stats.totalExcused],
        backgroundColor: ['#22c55e', '#f04c4c', '#f59e0b', '#818cf8'],
        borderColor: ['#22c55e', '#f04c4c', '#f59e0b', '#818cf8'],
        borderWidth: 1.5,
        borderRadius: 6,
      }]
    },
    options: {
      responsive: true,
      plugins: { legend: { display: false } },
      scales: {
        x: { grid: { color: 'rgba(255,255,255,0.04)' }, ticks: { color: '#9090a8' } },
        y: { grid: { color: 'rgba(255,255,255,0.04)' }, ticks: { color: '#9090a8' } },
      }
    }
  });
}

function renderPieChart(stats) {
  const canvas = document.getElementById('pieChart');
  if (!canvas) return;
  if (State.pieChart) State.pieChart.destroy();

  State.pieChart = new Chart(canvas, {
    type: 'doughnut',
    data: {
      labels: ['Present', 'Absent', 'Late', 'Excused'],
      datasets: [{
        data: [stats.totalPresent, stats.totalAbsent, stats.totalLate, stats.totalExcused],
        backgroundColor: ['#22c55e', '#f04c4c', '#f59e0b', '#818cf8'],
        borderWidth: 0,
      }]
    },
    options: {
      responsive: true,
      cutout: '60%',
      plugins: {
        legend: {
          position: 'bottom',
          labels: { color: '#9090a8', font: { size: 12 } }
        }
      }
    }
  });
}

// =========================================================
// SETTINGS
// =========================================================
function initSettings() {
  document.getElementById('openChangePwdBtn').addEventListener('click', () => {
    openModal('changePwdModal');
    document.getElementById('changePwdForm').reset();
    document.getElementById('changePwdError').classList.add('hidden');
  });

  document.getElementById('changePwdForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const errEl = document.getElementById('changePwdError');
    errEl.classList.add('hidden');
    try {
      await api('PUT', '/api/auth/change-password', {
        currentPassword: document.getElementById('mCurrentPwd').value,
        newPassword:     document.getElementById('mNewPwd').value,
      });
      logout();
      toast('Password changed. Sign in again.', 'success');
      closeModal('changePwdModal');
    } catch (e) {
      errEl.textContent = e.message;
      errEl.classList.remove('hidden');
    }
  });
}

// =========================================================
// MODALS
// =========================================================
function openModal(id) {
  document.getElementById(id).classList.remove('hidden');
  document.getElementById('modalBackdrop').classList.remove('hidden');
  document.getElementById(id).querySelector('input, select')?.focus();
}

function closeModal(id) {
  document.getElementById(id).classList.add('hidden');
  const anyOpen = document.querySelectorAll('.modal:not(.hidden)').length > 0;
  if (!anyOpen) document.getElementById('modalBackdrop').classList.add('hidden');
}

document.querySelectorAll('[data-close-modal]').forEach(btn => {
  btn.addEventListener('click', () => closeModal(btn.dataset.closeModal));
});

document.getElementById('modalBackdrop').addEventListener('click', () => {
  document.querySelectorAll('.modal:not(.hidden)').forEach(m => closeModal(m.id));
});

document.addEventListener('keydown', e => {
  if (e.key === 'Escape') {
    document.querySelectorAll('.modal:not(.hidden)').forEach(m => closeModal(m.id));
    if (!document.getElementById('cmdPalette').classList.contains('hidden')) closeCmdPalette();
  }
});

// =========================================================
// COMMAND PALETTE
// =========================================================
const cmdCommands = [
  { icon: 'layout-dashboard', label: 'Go to Dashboard', action: () => navigateTo('dashboard') },
  { icon: 'users',           label: 'Go to Students',  action: () => navigateTo('students') },
  { icon: 'calendar-check',  label: 'Go to Attendance',action: () => navigateTo('attendance') },
  { icon: 'book-open',       label: 'Go to Courses',   action: () => navigateTo('courses') },
  { icon: 'bar-chart-2',     label: 'Go to Analytics', action: () => navigateTo('analytics') },
  { icon: 'user-plus',       label: 'Add Student',     action: openAddStudent },
  { icon: 'calendar-plus',   label: 'Mark Attendance', action: openMarkAttendanceModal },
  { icon: 'plus',            label: 'Add Course',      action: openAddCourse },
  { icon: 'log-out',         label: 'Logout',          action: logout },
];

let cmdSelectedIndex = -1;

function openCmdPalette() {
  document.getElementById('cmdPalette').classList.remove('hidden');
  document.getElementById('cmdBackdrop').classList.remove('hidden');
  document.getElementById('cmdInput').value = '';
  renderCmdResults('');
  document.getElementById('cmdInput').focus();
}

function closeCmdPalette() {
  document.getElementById('cmdPalette').classList.add('hidden');
  document.getElementById('cmdBackdrop').classList.add('hidden');
}

function renderCmdResults(query) {
  const q = query.toLowerCase();
  const filtered = cmdCommands.filter(c => {
    if (State.user?.role === 'FACULTY' && c.action === openAddStudent) return false;
    if (demo && [openAddStudent, openMarkAttendanceModal, openAddCourse].includes(c.action)) return false;
    if (State.user?.role !== 'ADMIN' && c.label === 'Add Course') return false;
    if (State.user?.role === 'STUDENT' && ['Go to Students', 'Add Student', 'Mark Attendance'].includes(c.label)) return false;
    return c.label.toLowerCase().includes(q);
  });
  const container = document.getElementById('cmdResults');
  container.innerHTML = filtered.map((c, i) => `
    <div class="cmd-item" data-index="${i}" data-label="${escHtml(c.label)}">
      <i data-lucide="${c.icon}"></i>
      <span>${escHtml(c.label)}</span>
    </div>
  `).join('');
  lucide.createIcons({ nodes: [container] });

  container.querySelectorAll('.cmd-item').forEach(item => {
    item.addEventListener('click', () => {
      const label = item.dataset.label;
      const cmd = filtered.find(c => c.label === label);
      if (cmd) { closeCmdPalette(); cmd.action(); }
    });
  });

  cmdSelectedIndex = -1;
}

document.getElementById('cmdInput').addEventListener('input', function() {
  renderCmdResults(this.value);
});

document.getElementById('cmdInput').addEventListener('keydown', e => {
  const items = document.querySelectorAll('.cmd-item');
  if (e.key === 'ArrowDown') {
    e.preventDefault();
    cmdSelectedIndex = Math.min(cmdSelectedIndex + 1, items.length - 1);
    items.forEach((el, i) => el.classList.toggle('selected', i === cmdSelectedIndex));
    items[cmdSelectedIndex]?.scrollIntoView({ block: 'nearest' });
  } else if (e.key === 'ArrowUp') {
    e.preventDefault();
    cmdSelectedIndex = Math.max(cmdSelectedIndex - 1, 0);
    items.forEach((el, i) => el.classList.toggle('selected', i === cmdSelectedIndex));
    items[cmdSelectedIndex]?.scrollIntoView({ block: 'nearest' });
  } else if (e.key === 'Enter' && cmdSelectedIndex >= 0) {
    items[cmdSelectedIndex]?.click();
  }
});

document.getElementById('cmdBackdrop').addEventListener('click', closeCmdPalette);

// Ctrl+K shortcut
document.addEventListener('keydown', e => {
  if (State.user && (e.ctrlKey || e.metaKey) && e.key === 'k') {
    e.preventDefault();
    if (document.getElementById('cmdPalette').classList.contains('hidden')) {
      openCmdPalette();
    } else {
      closeCmdPalette();
    }
  }
});

// =========================================================
// THEME TOGGLE
// =========================================================
function toggleTheme() {
  const current = document.documentElement.getAttribute('data-theme');
  const next    = current === 'light' ? 'dark' : 'light';
  document.documentElement.setAttribute('data-theme', next);
  localStorage.setItem('theme', next);
  updateThemeIcon(next);
}

function updateThemeIcon(theme) {
  const icon = theme === 'light' ? 'sun' : 'moon';
  ['themeIcon', 'settingsThemeIcon'].forEach(id => {
    const el = document.getElementById(id);
    if (el) { el.setAttribute('data-lucide', icon); lucide.createIcons({ nodes: [el] }); }
  });
  const label = document.getElementById('settingsThemeLabel');
  if (label) label.textContent = theme === 'light' ? 'Light Mode' : 'Dark Mode';
}

// =========================================================
// DEBOUNCE
// =========================================================
function debounce(fn, delay) {
  let t;
  return function(...args) {
    clearTimeout(t);
    t = setTimeout(() => fn.apply(this, args), delay);
  };
}

// =========================================================
// COMPACT TABLE MODE
// =========================================================
document.getElementById('compactToggle').addEventListener('change', function() {
  document.body.classList.toggle('compact-tables', this.checked);
  this.setAttribute('aria-checked', String(this.checked));
});

// =========================================================
// EVENT WIRING
// =========================================================
function wireEvents() {
  // Nav items
  document.querySelectorAll('.nav-item[data-view]').forEach(item => {
    item.addEventListener('click', () => navigateTo(item.dataset.view));
  });

  // Logout
  document.getElementById('logoutButton').addEventListener('click', logout);

  // Theme
  document.getElementById('themeToggle').addEventListener('click', toggleTheme);
  document.getElementById('settingsThemeToggle')?.addEventListener('click', toggleTheme);

  // Mobile sidebar
  document.getElementById('hamburgerBtn').addEventListener('click', () => {
    document.getElementById('sidebar').classList.add('open');
    document.getElementById('sidebarOverlay').classList.remove('hidden');
  });
  document.getElementById('sidebarCloseBtn').addEventListener('click', () => {
    document.getElementById('sidebar').classList.remove('open');
    document.getElementById('sidebarOverlay').classList.add('hidden');
  });
  document.getElementById('sidebarOverlay').addEventListener('click', () => {
    document.getElementById('sidebar').classList.remove('open');
    document.getElementById('sidebarOverlay').classList.add('hidden');
  });

  // Quick action buttons
  document.getElementById('quickMarkBtn').addEventListener('click', () => {
    navigateTo('attendance');
    setTimeout(openMarkAttendanceModal, 150);
  });
  document.getElementById('openAddStudentBtn').addEventListener('click', openAddStudent);
  document.getElementById('openMarkAttendanceBtn').addEventListener('click', openMarkAttendanceModal);
  document.getElementById('openAddCourseBtn').addEventListener('click', openAddCourse);

  // Global search → command palette
  document.getElementById('searchInput').addEventListener('focus', openCmdPalette);
}

// =========================================================
// INIT
// =========================================================
function init() {
  // Apply saved theme
  const savedTheme = localStorage.getItem('theme') || 'dark';
  document.documentElement.setAttribute('data-theme', savedTheme);
  updateThemeIcon(savedTheme);

  lucide.createIcons();
  initAuth();
  initSettings();
  initSessions();
  wireEvents();
  initPages();

  // Auto-login if token exists
  if (demo) {
    document.getElementById('demoBanner').hidden = false;
    if (demoMode === 'large') {
      document.getElementById('sampleLabel').textContent = 'Read-only demo - 1,200 marks';
      const link = document.getElementById('sampleSize');
      link.href = '?demo=1';
      link.textContent = 'Standard demo';
    }
  }
  if (demo || (State.token && State.user)) {
    enterApp();
  }
}

init();
