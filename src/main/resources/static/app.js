const API = '/api';
let currentUser = null;
let token;
try {
  token = localStorage.getItem('campusflow_token');
} catch {
  token = null;
}
let authMode = 'login';
let enrolledCourseIds = new Set();
let libraryResources = [];
const courseLessons = new Map();
const selectedLessonIndices = new Map();
const pendingLessonCompletions = new Set();
const $ = (id) => document.getElementById(id);
const authView = $('authView'), appView = $('appView');
const themeToggle = $('themeToggle');
const themeRoot = document.documentElement;

function updateThemeToggle() {
  const isDark = themeRoot.dataset.theme === 'dark';
  themeToggle.setAttribute('aria-pressed', String(isDark));
  themeToggle.title = isDark ? 'Switch to light mode' : 'Switch to dark mode';
}

updateThemeToggle();
themeToggle.addEventListener('click', () => {
  const theme = themeRoot.dataset.theme === 'dark' ? 'light' : 'dark';
  themeRoot.dataset.theme = theme;
  updateThemeToggle();
  try {
    localStorage.setItem('campusflow_theme', theme);
  } catch {
    // The selected theme still applies to this page.
  }
});

function escapeHtml(value = '') {
  return String(value).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
function showToast(message) {
  const toast = $('toast'); toast.textContent = message; toast.classList.add('show');
  setTimeout(() => toast.classList.remove('show'), 2600);
}
async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  if (!(options.body instanceof FormData) && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(API + path, { ...options, headers });
  const data = response.status === 204 ? null : await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.message || data.error || `Request failed (${response.status})`);
  return data;
}
async function authenticatedFetch(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(API + path, { ...options, headers });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || data.error || `Request failed (${response.status})`);
  }
  return response;
}
function setAuthMode(mode) {
  authMode = mode; $('loginTab').classList.toggle('active', mode === 'login');
  $('registerTab').classList.toggle('active', mode === 'register');
  $('nameField').classList.toggle('hidden', mode !== 'register');
  $('authTitle').textContent = mode === 'login' ? 'Sign in to your space' : 'Create your student account';
  $('authSubtitle').textContent = mode === 'login' ? 'Continue where your learning left off.' : 'A better way to stay connected to your campus.';
  $('authSubmit').innerHTML = mode === 'login' ? 'Sign in <span>→</span>' : 'Create account <span>→</span>';
  $('password').autocomplete = mode === 'login' ? 'current-password' : 'new-password';
  $('authMessage').textContent = mode === 'login' ? 'Student accounts can be created here. Teacher and admin accounts are provisioned by an administrator.' : 'Registration creates a student account. Contact your administrator for staff access.';
}
$('loginTab').addEventListener('click', () => setAuthMode('login'));
$('registerTab').addEventListener('click', () => setAuthMode('register'));
$('authForm').addEventListener('submit', async e => {
  e.preventDefault(); $('authSubmit').disabled = true;
  const body = { email: $('email').value.trim(), password: $('password').value };
  if (authMode === 'register') { body.fullName = $('fullName').value.trim(); }
  try {
    const result = await api(authMode === 'login' ? '/auth/login' : '/auth/register', { method: 'POST', body: JSON.stringify(body) });
    token = result.token;
    try {
      localStorage.setItem('campusflow_token', token);
    } catch {
      // Keep the token in memory for this page.
    }
    currentUser = result;
    enterApp();
  } catch (err) { showToast(err.message); }
  finally { $('authSubmit').disabled = false; }
});
function enterApp() {
  authView.classList.add('hidden'); appView.classList.remove('hidden');
  const name = currentUser.name || 'Student', initial = name.charAt(0).toUpperCase();
  $('welcomeName').textContent = name.split(' ')[0]; $('sideName').textContent = name;
  $('sideRole').textContent = currentUser.role.toLowerCase() + ' account';
  $('avatarInitial').textContent = initial; $('topAvatar').textContent = initial;
  $('year').textContent = new Date().getFullYear();
  $('todayLabel').textContent = new Date().toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' });
  $('dateChip').textContent = new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric' });
  document.querySelectorAll('.teacher-only').forEach(el => el.classList.toggle('hidden', !['TEACHER', 'ADMIN'].includes(currentUser.role)));
  $('libraryAdminControls').classList.toggle('hidden', currentUser.role !== 'ADMIN');
  loadDashboard();
}
async function loadDashboard() {
  try {
    const [courses, assignments, announcements, enrollments] = await Promise.all([
      api('/courses'), api('/assignments'), api('/announcements'), api('/enrollments/me')
    ]);
    enrolledCourseIds = new Set(enrollments.map(e => e.courseId));
    populateLessonCourses(courses);
    renderEnrollments(enrollments);
    await renderProgressCards(enrollments);
    $('statCourses').textContent = courses.length; $('statAssignments').textContent = assignments.length;
    $('statAnnouncements').textContent = announcements.length; $('assignmentCount').textContent = assignments.length;
    renderCourses(courses, 'overviewCourses', true); renderCourses(courses, 'allCourses');
    renderAssignments(assignments); renderAnnouncements(announcements);
  } catch (err) { showToast('Could not load dashboard: ' + err.message); }
}
function populateLessonCourses(courses) {
  const select = $('lessonCourse');
  const selectedCourseId = select.value;
  select.innerHTML = '<option value="">Select a course</option>' +
    courses.map(course => `<option value="${course.id}">${escapeHtml(course.title)}</option>`).join('');
  if (courses.some(course => String(course.id) === selectedCourseId)) {
    select.value = selectedCourseId;
  }
}
function renderCourses(courses, target, compact = false) {
  const el = $(target);
  if (!courses.length) { el.innerHTML = '<div class="empty-state">No courses yet. Your courses will appear here.</div>'; return; }
  const symbols = ['⌘', '∑', '✳', '◈', '▱', '✦']; const colors = ['', 'blue', 'orange', 'green', 'pink'];
  el.innerHTML = courses.map((c, i) => {
    const enrolled = enrolledCourseIds.has(c.id);
    const canOpenLessons = ['TEACHER', 'ADMIN'].includes(currentUser?.role);
    const action = currentUser?.role === 'STUDENT'
      ? `<button class="btn ${enrolled ? 'btn-enrolled' : 'btn-primary'} enroll-button" data-course-id="${c.id}" ${enrolled ? 'disabled' : ''}>${enrolled ? '✓ Enrolled' : 'Enrol now →'}</button>`
      : canOpenLessons
        ? `<div class="course-management-actions">
             <button class="btn btn-secondary open-lessons-button" type="button" aria-expanded="false">Open Lessons</button>
             <button class="btn btn-danger delete-course-button" type="button" data-course-id="${c.id}">Delete Course</button>
           </div>
           <div class="enrollment-lessons hidden" aria-live="polite"></div>`
        : '';
    const lessonContainer = canOpenLessons ? 'lesson-course-container' : '';
    return `<article class="course-card ${lessonContainer}" ${canOpenLessons ? `data-course-id="${c.id}"` : ''}><div class="course-cover ${escapeHtml(c.color || colors[i % colors.length])}"><span class="cover-symbol">${symbols[i % symbols.length]}</span></div><div class="course-body"><span class="course-category">${escapeHtml(c.category || 'COURSE')}</span><h3>${escapeHtml(c.title)}</h3><p>${escapeHtml(c.description || 'Explore learning resources and course updates.')}</p><div class="course-meta">◉ ${escapeHtml(c.instructor || 'Campus instructor')}</div>${action}</div></article>`;
  }).join('');
}
function renderEnrollments(items) {
  const el = $('myEnrollments'); $('enrolledCount').textContent = `${items.length} enrolled`;
  if (!items.length) { el.innerHTML = '<div class="empty-state">You have not enrolled in any courses yet. Choose a course below to get started.</div>'; return; }
  el.innerHTML = items.map(e => `<article class="enrollment-row lesson-course-container" data-course-id="${e.courseId}">
    <div class="enrollment-course-info">
      <strong>${escapeHtml(e.title)}</strong>
      <small>${escapeHtml(e.category || 'Course')} · ${escapeHtml(e.instructor || 'Campus instructor')}</small>
    </div>
    <span class="enrollment-status">✓ Enrolled</span>
    <button class="btn btn-secondary open-lessons-button" type="button" aria-expanded="false">Open Lessons</button>
    <div class="enrollment-lessons hidden" aria-live="polite"></div>
  </article>`).join('');
}

async function loadCourseLessons(courseId, row, button) {
  const lessonsPanel = row.querySelector('.enrollment-lessons');
  lessonsPanel.classList.remove('hidden');
  lessonsPanel.innerHTML = '<div class="lesson-list-message">Loading lessons…</div>';
  button.disabled = true;
  button.textContent = 'Loading…';

  try {
    const lessons = await api(`/courses/${encodeURIComponent(courseId)}/lessons`);
    courseLessons.set(String(courseId), lessons);
    if (!lessons.length) selectedLessonIndices.delete(String(courseId));
    renderCourseLessonList(row);
    button.dataset.loaded = 'true';
    button.textContent = 'Hide Lessons';
    button.setAttribute('aria-expanded', 'true');
  } catch (err) {
    lessonsPanel.innerHTML = `<div class="lesson-list-message lesson-list-error">${escapeHtml(err.message || 'Could not load lessons.')}</div>`;
    button.dataset.loaded = 'false';
    button.textContent = 'Retry Lessons';
    button.setAttribute('aria-expanded', 'true');
  } finally {
    button.disabled = false;
  }
}

function renderCourseLessonList(row) {
  const courseId = String(row.dataset.courseId);
  const lessons = courseLessons.get(courseId) || [];
  const lessonsPanel = row.querySelector('.enrollment-lessons');
  const selectedIndex = selectedLessonIndices.get(courseId);
  if (!lessons.length) {
    lessonsPanel.innerHTML = '<div class="lesson-list-message">No lessons have been added to this course yet.</div>';
    return;
  }
  const canManageLessons = ['TEACHER', 'ADMIN'].includes(currentUser?.role);

  lessonsPanel.innerHTML = `
    <ol class="lesson-list">
      ${lessons.map((lesson, index) => `
        <li class="lesson-list-item">
          <button class="lesson-select-button ${selectedIndex === index ? 'selected' : ''}"
                  type="button" data-lesson-index="${index}" aria-pressed="${selectedIndex === index}">
            ${escapeHtml(lesson.title)}
          </button>
          <span class="lesson-completion-status ${lesson.completed ? 'completed' : ''}">
            ${lesson.completed ? 'Completed' : 'Not completed'}
          </span>
          ${canManageLessons
            ? `<button class="btn btn-danger delete-lesson-button" type="button" data-lesson-id="${lesson.id}">Delete</button>`
            : ''}
        </li>`).join('')}
    </ol>
    <section class="lesson-content-viewer hidden" aria-live="polite"></section>`;

  if (Number.isInteger(selectedIndex) && selectedIndex >= 0 && selectedIndex < lessons.length) {
    renderSelectedLesson(row, selectedIndex);
  }
}

function renderSelectedLesson(row, index) {
  const courseId = String(row.dataset.courseId);
  const lessons = courseLessons.get(courseId) || [];
  const lesson = lessons[index];
  if (!lesson) return;

  selectedLessonIndices.set(courseId, index);
  row.querySelectorAll('.lesson-select-button').forEach((button, buttonIndex) => {
    const selected = buttonIndex === index;
    button.classList.toggle('selected', selected);
    button.setAttribute('aria-pressed', String(selected));
  });

  const viewer = row.querySelector('.lesson-content-viewer');
  viewer.classList.remove('hidden');
  viewer.innerHTML = `
    <div class="lesson-viewer-heading">
      <div>
        <span class="eyebrow">LESSON ${index + 1} OF ${lessons.length}</span>
        <h2>${escapeHtml(lesson.title)}</h2>
      </div>
    </div>
    <div class="lesson-content-text">${lesson.content
      ? escapeHtml(lesson.content)
      : '<p class="lesson-content-empty">No content has been added to this lesson yet.</p>'}
    </div>
    ${currentUser?.role === 'STUDENT' ? `
      <div class="lesson-completion-action">
        ${lesson.completed
          ? '<span class="lesson-completion-status completed">✓ Completed</span>'
          : `<button class="btn btn-primary mark-lesson-complete-button"
                     type="button" data-lesson-id="${lesson.id}">Mark as Complete</button>
             <p class="lesson-completion-error hidden" aria-live="polite"></p>`}
      </div>` : ''}
    <div class="lesson-viewer-navigation">
      ${index > 0 ? '<button class="btn btn-secondary" type="button" data-lesson-direction="-1">← Previous Lesson</button>' : '<span></span>'}
      ${index < lessons.length - 1 ? '<button class="btn btn-primary" type="button" data-lesson-direction="1">Next Lesson →</button>' : ''}
    </div>`;
}

function updateCourseProgress(progress) {
  if (!progress || progress.courseId == null) return;
  const card = Array.from($('overviewEnrollments').querySelectorAll('.progress-card'))
    .find(item => item.dataset.courseId === String(progress.courseId));
  if (!card) return;

  const percentage = Math.max(0, Math.min(100, Number(progress.percentage) || 0));
  card.querySelector('.progress-info strong').textContent = `${percentage}%`;
  card.querySelector('.progress-fill').style.width = `${percentage}%`;
  card.querySelector('.progress-note').textContent =
    `${progress.completedLessons} of ${progress.totalLessons} lessons completed`;
}

async function markLessonComplete(row, button) {
  const lessonId = String(button.dataset.lessonId);
  const courseId = String(row.dataset.courseId);
  if (currentUser?.role !== 'STUDENT' || pendingLessonCompletions.has(lessonId)) return;

  pendingLessonCompletions.add(lessonId);
  button.disabled = true;
  button.textContent = 'Marking as Complete…';
  const errorMessage = row.querySelector('.lesson-completion-error');
  if (errorMessage) {
    errorMessage.textContent = '';
    errorMessage.classList.add('hidden');
  }

  try {
    const progress = await api(`/lessons/${encodeURIComponent(lessonId)}/complete`, { method: 'POST' });
    const lessons = courseLessons.get(courseId) || [];
    const lessonIndex = lessons.findIndex(lesson => String(lesson.id) === lessonId);
    if (lessonIndex >= 0) {
      lessons[lessonIndex].completed = true;
      renderCourseLessonList(row);
    }
    updateCourseProgress(progress);
    showToast('Lesson marked as complete.');
  } catch (err) {
    const lessons = courseLessons.get(courseId) || [];
    const lessonIndex = lessons.findIndex(lesson => String(lesson.id) === lessonId);
    if (lessonIndex >= 0) {
      selectedLessonIndices.set(courseId, lessonIndex);
      renderSelectedLesson(row, lessonIndex);
    }
    const viewer = row.querySelector('.lesson-content-viewer');
    const message = viewer?.querySelector('.lesson-completion-error');
    if (message) {
      message.textContent = err.message || 'Could not mark this lesson complete. Please try again.';
      message.classList.remove('hidden');
    } else {
      showToast(err.message || 'Could not mark this lesson complete. Please try again.');
    }
  } finally {
    pendingLessonCompletions.delete(lessonId);
    if (button.isConnected) button.disabled = false;
  }
}

async function deleteLessonFromCourse(row, button) {
  if (!['TEACHER', 'ADMIN'].includes(currentUser?.role)) return;
  const lessonId = String(button.dataset.lessonId);
  const courseId = String(row.dataset.courseId);
  if (!window.confirm('Delete this lesson and its completion records?')) return;

  button.disabled = true;
  try {
    await api(`/lessons/${encodeURIComponent(lessonId)}`, { method: 'DELETE' });
    const lessons = courseLessons.get(courseId) || [];
    const deletedIndex = lessons.findIndex(lesson => String(lesson.id) === lessonId);
    if (deletedIndex >= 0) lessons.splice(deletedIndex, 1);

    const selectedIndex = selectedLessonIndices.get(courseId);
    if (!lessons.length) {
      selectedLessonIndices.delete(courseId);
    } else if (Number.isInteger(selectedIndex)) {
      selectedLessonIndices.set(
        courseId,
        selectedIndex === deletedIndex
          ? Math.min(deletedIndex, lessons.length - 1)
          : selectedIndex > deletedIndex ? selectedIndex - 1 : selectedIndex
      );
    }

    renderCourseLessonList(row);
    document.querySelectorAll('.lesson-course-container').forEach(container => {
      if (container === row || container.dataset.courseId !== courseId) return;
      const panel = container.querySelector('.enrollment-lessons');
      const openButton = container.querySelector('.open-lessons-button');
      if (panel) panel.classList.add('hidden');
      if (openButton) {
        openButton.dataset.loaded = 'false';
        openButton.textContent = 'Open Lessons';
        openButton.setAttribute('aria-expanded', 'false');
      }
    });
    showToast('Lesson deleted.');
  } catch (err) {
    showToast(err.message || 'Could not delete lesson.');
    button.disabled = false;
  }
}

async function deleteCourse(button) {
  if (!['TEACHER', 'ADMIN'].includes(currentUser?.role)) return;
  const courseId = String(button.dataset.courseId);
  if (!window.confirm('Delete this course, its lessons, enrolments, and lesson progress?')) return;

  button.disabled = true;
  try {
    await api(`/courses/${encodeURIComponent(courseId)}`, { method: 'DELETE' });
    courseLessons.delete(courseId);
    selectedLessonIndices.delete(courseId);
    showToast('Course deleted.');
    await loadDashboard();
  } catch (err) {
    showToast(err.message || 'Could not delete course.');
    button.disabled = false;
  }
}

async function handleLessonViewerClick(event) {
  const courseDeleteButton = event.target.closest('.delete-course-button');
  if (courseDeleteButton) {
    await deleteCourse(courseDeleteButton);
    return;
  }

  const lessonDeleteButton = event.target.closest('.delete-lesson-button');
  if (lessonDeleteButton) {
    await deleteLessonFromCourse(
      lessonDeleteButton.closest('.lesson-course-container'),
      lessonDeleteButton
    );
    return;
  }

  const completionButton = event.target.closest('.mark-lesson-complete-button');
  if (completionButton) {
    await markLessonComplete(completionButton.closest('.lesson-course-container'), completionButton);
    return;
  }

  const button = event.target.closest('.open-lessons-button');
  if (button) {
    const row = button.closest('.lesson-course-container');
    const lessonsPanel = row.querySelector('.enrollment-lessons');
    if (button.dataset.loaded === 'true') {
      const shouldOpen = lessonsPanel.classList.contains('hidden');
      lessonsPanel.classList.toggle('hidden', !shouldOpen);
      button.textContent = shouldOpen ? 'Hide Lessons' : 'Open Lessons';
      button.setAttribute('aria-expanded', String(shouldOpen));
      return;
    }

    await loadCourseLessons(row.dataset.courseId, row, button);
    return;
  }

  const lessonButton = event.target.closest('.lesson-select-button');
  if (lessonButton) {
    const row = lessonButton.closest('.lesson-course-container');
    renderSelectedLesson(row, Number(lessonButton.dataset.lessonIndex));
    return;
  }

  const navigationButton = event.target.closest('[data-lesson-direction]');
  if (navigationButton) {
    const row = navigationButton.closest('.lesson-course-container');
    const courseId = String(row.dataset.courseId);
    const index = selectedLessonIndices.get(courseId) + Number(navigationButton.dataset.lessonDirection);
    renderSelectedLesson(row, index);
  }
}

$('myEnrollments').addEventListener('click', handleLessonViewerClick);
$('allCourses').addEventListener('click', handleLessonViewerClick);
$('overviewCourses').addEventListener('click', handleLessonViewerClick);

async function renderProgressCards(items) {
  const el = $('overviewEnrollments');

  if (!items.length) {
    el.innerHTML = `
            <div class="empty-state">
                You haven't enrolled in any courses yet.
                Explore courses to start learning!
            </div>`;
    return;
  }

  const cards = await Promise.all(items.map(async e => {
    let progress = {
      percentage: 0,
      totalLessons: 0,
      completedLessons: 0
    };

    try {
      progress = await api(`/courses/${e.courseId}/progress`);
    } catch (err) {
      console.error('Could not load course progress:', err);
    }

    const percentage = progress.percentage || 0;

    return `
            <article class="progress-card" data-course-id="${e.courseId}">
                <div class="progress-card-top">
                    <span class="course-category">
                        ${escapeHtml(e.category || 'COURSE')}
                    </span>
                    <span class="enrollment-status">✓ Enrolled</span>
                </div>

                <h3>${escapeHtml(e.title)}</h3>
                <p>${escapeHtml(e.instructor || 'Campus instructor')}</p>

                <div class="progress-info">
                    <span>Course progress</span>
                    <strong>${percentage}%</strong>
                </div>

                <div class="progress-track">
                    <div class="progress-fill"
                         style="width:${percentage}%"></div>
                </div>

                <small class="progress-note">
                    ${progress.completedLessons} of
                    ${progress.totalLessons} lessons completed
                </small>
            </article>
        `;
  }));

  el.innerHTML = cards.join('');
}

$('allCourses').addEventListener('click', async e => {
  const button = e.target.closest('.enroll-button'); if (!button || button.disabled) return;
  const courseId = button.dataset.courseId; button.disabled = true; button.textContent = 'Enrolling…';
  try { await api(`/enrollments/courses/${courseId}`, { method: 'POST' }); showToast('You have enrolled successfully!'); await loadDashboard(); }
  catch (err) { showToast(err.message); button.disabled = false; button.textContent = 'Enrol now →'; }
});

function renderAssignments(items) {
  const el = $('allAssignments');
  if (!items.length) { el.innerHTML = '<div class="empty-state">You’re all caught up. No assignments have been published yet.</div>'; return; }
  el.innerHTML = items.map(a => `<article class="list-card"><div><span class="pill">${escapeHtml(a.course || 'Course task')}</span><h3>${escapeHtml(a.title)}</h3><p>${escapeHtml(a.description || 'Follow the instructions shared by your teacher.')}</p></div><div class="list-meta">DUE DATE<br><strong>${a.dueDate ? new Date(a.dueDate + 'T00:00:00').toLocaleDateString() : 'Not specified'}</strong></div></article>`).join('');
}
function renderAnnouncements(items) {
  const compact = $('overviewAnnouncements'), all = $('allAnnouncements');
  const make = (a) => `<article class="announcement-item"><h3>${escapeHtml(a.title)}</h3><p>${escapeHtml(a.message)}</p><small>${escapeHtml(a.author || 'Campus team')} · ${a.createdAt ? new Date(a.createdAt).toLocaleDateString() : ''}</small></article>`;
  compact.innerHTML = items.length ? items.slice(0, 4).map(make).join('') : '<div class="empty-state">No announcements yet.</div>';
  all.innerHTML = items.length ? items.map(a => `<div class="panel">${make(a)}</div>`).join('') : '<div class="empty-state">No announcements yet.</div>';
}
function navigate(page) {
  document.querySelectorAll('.page').forEach(el => el.classList.add('hidden'));
  $(page + 'Page').classList.remove('hidden');
  document.querySelectorAll('.nav-item').forEach(el => el.classList.toggle('active', el.dataset.page === page));
  $('pageCrumb').textContent = page === 'manage' ? 'Manage content' : page.charAt(0).toUpperCase() + page.slice(1);
  $('sidebar').classList.remove('open');
}
document.querySelectorAll('.nav-item').forEach(el => el.addEventListener('click', () => {
  navigate(el.dataset.page);
  if (el.dataset.page === 'library') loadLibrary();
}));
document.querySelectorAll('[data-goto]').forEach(el => el.addEventListener('click', () => navigate(el.dataset.goto)));
$('menuButton').addEventListener('click', () => $('sidebar').classList.toggle('open'));
$('profileButton').addEventListener('click', () => {
  try {
    localStorage.removeItem('campusflow_token');
  } catch {
    // Continue signing out of the current page.
  }
  token = null;
  currentUser = null;
  appView.classList.add('hidden');
  authView.classList.remove('hidden');
  showToast('You have been signed out.');
});
async function submitForm(formId, path, messageId, transform = (v) => v) {
  $(formId).addEventListener('submit', async e => {
    e.preventDefault(); const form = e.currentTarget; const values = Object.fromEntries(new FormData(form).entries());
    try { await api(path, { method: 'POST', body: JSON.stringify(transform(values)) }); $(messageId).textContent = 'Published successfully.'; form.reset(); showToast('Published successfully.'); loadDashboard(); }
    catch (err) { $(messageId).textContent = err.message; showToast(err.message); }
  });
}
submitForm('courseForm', '/courses', 'courseMessage', v => ({ ...v, color: 'violet' }));
submitForm('assignmentForm', '/assignments', 'assignmentMessage', v => ({ ...v, dueDate: v.dueDate || null }));
submitForm('announcementForm', '/announcements', 'announcementMessage');
$('lessonForm').addEventListener('submit', async event => {
  event.preventDefault();
  if (!['TEACHER', 'ADMIN'].includes(currentUser?.role)) return;

  const form = event.currentTarget;
  const values = Object.fromEntries(new FormData(form).entries());
  const courseId = String(values.courseId);
  const button = $('lessonSubmit');
  const message = $('lessonMessage');
  button.disabled = true;
  message.textContent = 'Adding lesson…';

  try {
    await api(`/courses/${encodeURIComponent(courseId)}/lessons`, {
      method: 'POST',
      body: JSON.stringify({
        title: String(values.title).trim(),
        content: values.content,
        lessonOrder: values.lessonOrder ? Number(values.lessonOrder) : null
      })
    });
    form.reset();
    courseLessons.delete(courseId);
    selectedLessonIndices.delete(courseId);
    message.textContent = 'Lesson added successfully.';
    showToast('Lesson added.');
    await loadDashboard();
  } catch (err) {
    message.textContent = err.message || 'Could not add lesson.';
    showToast(message.textContent);
  } finally {
    button.disabled = false;
  }
});

function libraryUrl(query, category) {
  if (query) return `/library/search?q=${encodeURIComponent(query)}`;
  if (category) return `/library/category/${encodeURIComponent(category)}`;
  return '/library';
}
async function loadLibrary(query = $('librarySearchInput').value.trim(), category = $('libraryCategoryFilter').value) {
  const results = $('libraryResults');
  results.innerHTML = '<div class="empty-state">Loading library resources…</div>';
  try {
    const items = await api(libraryUrl(query, category));
    libraryResources = items;
    if (query && category) {
      libraryResources = items.filter(item => (item.category || '').toLocaleLowerCase() === category.toLocaleLowerCase());
    }
    if (!query && !category) updateLibraryCategories(items);
    renderLibrary(libraryResources);
  } catch (err) {
    results.innerHTML = `<div class="empty-state library-error">${escapeHtml(err.message || 'Could not load library resources.')}</div>`;
  }
}
function updateLibraryCategories(items) {
  const select = $('libraryCategoryFilter');
  const selected = select.value;
  const categories = [...new Set(items.map(item => item.category).filter(Boolean))]
    .sort((a, b) => a.localeCompare(b));
  select.innerHTML = '<option value="">All categories</option>' +
    categories.map(category => `<option value="${escapeHtml(category)}">${escapeHtml(category)}</option>`).join('');
  if (categories.includes(selected)) select.value = selected;
}
function renderLibrary(items) {
  const results = $('libraryResults');
  if (!items.length) {
    results.innerHTML = '<div class="empty-state">No library resources found. Try another search or category.</div>';
    return;
  }

  const isAdmin = currentUser?.role === 'ADMIN';
  results.innerHTML = items.map(resource => `
    <article class="library-card">
      <div class="library-card-heading">
        <span class="library-file-icon" aria-hidden="true">PDF</span>
        <span class="pill">${escapeHtml(resource.category || 'General')}</span>
      </div>
      <div class="library-card-body">
        <h2>${escapeHtml(resource.title)}</h2>
        <p class="library-author">${escapeHtml(resource.author || 'Author not specified')}</p>
        <p class="library-description">${escapeHtml(resource.description || 'No description provided.')}</p>
        <small class="library-date">Added ${formatLibraryDate(resource.uploadedAt)}</small>
      </div>
      <div class="library-card-actions">
        <button class="btn btn-primary library-read-button" data-resource-id="${resource.id}">Read online</button>
        <button class="btn btn-secondary library-download-button" data-resource-id="${resource.id}">Download</button>
        ${isAdmin ? `<button class="btn btn-danger library-delete-button" data-resource-id="${resource.id}">Delete</button>` : ''}
      </div>
    </article>
  `).join('');
}
function formatLibraryDate(value) {
  if (!value) return 'date unavailable';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? 'date unavailable' : date.toLocaleDateString();
}
$('librarySearchForm').addEventListener('submit', event => {
  event.preventDefault();
  loadLibrary($('librarySearchInput').value.trim(), $('libraryCategoryFilter').value);
});
$('libraryCategoryFilter').addEventListener('change', () => {
  loadLibrary($('librarySearchInput').value.trim(), $('libraryCategoryFilter').value);
});
$('libraryResults').addEventListener('click', async event => {
  const button = event.target.closest('button[data-resource-id]');
  if (!button) return;
  const id = button.dataset.resourceId;

  if (button.classList.contains('library-delete-button')) {
    if (currentUser?.role !== 'ADMIN' || !window.confirm('Delete this library resource?')) return;
    button.disabled = true;
    try {
      await api(`/library/${encodeURIComponent(id)}`, { method: 'DELETE' });
      showToast('Library resource deleted.');
      await loadLibrary();
    } catch (err) {
      showToast(err.message);
      button.disabled = false;
    }
    return;
  }

  const isRead = button.classList.contains('library-read-button');
  const popup = isRead ? window.open('', '_blank') : null;
  if (isRead && !popup) {
    showToast('Allow pop-ups to read this PDF online.');
    return;
  }
  button.disabled = true;
  try {
    const response = await authenticatedFetch(`/library/${encodeURIComponent(id)}/${isRead ? 'view' : 'download'}`);
    const blob = await response.blob();
    const objectUrl = URL.createObjectURL(blob);
    if (isRead) {
      popup.location.href = objectUrl;
      setTimeout(() => URL.revokeObjectURL(objectUrl), 60000);
    } else {
      const link = document.createElement('a');
      link.href = objectUrl;
      const resource = libraryResources.find(item => String(item.id) === String(id));
      link.download = resource?.originalFilename || `${resource?.title || 'library-resource'}.pdf`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
    }
  } catch (err) {
    if (popup) popup.close();
    showToast(err.message || 'Could not access PDF resource.');
  } finally {
    button.disabled = false;
  }
});
$('libraryUploadForm').addEventListener('submit', async event => {
  event.preventDefault();
  if (currentUser?.role !== 'ADMIN') return;

  const form = event.currentTarget;
  const button = $('libraryUploadButton');
  const message = $('libraryUploadMessage');
  const formData = new FormData(form);
  button.disabled = true;
  message.textContent = 'Uploading PDF…';
  try {
    await api('/library/upload', { method: 'POST', body: formData });
    form.reset();
    message.textContent = 'PDF uploaded successfully.';
    showToast('Library resource uploaded.');
    $('librarySearchInput').value = '';
    $('libraryCategoryFilter').value = '';
    await loadLibrary('', '');
  } catch (err) {
    message.textContent = err.message || 'Could not upload PDF.';
    showToast(message.textContent);
  } finally {
    button.disabled = false;
  }
});
async function boot() {
  if (!token) { authView.classList.remove('hidden'); return; }
  try {
    // Validate stored token through a protected endpoint. The profile is refreshed by a small auth identity endpoint in a later milestone.
    const me = await api('/auth/me'); currentUser = me; enterApp();
  } catch (_) { localStorage.removeItem('campusflow_token'); token = null; authView.classList.remove('hidden'); }
}
boot();
