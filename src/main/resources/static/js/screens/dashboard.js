import { api } from '../api.js';
import { session } from '../session.js';
import { h, statusBadge, renderRows } from '../ui.js';
import { icon } from '../icons.js';
import { navigate } from '../router.js';

function statCard(iconName, label, value, note) {
  return h('div', { class: 'stat-card' },
    h('span', { class: 'stat-icon' }, icon(iconName, 18)),
    h('span', { class: 'stat-body' },
      h('span', { class: 'stat-label' }, label),
      h('span', { class: 'stat-value' }, value),
      h('span', { class: 'stat-note' }, note)));
}

function skeletonCard() {
  return h('div', { class: 'stat-card' }, h('span', { class: 'skeleton skeleton-card' }));
}

export async function render(view) {
  const role = session.user.role;
  const stats = h('div', { class: 'stats-grid' }, ...Array.from({ length: 4 }, skeletonCard));
  const approvalsCard = h('div', { class: 'card' }, h('h2', {}, 'Pending approvals'), h('span', { class: 'skeleton' }));
  const recentCard = h('div', { class: 'card' }, h('h2', {}, 'My recent requests'), h('span', { class: 'skeleton' }));
  const shiftsCard = h('div', { class: 'card' }, h('h2', {}, 'Upcoming shifts'), h('span', { class: 'skeleton' }));
  const hrCard = h('div', { class: 'card' }, h('h2', {}, 'Organisation'), h('span', { class: 'skeleton' }));

  view.append(stats,
    ...(role === 'MANAGER' || role === 'HR' ? [approvalsCard] : []),
    ...(role === 'HR' ? [hrCard] : []),
    h('div', { class: 'panel-grid' }, recentCard, shiftsCard));

  const [balances, mine, myShifts, mySwaps] = await Promise.all([
    api.get('/api/leave/balances'),
    api.get('/api/leave/mine'),
    api.get('/api/shifts/mine'),
    api.get('/api/shifts/swaps/mine'),
  ]);

  let leaveApprovals = [];
  let swapApprovals = [];
  if (role === 'MANAGER' || role === 'HR') {
    [leaveApprovals, swapApprovals] = await Promise.all([
      api.get('/api/leave/approvals'),
      api.get('/api/shifts/swaps/approvals'),
    ]);
  }

  let users = [];
  let holidays = [];
  if (role === 'HR') {
    [users, holidays] = await Promise.all([api.get('/api/users'), api.get('/api/holidays')]);
  }

  const annual = balances.find((balance) => balance.type === 'ANNUAL');
  const sick = balances.find((balance) => balance.type === 'SICK');
  const pendingMine = mine.filter((request) => request.status === 'PENDING').length;
  const openSwaps = mySwaps.filter((swap) => swap.status === 'AWAITING_COLLEAGUE' || swap.status === 'PENDING').length;

  stats.replaceChildren(
    statCard('calendar-days', 'Annual leave', annual.available == null ? 'No limit' : annual.available, 'of ' + annual.allowance + ' days left'),
    statCard('clock', 'Sick leave', sick.available == null ? 'No limit' : sick.available, 'of ' + sick.allowance + ' days left'),
    statCard('inbox', 'My pending', pendingMine, 'requests waiting'),
    role === 'MANAGER' || role === 'HR'
      ? statCard('check', 'Approvals', leaveApprovals.length + swapApprovals.length, 'waiting for you')
      : statCard('arrow-left-right', 'Open swaps', openSwaps, 'in progress'));

  if (role === 'MANAGER' || role === 'HR') {
    approvalsCard.replaceChildren(
      h('div', { class: 'section-head' },
        h('h2', {}, 'Pending approvals'),
        h('span', { class: 'spacer' }),
        h('button', { class: 'btn btn-sm', type: 'button', onClick: () => navigate('approvals') }, 'Review all')),
      ...(leaveApprovals.length + swapApprovals.length === 0
        ? [h('p', { class: 'muted' }, 'Nothing is waiting for you.')]
        : [
            ...leaveApprovals.slice(0, 3).map((request) =>
              h('p', {}, request.employeeName + ' - ' + request.type + ' ' + request.startDate + ' to ' + request.endDate + ' ', statusBadge('PENDING'))),
            ...swapApprovals.slice(0, 3).map((swap) =>
              h('p', {}, 'Shift swap: ' + swap.requesterName + ' and ' + swap.colleagueName + ' ', statusBadge('PENDING'))),
          ]));
  }

  const recentBody = h('tbody');
  recentCard.replaceChildren(
    h('div', { class: 'section-head' },
      h('h2', {}, 'My recent requests'),
      h('span', { class: 'spacer' }),
      h('button', { class: 'btn btn-sm', type: 'button', onClick: () => navigate('leave') }, 'Open leave')),
    h('div', { class: 'table-wrap' },
      h('table', {},
        h('thead', {}, h('tr', {}, h('th', {}, 'Type'), h('th', {}, 'Dates'), h('th', {}, 'Status'))),
        recentBody)));
  renderRows(recentBody, mine.slice(0, 5).map((request) =>
    h('tr', {},
      h('td', {}, request.type),
      h('td', {}, request.startDate + ' - ' + request.endDate),
      h('td', {}, statusBadge(request.status)))), 3);

  const today = new Date().toISOString().slice(0, 10);
  const upcoming = myShifts.filter((shift) => shift.date >= today).slice(0, 5);
  shiftsCard.replaceChildren(
    h('div', { class: 'section-head' },
      h('h2', {}, 'Upcoming shifts'),
      h('span', { class: 'spacer' }),
      h('button', { class: 'btn btn-sm', type: 'button', onClick: () => navigate('shifts') }, 'Open shifts')),
    upcoming.length === 0
      ? h('p', { class: 'muted' }, 'No upcoming shifts.')
      : h('ul', { class: 'plain-list' }, ...upcoming.map((shift) =>
          h('li', {}, shift.date + ' · ' + shift.startTime.slice(0, 5) + ' - ' + shift.endTime.slice(0, 5)))));

  if (role === 'HR') {
    const byRole = ['HR', 'MANAGER', 'EMPLOYEE'].map((roleName) =>
      h('div', { class: 'bar-row' },
        h('span', {}, roleName),
        h('div', { class: 'bar' }, h('span', { style: 'width:' + Math.round((users.filter((user) => user.role === roleName).length / Math.max(1, users.length)) * 100) + '%' })),
        h('span', { class: 'muted' }, users.filter((user) => user.role === roleName).length + ' people')));
    hrCard.replaceChildren(
      h('div', { class: 'section-head' },
        h('h2', {}, 'Organisation'),
        h('span', { class: 'spacer' }),
        h('button', { class: 'btn btn-sm', type: 'button', onClick: () => navigate('people') }, 'Open people')),
      ...byRole,
      h('p', { class: 'muted small' }, users.length + ' people · ' + holidays.length + ' holidays configured'));
  }
}
