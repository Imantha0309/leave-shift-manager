const tokenKey = 'lsm-token';
const userKey = 'lsm-user';

const state = {
  token: sessionStorage.getItem(tokenKey),
  user: JSON.parse(sessionStorage.getItem(userKey) || 'null'),
};

const $ = (id) => document.getElementById(id);

function el(tag, text, className) {
  const node = document.createElement(tag);
  if (text != null) node.textContent = text;
  if (className) node.className = className;
  return node;
}

function row(...cells) {
  const tr = document.createElement('tr');
  for (const cell of cells) {
    if (cell instanceof Node) {
      tr.append(cell);
    } else {
      tr.append(el('td', cell == null ? '' : String(cell)));
    }
  }
  return tr;
}

function actions(...buttons) {
  const td = document.createElement('td');
  td.className = 'actions';
  buttons.forEach((b) => td.append(b));
  return td;
}

function button(label, className, onClick) {
  const b = el('button', label, className);
  b.type = 'button';
  b.addEventListener('click', onClick);
  return b;
}

function badge(status) {
  return el('span', status.replaceAll('_', ' '), 'badge ' + status.toLowerCase());
}

function setRows(tableId, rows) {
  const table = $(tableId);
  const tbody = table.querySelector('tbody');
  tbody.replaceChildren(...rows);
  if (rows.length === 0) {
    const tr = document.createElement('tr');
    const td = el('td', 'No requests.', 'muted');
    td.colSpan = table.querySelectorAll('thead th').length;
    tr.append(td);
    tbody.append(tr);
  }
}

function fillSelect(id, options, emptyLabel) {
  const select = $(id);
  const nodes = [];
  if (emptyLabel != null) {
    const none = el('option', emptyLabel);
    none.value = '';
    nodes.push(none);
  }
  for (const option of options) {
    const node = el('option', option.label);
    node.value = option.value;
    nodes.push(node);
  }
  select.replaceChildren(...nodes);
}

async function api(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (state.token) headers.Authorization = 'Bearer ' + state.token;
  const response = await fetch(path, { ...options, headers });
  if (response.status === 401 && state.token) {
    logout('Your session expired. Sign in again.');
    throw new Error('Your session expired. Sign in again.');
  }
  if (response.status === 204) return null;
  const text = await response.text();
  const data = text ? JSON.parse(text) : null;
  if (!response.ok) throw new Error((data && data.detail) || 'Request failed.');
  return data;
}

const get = (path) => api(path);
const post = (path, body) => api(path, { method: 'POST', body: body == null ? undefined : JSON.stringify(body) });
const put = (path, body) => api(path, { method: 'PUT', body: JSON.stringify(body) });
const del = (path) => api(path, { method: 'DELETE' });

function showScreen(name) {
  document.querySelectorAll('.screen').forEach((screen) => {
    screen.hidden = screen.id !== name + '-screen';
  });
  $('login-screen').hidden = name !== 'login';
  $('topbar').hidden = name === 'login';
  document.querySelectorAll('#nav button').forEach((b) => {
    b.classList.toggle('active', b.dataset.screen === name);
  });
  if (name === 'leave') loadLeave();
  if (name === 'shifts') loadShifts();
  if (name === 'approvals') loadApprovals();
  if (name === 'holidays') loadHolidays();
  if (name === 'people') loadPeople();
}

function applyRole() {
  const role = state.user ? state.user.role : '';
  document.querySelectorAll('#nav button').forEach((b) => {
    const roles = b.dataset.roles;
    b.hidden = roles ? !roles.split(' ').includes(role) : false;
  });
  $('whoami').textContent = state.user ? state.user.name + ' (' + role + ')' : '';
}

function logout(message) {
  state.token = null;
  state.user = null;
  sessionStorage.removeItem(tokenKey);
  sessionStorage.removeItem(userKey);
  showScreen('login');
  $('login-error').textContent = message || '';
}

$('login-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  $('login-error').textContent = '';
  try {
    const data = await api('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email: $('login-email').value.trim(), password: $('login-password').value }),
    });
    state.token = data.token;
    state.user = data.user;
    sessionStorage.setItem(tokenKey, data.token);
    sessionStorage.setItem(userKey, JSON.stringify(data.user));
    $('login-password').value = '';
    applyRole();
    showScreen('leave');
  } catch (error) {
    $('login-error').textContent = error.message;
  }
});

$('logout').addEventListener('click', () => logout());

document.querySelectorAll('#nav button').forEach((b) => {
  b.addEventListener('click', () => showScreen(b.dataset.screen));
});

/* Leave */

async function loadLeave() {
  $('leave-error').textContent = '';
  try {
    const balances = await get('/api/leave/balances');
    setRows('balance-table', balances.map((b) => row(
      b.type,
      b.allowance == null ? 'No limit' : b.allowance,
      b.approved,
      b.pending,
      b.available == null ? 'No limit' : b.available,
    )));

    const mine = await get('/api/leave/mine');
    const today = new Date().toISOString().slice(0, 10);
    setRows('my-leave-table', mine.map((r) => {
      const canCancel = r.status === 'PENDING' || (r.status === 'APPROVED' && r.startDate > today);
      return row(
        r.type,
        r.startDate,
        r.endDate,
        r.workingDays,
        badge(r.status),
        r.decisionComment || '',
        actions(...(canCancel ? [button('Cancel', 'secondary', () => cancelLeave(r.id))] : [])),
      );
    }));
  } catch (error) {
    $('leave-error').textContent = error.message;
  }
}

async function cancelLeave(id) {
  try {
    await post('/api/leave/' + id + '/cancel');
    loadLeave();
  } catch (error) {
    $('leave-error').textContent = error.message;
  }
}

['leave-start', 'leave-end', 'leave-type'].forEach((id) => $(id).addEventListener('change', previewWorkingDays));

async function previewWorkingDays() {
  const start = $('leave-start').value;
  const end = $('leave-end').value;
  if (!start || !end) {
    $('working-days').textContent = '';
    return;
  }
  try {
    const data = await get('/api/leave/preview?startDate=' + start + '&endDate=' + end);
    $('working-days').textContent = data.workingDays + ' working day(s)';
  } catch (error) {
    $('working-days').textContent = error.message;
  }
}

$('leave-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  $('leave-error').textContent = '';
  try {
    await post('/api/leave', {
      type: $('leave-type').value,
      startDate: $('leave-start').value,
      endDate: $('leave-end').value,
    });
    $('leave-start').value = '';
    $('leave-end').value = '';
    $('working-days').textContent = '';
    loadLeave();
  } catch (error) {
    $('leave-error').textContent = error.message;
  }
});

/* Shifts */

function shiftLabel(shift) {
  return shift.date + ' ' + shift.startTime + '-' + shift.endTime;
}

async function loadShifts() {
  $('swap-error').textContent = '';
  try {
    const mine = await get('/api/shifts/mine');
    setRows('my-shifts-table', mine.map((s) => row(s.date, s.startTime, s.endTime)));
    fillSelect('swap-mine', mine.map((s) => ({ value: s.id, label: shiftLabel(s) })));

    const team = await get('/api/shifts/team');
    fillSelect('swap-theirs', team.map((s) => ({ value: s.id, label: shiftLabel(s) + ' (' + s.ownerName + ')' })));

    const swaps = await get('/api/shifts/swaps/mine');
    const me = state.user.id;
    setRows('my-swaps-table', swaps.map((s) => {
      const buttons = [];
      if (s.status === 'AWAITING_COLLEAGUE' && s.colleagueId === me) {
        buttons.push(button('Accept', 'primary', () => swapAction(s.id, 'accept')));
        buttons.push(button('Decline', 'secondary', () => swapAction(s.id, 'decline')));
      }
      if (s.requesterId === me && (s.status === 'AWAITING_COLLEAGUE' || s.status === 'PENDING')) {
        buttons.push(button('Cancel', 'secondary', () => swapAction(s.id, 'cancel')));
      }
      return row(
        s.requesterName + ': ' + shiftLabel(s.requesterShift),
        s.colleagueName + ': ' + shiftLabel(s.colleagueShift),
        badge(s.status),
        s.decisionComment || '',
        actions(...buttons),
      );
    }));
  } catch (error) {
    $('swap-error').textContent = error.message;
  }
}

async function swapAction(id, action) {
  try {
    await post('/api/shifts/swaps/' + id + '/' + action);
    loadShifts();
  } catch (error) {
    $('swap-error').textContent = error.message;
  }
}

$('swap-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  $('swap-error').textContent = '';
  try {
    await post('/api/shifts/swaps', {
      requesterShiftId: Number($('swap-mine').value),
      colleagueShiftId: Number($('swap-theirs').value),
    });
    loadShifts();
  } catch (error) {
    $('swap-error').textContent = error.message;
  }
});

/* Approvals */

async function loadApprovals() {
  $('approvals-error').textContent = '';
  try {
    const leave = await get('/api/leave/approvals');
    setRows('approval-leave-table', leave.map((r) => row(
      r.employeeName,
      r.type,
      r.startDate,
      r.endDate,
      r.workingDays,
      actions(
        button('Approve', 'primary', () => decideLeave(r.id, 'approve')),
        button('Reject', 'danger', () => decideLeave(r.id, 'reject')),
      ),
    )));

    const swaps = await get('/api/shifts/swaps/approvals');
    setRows('approval-swap-table', swaps.map((s) => row(
      s.requesterName,
      s.colleagueName,
      shiftLabel(s.requesterShift),
      shiftLabel(s.colleagueShift),
      actions(
        button('Approve', 'primary', () => decideSwap(s.id, 'approve')),
        button('Reject', 'danger', () => decideSwap(s.id, 'reject')),
      ),
    )));
  } catch (error) {
    $('approvals-error').textContent = error.message;
  }
}

async function decideLeave(id, action) {
  try {
    if (action === 'reject') {
      const comment = window.prompt('Comment for the rejection');
      if (!comment) return;
      await post('/api/leave/' + id + '/reject', { comment });
    } else {
      await post('/api/leave/' + id + '/approve');
    }
    loadApprovals();
  } catch (error) {
    $('approvals-error').textContent = error.message;
  }
}

async function decideSwap(id, action) {
  try {
    if (action === 'reject') {
      const comment = window.prompt('Comment for the rejection');
      if (!comment) return;
      await post('/api/shifts/swaps/' + id + '/reject', { comment });
    } else {
      await post('/api/shifts/swaps/' + id + '/approve');
    }
    loadApprovals();
  } catch (error) {
    $('approvals-error').textContent = error.message;
  }
}

/* Holidays */

async function loadHolidays() {
  $('holiday-error').textContent = '';
  try {
    const list = await get('/api/holidays');
    setRows('holiday-table', list.map((h) => row(
      h.date,
      h.name,
      actions(button('Delete', 'danger', () => deleteHoliday(h.id))),
    )));
  } catch (error) {
    $('holiday-error').textContent = error.message;
  }
}

async function deleteHoliday(id) {
  try {
    await del('/api/holidays/' + id);
    loadHolidays();
  } catch (error) {
    $('holiday-error').textContent = error.message;
  }
}

$('holiday-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  $('holiday-error').textContent = '';
  try {
    await post('/api/holidays', { date: $('holiday-date').value, name: $('holiday-name').value });
    $('holiday-date').value = '';
    $('holiday-name').value = '';
    loadHolidays();
  } catch (error) {
    $('holiday-error').textContent = error.message;
  }
});

/* People */

async function loadPeople() {
  $('people-error').textContent = '';
  try {
    const list = await get('/api/users');
    fillSelect('person-manager', list.map((u) => ({ value: u.id, label: u.name + ' (' + u.role + ')' })), 'None');
    setRows('people-table', list.map((u) => row(
      u.name,
      u.email,
      u.role,
      u.managerName || '',
      u.annualAllowance,
      u.sickAllowance,
      u.active ? 'Yes' : 'No',
      actions(button(u.active ? 'Deactivate' : 'Activate', 'secondary', () => toggleActive(u))),
    )));
  } catch (error) {
    $('people-error').textContent = error.message;
  }
}

async function toggleActive(user) {
  try {
    await put('/api/users/' + user.id, { active: !user.active });
    loadPeople();
  } catch (error) {
    $('people-error').textContent = error.message;
  }
}

$('people-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  $('people-error').textContent = '';
  try {
    const managerId = $('person-manager').value;
    await post('/api/users', {
      name: $('person-name').value,
      email: $('person-email').value,
      password: $('person-password').value,
      role: $('person-role').value,
      managerId: managerId ? Number(managerId) : null,
      annualAllowance: Number($('person-annual').value),
      sickAllowance: Number($('person-sick').value),
    });
    event.target.reset();
    loadPeople();
  } catch (error) {
    $('people-error').textContent = error.message;
  }
});

/* Start */

if (state.token && state.user) {
  applyRole();
  showScreen('leave');
} else {
  showScreen('login');
}
