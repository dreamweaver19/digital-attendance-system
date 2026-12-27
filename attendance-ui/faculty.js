'use strict';

const facultyForm = document.getElementById('facultyForm');
const facultyList = document.getElementById('facultyList');
const facultyError = document.getElementById('facultyError');
let facultyEndpoint;

async function refreshFaculty(method, userId, body) {
  const endpoint = facultyEndpoint;
  const session = State.token;
  const current = () => endpoint === facultyEndpoint && session === State.token;
  const submit = document.getElementById('assignInstructor');
  facultyError.classList.add('hidden');
  submit.disabled = true;
  facultyList.textContent = 'Loading instructors...';
  try {
    if (method !== 'GET') {
      await api(method, endpoint + (userId ? '/' + userId : ''), body);
      if (!current()) return;
      facultyForm.reset();
      toast(method === 'PUT' ? 'Instructor assigned' : 'Assignment removed', 'success');
    }
    const instructors = await api('GET', endpoint);
    if (!current()) return;
    facultyList.textContent = instructors.length ? '' : 'No instructors assigned.';
    for (const instructor of instructors) {
      const remove = document.createElement('button');
      remove.type = 'button';
      remove.className = 'btn btn-danger btn-sm';
      remove.textContent = 'Remove';
      remove.onclick = () => {
        if (confirm('Remove ' + instructor.email + ' from this course?')) {
          refreshFaculty('DELETE', instructor.id);
        }
      };
      facultyList.append(instructor.name + ' (' + instructor.email + ') ', remove, document.createElement('br'));
    }
  } catch (error) {
    if (!current()) return;
    facultyList.textContent = 'Reopen this dialog to reload assignments.';
    facultyError.textContent = error.message;
    facultyError.classList.remove('hidden');
  } finally {
    if (current()) submit.disabled = false;
  }
}

function openFaculty(courseId) {
  if (State.user?.role !== 'ADMIN') return;
  const course = State.courses.find(c => c.id === courseId);
  document.getElementById('facultyTitle').textContent = 'Faculty for ' + course.name;
  facultyEndpoint = '/api/admin/courses/' + courseId + '/faculty';
  facultyForm.reset();
  openModal('facultyModal');
  refreshFaculty('GET');
}

facultyForm.addEventListener('submit', event => {
  event.preventDefault();
  refreshFaculty('PUT', null, {
    email: document.getElementById('facultyEmail').value.trim(),
    promote: document.getElementById('facultyConfirm').checked
  });
});

const roster = {
  list: document.getElementById('rosterList'),
  search: document.getElementById('rosterSearch'),
  only: document.getElementById('rosterOnly'),
  count: document.getElementById('rosterCount'),
  prev: document.getElementById('rosterPrev'),
  next: document.getElementById('rosterNext')
};

function openRoster(courseId) {
  if (State.user?.role !== 'ADMIN') return;
  const course = State.courses.find(c => c.id === courseId);
  roster.courseId = courseId;
  document.getElementById('rosterTitle').textContent = 'Roster for ' + course.name;
  roster.search.value = '';
  roster.only.checked = true;
  openModal('rosterModal');
  loadRoster(0);
}

async function loadRoster(page) {
  const ticket = roster.ticket = Symbol();
  const session = State.token;
  const current = () => ticket === roster.ticket && session === State.token;
  const courseId = roster.courseId;
  const enrolled = roster.only.checked;
  const size = 6;
  roster.list.textContent = 'Loading students...';
  roster.prev.disabled = roster.next.disabled = true;
  roster.count.textContent = '';
  try {
    const result = await requestPage('students', page, size, {
      q: roster.search.value.trim(), courseId: enrolled ? courseId : null
    });
    if (!current()) return;
    if (page && !result.items.length) return loadRoster(0);
    roster.list.textContent = result.total ? '' : enrolled && !roster.search.value
      ? 'No enrollments yet. Uncheck the box above to find students.' : 'No matching students.';
    roster.page = page;
    roster.prev.disabled = page === 0;
    roster.next.disabled = (page + 1) * size >= result.total;
    roster.count.textContent = result.total + (enrolled ? ' enrolled' : ' students');
    for (const student of result.items) {
      const row = document.createElement('div');
      const label = document.createElement('span');
      label.textContent = student.name + ' (' + (student.rollNumber || student.email) + ')';
      const action = document.createElement('button');
      action.className = 'btn btn-sm ' + (enrolled ? 'btn-danger' : 'btn-secondary');
      action.textContent = enrolled ? 'Remove' : 'Enroll';
      action.onclick = async () => {
        if (!current()) return;
        if (enrolled && !confirm('Remove ' + student.name + ' from this course?')) return;
        action.disabled = true;
        try {
          await api(enrolled ? 'DELETE' : 'PUT',
            '/api/admin/courses/' + courseId + '/enrollments/' + student.id);
          if (!current()) return;
          if (enrolled) await loadRoster(page);
          else action.textContent = 'Enrolled';
        } catch (error) {
          if (current()) {
            action.disabled = false;
            toast(error.message, 'error');
          }
        }
      };
      row.append(label, action);
      roster.list.append(row);
    }
  } catch (error) {
    if (current()) roster.list.textContent = error.message;
  }
}

roster.only.onchange = () => loadRoster(0);
roster.prev.onclick = () => loadRoster(roster.page - 1);
roster.next.onclick = () => loadRoster(roster.page + 1);
roster.search.oninput = () => {
  clearTimeout(roster.timer);
  roster.timer = setTimeout(() => loadRoster(0), 250);
};
