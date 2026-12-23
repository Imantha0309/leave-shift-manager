import { api } from '../api.js';
import { session } from '../session.js';
import { h } from '../ui.js';

function barRow(label, value, max, note, colorClass = '') {
  const percent = max ? Math.max(0, Math.min(100, Math.round((value / max) * 100))) : 0;
  return h('div', { class: 'bar-row' },
    h('span', {}, label),
    h('div', { class: 'bar' + colorClass }, h('span', { style: 'width:' + percent + '%' })),
    h('span', { class: 'muted' }, note));
}

export async function render(view) {
  const role = session.user.role;
  const [balances, mine, myShifts] = await Promise.all([
    api.get('/api/leave/balances'),
    api.get('/api/leave/mine'),
    api.get('/api/shifts/mine'),
  ]);

  const cards = [];

  cards.push(h('div', { class: 'card' },
    h('h2', {}, 'My leave'),
    ...balances.map((balance) => barRow(
      balance.type,
      balance.approved + balance.pending,
      balance.allowance || Math.max(1, balance.approved + balance.pending),
      balance.allowance == null ? balance.approved + ' approved' : (balance.approved + balance.pending) + ' of ' + balance.allowance + ' used'))));

  const statuses = ['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'];
  cards.push(h('div', { class: 'card' },
    h('h2', {}, 'My requests by status'),
    ...statuses.map((status) => {
      const count = mine.filter((request) => request.status === status).length;
      return barRow(status.replaceAll('_', ' '), count, Math.max(1, mine.length), count + ' request(s)');
    }),
    h('p', { class: 'muted small' }, mine.length + ' requests in total · ' + myShifts.length + ' shifts assigned')));

  let approvalsCard = null;
  if (role === 'MANAGER' || role === 'HR') {
    const [leave, swaps] = await Promise.all([
      api.get('/api/leave/approvals'),
      api.get('/api/shifts/swaps/approvals'),
    ]);
    approvalsCard = h('div', { class: 'card' },
      h('h2', {}, 'Waiting for me'),
      barRow('Leave requests', leave.length, Math.max(1, leave.length + swaps.length), leave.length + ' waiting'),
      barRow('Shift swaps', swaps.length, Math.max(1, leave.length + swaps.length), swaps.length + ' waiting', ' bar-amber'));
  }

  let orgCard = null;
  if (role === 'HR') {
    const [users, holidays] = await Promise.all([api.get('/api/users'), api.get('/api/holidays')]);
    const active = users.filter((user) => user.active).length;
    orgCard = h('div', { class: 'card' },
      h('h2', {}, 'Organisation'),
      barRow('Employees', users.filter((user) => user.role === 'EMPLOYEE').length, Math.max(1, users.length), users.filter((user) => user.role === 'EMPLOYEE').length + ' people'),
      barRow('Managers', users.filter((user) => user.role === 'MANAGER').length, Math.max(1, users.length), users.filter((user) => user.role === 'MANAGER').length + ' people', ' bar-amber'),
      barRow('HR', users.filter((user) => user.role === 'HR').length, Math.max(1, users.length), users.filter((user) => user.role === 'HR').length + ' people', ' bar-green'),
      h('p', { class: 'muted small' }, active + ' active of ' + users.length + ' people · ' + holidays.length + ' holidays configured'));
  }

  view.append(
    h('div', { class: 'section-head' }, h('h2', {}, 'Reports')),
    h('p', { class: 'muted' }, 'These reports only use the data your role can access through the API.'),
    ...cards,
    ...(approvalsCard ? [approvalsCard] : []),
    ...(orgCard ? [orgCard] : []));
}
