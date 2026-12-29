'use strict';

const field = id => document.getElementById(id);
const searches = new Map();

function prepareMarkFields(editing) {
  for (const id of ['findStudent','findCourse']) {
    field(id).hidden = editing;
    field(id).value = '';
  }
  searches.clear();
  studentRequest = null;
  field('mAttDate').max = localDate();
  field('editReason').value = '';
  field('reasonField').hidden = !editing;
}

async function findCourses(id, search) {
  const select = field(id);
  const ticket = Symbol();
  searches.set(id, ticket);
  select.replaceChildren(new Option('Select a course', ''));
  try {
    const result = await requestPage('courses',0,100,{q:field(search).value.trim()});
    if (searches.get(id) !== ticket) return;
    if (result.total > 100) select.options[0].textContent = 'First 100 shown. Search to narrow.';
    for (const c of result.items) {
      if (c.active) select.add(new Option(c.code + ' — ' + c.name, c.id));
    }
  } catch (error) { toast(error.message,'error'); }
}

function resetBulk() {
  searches.delete('bulkRows');
  field('bulkSave').disabled = true;
  field('bulkSave').textContent = 'Save class';
  field('bulkRows').replaceChildren();
  field('bulkError').textContent = '';
}

async function loadClass() {
  resetBulk();
  const courseId = field('bulkCourse').value;
  if (!courseId) return;
  const ticket = Symbol();
  searches.set('bulkRows', ticket);
  const rows = field('bulkRows');
  rows.textContent = 'Loading roster…';
  try {
    const roster = [];
    for (let i = 0; i < 5; i++) {
      const page = await requestPage('students',i,100,{courseId});
      if (ticket !== searches.get('bulkRows')) return;
      if (page.total > 500) throw new Error('Over 500 students. Use individual marking for this course.');
      roster.push(...page.items);
      if (roster.length === page.total) break;
      if (!page.items.length || i === 4) throw new Error('Roster changed. Please reload it.');
    }
    rows.textContent = roster.length ? '' : 'No enrolled students. Ask an admin to update the roster.';
    for (const s of roster) {
      const row = document.createElement('label');
      row.textContent = s.name + ' · ' + (s.rollNumber || s.email);
      const select = document.createElement('select');
      select.className = 'session-input';
      select.dataset.id = s.id;
      select.required = true;
      select.add(new Option('Choose status',''));
      for (const status of ['Present','Absent','Late','Excused']) select.add(new Option(status,status.toUpperCase()));
      row.append(select);
      rows.append(row);
    }
    field('bulkSave').disabled = !roster.length;
    if (roster.length) field('bulkSave').textContent = 'Save ' + roster.length + ' marks';
  } catch (e) { rows.textContent = e.message; }
}

async function showAudit(id) {
  const view = field('auditRows');
  view.textContent = 'Loading changes…';
  openModal('auditModal');
  try {
    const changes = await api('GET','/api/attendance/' + id + '/audit');
    view.textContent = changes.length ? '' : 'No changes recorded since audit history began.';
    for (const h of changes) {
      const item = document.createElement('article');
      const title = document.createElement('strong');
      title.textContent = h.actor + ' · ' + new Date(h.changedAt).toLocaleString();
      const detail = document.createElement('p');
      const version = side => [h[side+'Date'],'P'+h[side+'Period'],h[side+'Status'],h[side+'Notes']].filter(Boolean).join(' · ');
      detail.textContent = (h.beforeStatus ? version('before') + ' → ' : 'Created · ') + version('after');
      item.append(title,detail);
      if (h.reason) item.append('Reason — ' + h.reason);
      view.append(item);
    }
  } catch (e) { view.textContent = e.message; }
}

async function loadTrends() {
  const node = field('courseTrends');
  node.replaceChildren();
  try {
    let rows;
    if (demo) {
      const grouped = new Map();
      for (const r of demo('GET','/api/attendance/all')) {
        const month = r.date.slice(0,7);
        const key = month + '/' + r.courseId;
        if (!grouped.has(key)) grouped.set(key,{month,course:r.courseName,total:0,present:0});
        const g = grouped.get(key);
        g.total++;
        if (r.status === 'PRESENT') g.present++;
      }
      rows = Array.from(grouped.values());
    } else rows = await api('GET','/api/reports/trends');
    node.textContent = rows.length ? '' : 'No marks recorded.';
    for (const row of rows) {
      const line = document.createElement('div');
      const meter = document.createElement('progress');
      meter.max = row.total;
      meter.value = row.present;
      meter.setAttribute('aria-label', row.course + ' ' + row.month);
      const rate = (100 * row.present / row.total).toFixed(1);
      line.append(row.month + ' · ' + row.course, meter, row.present + '/' + row.total + ' · ' + rate + '%');
      node.append(line);
    }
  } catch (error) { node.textContent = error.message; }
}

async function exportMarks(filters, token) {
  const name = 'attendance-' + localDate() + '.csv';
  // Always offer a standard download, including in browsers that expose a blocked picker.
  const stream = State.attendanceTotal > 1000 && field('streamCsv').checked && window.showSaveFilePicker;
  const file = stream ? await window.showSaveFilePicker({suggestedName:name}) : null;
  if (token !== State.token) return;
  let response;
  if (demo) {
    let page = 0;
    const encoder = new TextEncoder();
    response = new Response(new ReadableStream({
      async pull(controller) {
        const result = await requestPage('attendance', page, 100, filters);
        const csv = (page === 0 ? '\uFEFF' : '') + attendanceCsv(result.items, page === 0);
        controller.enqueue(encoder.encode(csv));
        page++;
        if (!result.items.length || page * 100 >= result.total) controller.close();
      }
    }), {headers:{'Content-Type':'text/csv;charset=utf-8'}});
  } else {
    const params = new URLSearchParams();
    for (const [key,value] of Object.entries(filters)) if (value) params.set(key,value);
    response = await fetch(Config.apiBase + '/api/reports/export?' + params,
      {headers:{Authorization:'Bearer ' + token}});
    if (!response.ok || token !== State.token) throw new Error('Could not export attendance. Sign in again.');
  }
  if (file) {
    const writer = await file.createWritable();
    if (token !== State.token) {
      await writer.abort();
      return;
    }
    await response.body.pipeTo(writer);
    toast('CSV saved to disk', 'success');
  } else {
    const link = document.createElement('a');
    link.href = URL.createObjectURL(await response.blob());
    link.download = name;
    if (token === State.token) link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 30000);
  }
}

function initSessions() {
  field('findStudent').oninput = debounce(() => {
    if (!State.editingAttendanceId) populateStudentSelect('mAttStudent');
  },250);
  field('findCourse').oninput = debounce(() => {
    if (State.editingAttendanceId) return;
    findCourses('mAttCourse','findCourse');
    if (State.user?.role === 'FACULTY') populateStudentSelect('mAttStudent');
  },250);
  field('bulkBtn').onclick = () => {
    resetBulk();
    field('bulkForm').reset();
    field('bulkDate').value = field('bulkDate').max = localDate();
    findCourses('bulkCourse','bulkSearch');
    openModal('bulkModal');
  };
  field('bulkCourse').onchange = loadClass;
  field('bulkSearch').oninput = () => {
    resetBulk();
    findCourses('bulkCourse','bulkSearch');
  };
  field('allPresent').onclick = () => {
    for (const option of field('bulkRows').querySelectorAll('select')) option.value = 'PRESENT';
  };
  field('bulkForm').onsubmit = async event => {
    event.preventDefault();
    const marks = Array.from(field('bulkRows').querySelectorAll('select'), select =>
      ({studentId:Number(select.dataset.id),status:select.value}));
    if (!marks.length) return;
    field('bulkSave').disabled = true;
    try {
      const result = await api('POST','/api/attendance/bulk',{
        courseId:Number(field('bulkCourse').value),date:field('bulkDate').value,
        period:Number(field('bulkPeriod').value),marks
      });
      closeModal('bulkModal');
      toast(result.saved + ' marks saved','success');
      field('attendanceDateFilter').value = '';
      field('attendanceStatusFilter').value = '';
      loadAttendance();
    } catch (e) {
      field('bulkError').textContent = e.message;
      field('bulkSave').disabled = false;
    }
  };
  if (!demo) configureCodes();
}

async function configureCodes() {
  try {
    if (!(await api('GET','/api/auth/codes/enabled')).enabled) return;
  } catch { return; }
  field('recoverBtn').classList.remove('hidden');
  field('verifyBtn').classList.remove('hidden');
  let purpose;
  function start(reset) {
    purpose = reset ? 'reset' : 'verify';
    field('codeForm').reset();
    field('codeTitle').textContent = reset ? 'Reset password' : 'Verify email';
    field('codeFields').hidden = true;
    field('resetField').hidden = !reset;
    field('codeEmail').value = reset ? '' : State.user.email;
    field('codeEmail').readOnly = !reset;
    field('codeMessage').textContent = '';
    field('sendCode').textContent = 'Send code';
    field('resetValue').required = field('codeValue').required = false;
    openModal('codeModal');
  }
  field('verifyBtn').onclick = () => start(false);
  field('recoverBtn').onclick = () => start(true);
  field('codeForm').onsubmit = async e => {
    e.preventDefault();
    const first = field('codeFields').hidden;
    const data = {purpose,email:field('codeEmail').value.trim()};
    if (!first) {
      data.code = field('codeValue').value.trim();
      if (purpose === 'reset') data.password = field('resetValue').value;
    }
    field('sendCode').disabled = true;
    try {
      const result = await api('POST','/api/auth/codes/' + (first?'request':'confirm'),data);
      if (first) {
        field('codeMessage').textContent = result.message;
        field('codeFields').hidden = false;
        field('codeEmail').readOnly = field('codeValue').required = true;
        field('resetValue').required = purpose === 'reset';
        field('sendCode').textContent = 'Confirm';
      } else {
        closeModal('codeModal');
        field('codeForm').reset();
        toast(purpose === 'reset' ? 'Password updated. Sign in again.' : 'Email verified','success');
      }
    } catch (err) { field('codeMessage').textContent = err.message; }
    finally { field('sendCode').disabled = false; }
  };
}
