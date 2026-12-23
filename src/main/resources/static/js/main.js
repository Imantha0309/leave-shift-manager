import { session } from './session.js';
import { api, setUnauthorizedHandler } from './api.js';
import { icon } from './icons.js';
import { registerScreen, renderNav, navigate, availableScreens } from './router.js';
import { renderLogin } from './screens/login.js';
import * as dashboard from './screens/dashboard.js';
import * as leave from './screens/leave.js';
import * as shifts from './screens/shifts.js';
import * as approvals from './screens/approvals.js';
import * as holidays from './screens/holidays.js';
import * as people from './screens/people.js';
import * as reports from './screens/reports.js';
import * as settings from './screens/settings.js';

registerScreen({ name: 'dashboard', title: 'Dashboard', label: 'Dashboard', icon: 'layout-dashboard', render: dashboard.render });
registerScreen({ name: 'leave', title: 'Leave', label: 'Leave', icon: 'calendar-days', render: leave.render });
registerScreen({ name: 'shifts', title: 'Shifts', label: 'Shifts', icon: 'clock', render: shifts.render });
registerScreen({ name: 'approvals', title: 'Approvals', label: 'Approvals', icon: 'inbox', roles: ['MANAGER', 'HR'], render: approvals.render });
registerScreen({ name: 'holidays', title: 'Holidays', label: 'Holidays', icon: 'flag', roles: ['HR'], render: holidays.render });
registerScreen({ name: 'people', title: 'People', label: 'People', icon: 'users', roles: ['HR'], render: people.render });
registerScreen({ name: 'reports', title: 'Reports', label: 'Reports', icon: 'chart-column', render: reports.render });
registerScreen({ name: 'settings', title: 'Settings', label: 'Settings', icon: 'settings', render: settings.render });

function initials(name) {
  return name.split(/\s+/).map((part) => part[0] || '').slice(0, 2).join('').toUpperCase();
}

function showLogin(message) {
  session.clear();
  document.getElementById('app').hidden = true;
  const root = document.getElementById('login-root');
  root.hidden = false;
  renderLogin(root, { message, onLogin: enterApp });
}

async function updateBell() {
  const bell = document.getElementById('bell');
  const count = document.getElementById('bell-count');
  const role = session.user ? session.user.role : null;
  if (role !== 'MANAGER' && role !== 'HR') {
    bell.hidden = true;
    count.hidden = true;
    return;
  }
  bell.hidden = false;
  try {
    const [leaveApprovals, swapApprovals] = await Promise.all([
      api.get('/api/leave/approvals'),
      api.get('/api/shifts/swaps/approvals'),
    ]);
    const total = leaveApprovals.length + swapApprovals.length;
    count.textContent = total > 99 ? '99+' : String(total);
    count.hidden = total === 0;
  } catch {
    count.hidden = true;
  }
}

async function enterApp() {
  const root = document.getElementById('login-root');
  root.hidden = true;
  root.replaceChildren();
  document.getElementById('app').hidden = false;

  const user = session.user;
  document.getElementById('user-name').textContent = user.name;
  document.getElementById('user-role').textContent = user.role;
  document.getElementById('avatar').textContent = initials(user.name);
  document.getElementById('logout').replaceChildren(icon('log-out', 16));
  document.getElementById('menu-toggle').replaceChildren(icon('menu', 18));
  document.getElementById('bell').replaceChildren(icon('bell', 18));

  renderNav();
  const hash = location.hash.replace('#', '');
  const initial = availableScreens().some((screen) => screen.name === hash) ? hash : 'dashboard';
  await navigate(initial);
  updateBell();
}

setUnauthorizedHandler(() => showLogin('Your session expired. Sign in again.'));

document.getElementById('logout').addEventListener('click', () => showLogin());
document.getElementById('menu-toggle').addEventListener('click', () => document.body.classList.toggle('sidebar-open'));
document.getElementById('bell').addEventListener('click', () => navigate('approvals'));
window.addEventListener('approvals-changed', updateBell);
window.addEventListener('hashchange', () => {
  if (session.token) navigate(location.hash.replace('#', '') || 'dashboard');
});
document.addEventListener('click', (event) => {
  if (!document.body.classList.contains('sidebar-open')) return;
  if (event.target.id === 'menu-toggle') return;
  if (document.getElementById('sidebar').contains(event.target)) return;
  document.body.classList.remove('sidebar-open');
});

if (session.token && session.user) {
  enterApp();
} else {
  showLogin();
}
