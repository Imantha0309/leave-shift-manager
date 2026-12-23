import { api } from '../api.js';
import { h, detailList, roleBadge, toast } from '../ui.js';

export async function render(view) {
  const me = await api.get('/api/me');

  const signOut = h('button', { class: 'btn btn-danger', type: 'button' }, 'Sign out');
  signOut.addEventListener('click', () => {
    document.getElementById('logout').click();
  });

  view.append(
    h('div', { class: 'section-head' }, h('h2', {}, 'Settings')),
    h('div', { class: 'panel-grid' },
      h('div', { class: 'card' },
        h('h2', {}, 'Profile'),
        detailList([
          ['Name', me.name],
          ['Email', me.email],
          ['Role', roleBadge(me.role)],
          ['Manager', me.managerName || '-'],
          ['Annual allowance', me.annualAllowance + ' days'],
          ['Sick allowance', me.sickAllowance + ' days'],
        ])),
      h('div', { class: 'card' },
        h('h2', {}, 'Session'),
        h('p', { class: 'muted' }, 'You are signed in with a JWT stored in this tab\'s session storage. It expires after 60 minutes by default.'),
        signOut),
      h('div', { class: 'card' },
        h('h2', {}, 'About'),
        h('p', { class: 'muted' }, 'There are no user-editable settings in this version. Roles, managers and allowances are managed by HR on the People screen.'),
        h('p', { class: 'muted small' }, 'Leave & Shifts · built with Spring Boot, Spring Security and JWT.'))));
}
