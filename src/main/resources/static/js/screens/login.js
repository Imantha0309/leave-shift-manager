import { api } from '../api.js';
import { session } from '../session.js';
import { h, field } from '../ui.js';

export function renderLogin(root, { message = '', onLogin }) {
  const email = h('input', { type: 'email', id: 'login-email', autocomplete: 'username', required: true });
  const password = h('input', { type: 'password', id: 'login-password', autocomplete: 'current-password', required: true });
  const error = h('p', { class: 'form-error' }, message);
  const submit = h('button', { class: 'btn btn-primary', type: 'submit' }, 'Sign in');

  const form = h('form', {},
    field('Email', email),
    field('Password', password),
    submit,
    error);

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    error.textContent = '';
    submit.disabled = true;
    try {
      const data = await api.post('/api/auth/login', { email: email.value.trim(), password: password.value });
      session.save(data.token, data.user);
      onLogin();
    } catch (loginError) {
      error.textContent = loginError.message;
    } finally {
      submit.disabled = false;
    }
  });

  root.replaceChildren(
    h('div', { class: 'login-page' },
      h('section', { class: 'login-brand' },
        h('span', { class: 'brand-mark' }, 'LS'),
        h('h1', {}, 'Leave & shift management, in one place.'),
        h('p', {}, 'Request leave, swap shifts and approve your team\'s requests.')),
      h('section', { class: 'login-panel' },
        h('div', { class: 'login-card' },
          h('h2', {}, 'Sign in'),
          h('p', { class: 'subtitle' }, 'Use your work email and password.'),
          form,
          h('div', { class: 'login-hint' },
            'Demo profile: hr@leaveflow.test, manager@leaveflow.test or alice@leaveflow.test - password demo1234')))));
  email.focus();
}
