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
