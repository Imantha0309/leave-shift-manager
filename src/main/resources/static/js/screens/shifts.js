import { api } from '../api.js';
import { session } from '../session.js';
import { h, field, toast, openModal, statusBadge, skeletonRows, renderRows, swapTimeline, detailList } from '../ui.js';
import { icon } from '../icons.js';

export async function render(view) {
  const role = session.user.role;
  const state = { mine: [], team: [], swaps: [], users: [] };

  const myBody = h('tbody');
  const teamBody = h('tbody');
  const swapBody = h('tbody');
  const mineSelect = h('select', {});
  const theirsSelect = h('select', {});
  const swapError = h('p', { class: 'form-error' });

  const swapButton = h('button', { class: 'btn btn-primary', type: 'submit' }, icon('arrow-left-right', 16), 'Propose swap');

  view.append(
    h('div', { class: 'section-head' }, h('h2', {}, 'Shifts')),
    h('div', { class: 'panel-grid' },
      h('div', { class: 'card' },
        h('h2', {}, 'My shifts'),
        h('div', { class: 'table-wrap' },
          h('table', {},
            h('thead', {}, h('tr', {}, h('th', {}, 'Date'), h('th', {}, 'Start'), h('th', {}, 'End'))),
            myBody))),
      h('div', { class: 'card' },
        h('h2', {}, 'Team shifts'),
        h('div', { class: 'table-wrap' },
          h('table', {},
            h('thead', {}, h('tr', {}, h('th', {}, 'Colleague'), h('th', {}, 'Date'), h('th', {}, 'Start'), h('th', {}, 'End'))),
            teamBody)))),
    h('div', { class: 'card' },
      h('h2', {}, 'Propose a swap'),
      h('form', { id: 'swap-form' },
        h('div', { class: 'form-row' }, field('My shift', mineSelect), field('Colleague\'s shift', theirsSelect)),
        swapError,
        h('div', { class: 'form-actions' }, swapButton))),
    h('div', { class: 'card' },
      h('h2', {}, 'My swaps'),
      h('div', { class: 'table-wrap' },
        h('table', {},
          h('thead', {}, h('tr', {}, h('th', {}, 'Offered'), h('th', {}, 'Wanted'), h('th', {}, 'Status'), h('th', {}, 'Comment'), h('th', {}, ''))),
          swapBody))));

  skeletonRows(myBody, 3, 3);
  skeletonRows(teamBody, 4, 3);
  skeletonRows(swapBody, 5, 3);

  async function load() {
    const [mine, team, swaps] = await Promise.all([
      api.get('/api/shifts/mine'),
      api.get('/api/shifts/team'),
      api.get('/api/shifts/swaps/mine'),
    ]);
    state.mine = mine;
    state.team = team;
    state.swaps = swaps;
    if (role === 'HR' && state.users.length === 0) state.users = await api.get('/api/users');
    renderAll();
  }

  function shiftLabel(shift) {
    return shift.date + ' ' + shift.startTime.slice(0, 5) + '-' + shift.endTime.slice(0, 5);
  }

  function renderAll() {
    renderRows(myBody, state.mine.map((shift) =>
      h('tr', {}, h('td', {}, shift.date), h('td', {}, shift.startTime.slice(0, 5)), h('td', {}, shift.endTime.slice(0, 5)))), 3);

    renderRows(teamBody, state.team.map((shift) =>
      h('tr', {}, h('td', {}, shift.ownerName), h('td', {}, shift.date),
        h('td', {}, shift.startTime.slice(0, 5)), h('td', {}, shift.endTime.slice(0, 5)))), 4);

    mineSelect.replaceChildren(...state.mine.map((shift) => h('option', { value: shift.id }, shiftLabel(shift))));
    theirsSelect.replaceChildren(...state.team.map((shift) => h('option', { value: shift.id }, shiftLabel(shift) + ' (' + shift.ownerName + ')')));

    const me = session.user.id;
    renderRows(swapBody, state.swaps.map((swap) => {
      const buttons = [];
      if (swap.status === 'AWAITING_COLLEAGUE' && swap.colleagueId === me) {
        buttons.push(h('button', { class: 'btn btn-sm btn-primary', type: 'button', onClick: () => act(swap.id, 'accept') }, 'Accept'));
        buttons.push(h('button', { class: 'btn btn-sm', type: 'button', onClick: () => act(swap.id, 'decline') }, 'Decline'));
      }
      if (swap.requesterId === me && (swap.status === 'AWAITING_COLLEAGUE' || swap.status === 'PENDING')) {
        buttons.push(h('button', { class: 'btn btn-sm btn-danger', type: 'button', onClick: () => act(swap.id, 'cancel') }, 'Cancel'));
      }
      return h('tr', {},
        h('td', {}, swap.requesterName + ': ' + shiftLabel(swap.requesterShift)),
        h('td', {}, swap.colleagueName + ': ' + shiftLabel(swap.colleagueShift)),
        h('td', {}, statusBadge(swap.status)),
        h('td', { class: 'muted' }, swap.decisionComment || ''),
        h('td', { class: 'actions' },
          h('button', { class: 'btn btn-sm', type: 'button', onClick: () => showSwap(swap) }, 'Details'),
          ...buttons));
    }), 5);
  }

  function showSwap(swap) {
    openModal({
      title: 'Shift swap',
      content: [
        detailList([
          ['Requester', swap.requesterName],
          ['Colleague', swap.colleagueName],
          ['Offered', shiftLabel(swap.requesterShift)],
          ['Wanted', shiftLabel(swap.colleagueShift)],
          ['Status', swap.status],
          ['Comment', swap.decisionComment],
        ]),
        swapTimeline(swap),
      ],
    });
  }

  async function act(id, action) {
    try {
      await api.post('/api/shifts/swaps/' + id + '/' + action);
      toast('Swap ' + { accept: 'accepted', decline: 'declined', cancel: 'cancelled' }[action] + '.', 'success');
      await load();
    } catch (error) {
      toast(error.message, 'error');
    }
  }

  document.getElementById('swap-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    swapError.textContent = '';
    if (!mineSelect.value || !theirsSelect.value) {
      swapError.textContent = 'Pick one of your shifts and a colleague shift.';
      return;
    }
    swapButton.disabled = true;
    try {
      await api.post('/api/shifts/swaps', {
        requesterShiftId: Number(mineSelect.value),
        colleagueShiftId: Number(theirsSelect.value),
      });
      toast('Swap proposed.', 'success');
      await load();
    } catch (error) {
      swapError.textContent = error.message;
    } finally {
      swapButton.disabled = false;
    }
  });

  if (role === 'HR') {
    const owner = h('select', {});
    const date = h('input', { type: 'date', required: true });
    const start = h('input', { type: 'time', required: true });
    const end = h('input', { type: 'time', required: true });
    const error = h('p', { class: 'form-error' });
    const submit = h('button', { class: 'btn btn-primary', type: 'submit' }, icon('plus', 16), 'Add shift');
    const form = h('form', {},
      h('div', { class: 'form-row' }, field('Owner', owner), field('Date', date), field('Start', start), field('End', end)),
      error,
      h('div', { class: 'form-actions' }, submit));
    view.append(h('div', { class: 'card' }, h('h2', {}, 'Add shift (HR)'), form));

    await load();
    owner.replaceChildren(...state.users.map((user) => h('option', { value: user.id }, user.name + ' (' + user.role + ')')));

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      error.textContent = '';
      try {
        await api.post('/api/shifts', { ownerId: Number(owner.value), date: date.value, startTime: start.value, endTime: end.value });
        toast('Shift added.', 'success');
        date.value = '';
        await load();
      } catch (addError) {
        error.textContent = addError.message;
      }
    });
  } else {
    await load();
  }
}
