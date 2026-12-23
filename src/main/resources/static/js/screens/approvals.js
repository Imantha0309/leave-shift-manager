import { api } from '../api.js';
import { h, field, toast, openModal, statusBadge, skeletonRows, renderRows, leaveTimeline, swapTimeline, detailList } from '../ui.js';

export async function render(view) {
  const state = { tab: 'leave', leave: [], swaps: [] };

  const tabs = h('div', { class: 'tabs' });
  const content = h('div', {});

  view.append(h('div', { class: 'section-head' }, h('h2', {}, 'Approvals')), tabs, content);

  function renderTabs() {
    tabs.replaceChildren(
      h('button', { class: 'tab' + (state.tab === 'leave' ? ' active' : ''), type: 'button',
        onClick: () => { state.tab = 'leave'; renderTabs(); renderContent(); } },
        'Leave', h('span', { class: 'count' }, state.leave.length)),
      h('button', { class: 'tab' + (state.tab === 'swaps' ? ' active' : ''), type: 'button',
        onClick: () => { state.tab = 'swaps'; renderTabs(); renderContent(); } },
        'Shift swaps', h('span', { class: 'count' }, state.swaps.length)));
  }

  function renderContent() {
    content.replaceChildren(state.tab === 'leave' ? leaveTable() : swapTable());
  }

  function leaveTable() {
    const tbody = h('tbody');
    renderRows(tbody, state.leave.map((request) =>
      h('tr', {},
        h('td', {}, request.employeeName),
        h('td', {}, request.type),
        h('td', {}, request.startDate),
        h('td', {}, request.endDate),
        h('td', {}, request.workingDays),
        h('td', { class: 'actions' },
          h('button', { class: 'btn btn-sm', type: 'button', onClick: () => details(request) }, 'Details'),
          h('button', { class: 'btn btn-sm btn-primary', type: 'button', onClick: () => approveLeave(request) }, 'Approve'),
          h('button', { class: 'btn btn-sm btn-danger', type: 'button', onClick: () => rejectLeave(request) }, 'Reject')))), 6,
      'Nothing waiting for approval.');
    return h('div', { class: 'card' },
      h('div', { class: 'table-wrap' },
        h('table', {},
          h('thead', {}, h('tr', {},
            h('th', {}, 'Employee'), h('th', {}, 'Type'), h('th', {}, 'From'), h('th', {}, 'To'), h('th', {}, 'Days'), h('th', {}, ''))),
          tbody)));
  }

  function swapTable() {
    const tbody = h('tbody');
    renderRows(tbody, state.swaps.map((swap) =>
      h('tr', {},
        h('td', {}, swap.requesterName),
        h('td', {}, swap.colleagueName),
        h('td', {}, swap.requesterShift.date + ' ' + swap.requesterShift.startTime.slice(0, 5)),
        h('td', {}, swap.colleagueShift.date + ' ' + swap.colleagueShift.startTime.slice(0, 5)),
        h('td', { class: 'actions' },
          h('button', { class: 'btn btn-sm', type: 'button', onClick: () => details(swap, true) }, 'Details'),
          h('button', { class: 'btn btn-sm btn-primary', type: 'button', onClick: () => approveSwap(swap) }, 'Approve'),
          h('button', { class: 'btn btn-sm btn-danger', type: 'button', onClick: () => rejectSwap(swap) }, 'Reject')))), 5,
      'Nothing waiting for approval.');
    return h('div', { class: 'card' },
      h('div', { class: 'table-wrap' },
        h('table', {},
          h('thead', {}, h('tr', {},
            h('th', {}, 'Requester'), h('th', {}, 'Colleague'), h('th', {}, 'Offered'), h('th', {}, 'Wanted'), h('th', {}, ''))),
          tbody)));
  }

  function details(request, isSwap = false) {
    if (isSwap) {
      openModal({
        title: 'Shift swap',
        content: [
          detailList([
            ['Requester', request.requesterName],
            ['Colleague', request.colleagueName],
            ['Offered', request.requesterShift.date + ' ' + request.requesterShift.startTime.slice(0, 5)],
            ['Wanted', request.colleagueShift.date + ' ' + request.colleagueShift.startTime.slice(0, 5)],
            ['Status', request.status],
          ]),
          swapTimeline(request),
        ],
      });
    } else {
      openModal({
        title: 'Leave request',
        content: [
          detailList([
            ['Employee', request.employeeName],
            ['Type', request.type],
            ['Dates', request.startDate + ' to ' + request.endDate],
            ['Working days', request.workingDays],
            ['Status', request.status],
          ]),
          leaveTimeline(request),
        ],
      });
    }
  }

  async function approveLeave(request) {
    try {
      await api.post('/api/leave/' + request.id + '/approve');
      toast('Leave approved.', 'success');
      await load();
    } catch (error) {
      toast(error.message, 'error');
    }
  }

  function rejectLeave(request) {
    rejectDialog({
      title: 'Reject leave request',
      detail: request.employeeName + ' - ' + request.type + ' ' + request.startDate + ' to ' + request.endDate,
      submit: (comment) => api.post('/api/leave/' + request.id + '/reject', { comment }),
    });
  }

  async function approveSwap(swap) {
    try {
      await api.post('/api/shifts/swaps/' + swap.id + '/approve');
      toast('Swap approved.', 'success');
      await load();
    } catch (error) {
      toast(error.message, 'error');
    }
  }

  function rejectSwap(swap) {
    rejectDialog({
      title: 'Reject shift swap',
      detail: swap.requesterName + ' and ' + swap.colleagueName,
      submit: (comment) => api.post('/api/shifts/swaps/' + swap.id + '/reject', { comment }),
    });
  }

  function rejectDialog({ title, detail, submit }) {
    const comment = h('textarea', { rows: 3, required: true, placeholder: 'Why is it rejected?' });
    const error = h('p', { class: 'form-error' });
    const confirm = h('button', { class: 'btn btn-danger', type: 'submit' }, 'Reject');
    const form = h('form', {}, h('p', { class: 'muted' }, detail), field('Comment', comment), error,
      h('div', { class: 'form-actions' }, confirm));
    const { close } = openModal({ title, content: form });
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      error.textContent = '';
      if (!comment.value.trim()) {
        error.textContent = 'A comment is required.';
        return;
      }
      confirm.disabled = true;
      try {
        await submit(comment.value.trim());
        close();
        toast('Request rejected.', 'success');
        await load();
      } catch (rejectError) {
        error.textContent = rejectError.message;
      } finally {
        confirm.disabled = false;
      }
    });
  }

  async function load() {
    const [leave, swaps] = await Promise.all([
      api.get('/api/leave/approvals'),
      api.get('/api/shifts/swaps/approvals'),
    ]);
    state.leave = leave;
    state.swaps = swaps;
    renderTabs();
    renderContent();
    window.dispatchEvent(new Event('approvals-changed'));
  }

  tabs.replaceChildren(h('span', { class: 'skeleton' }));
  await load();
}
