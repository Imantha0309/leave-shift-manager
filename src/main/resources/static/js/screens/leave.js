import { api } from '../api.js';
import {
  h, field, toast, openModal, confirmDialog, statusBadge, skeletonRows,
  renderRows, renderPagination, leaveTimeline, detailList,
} from '../ui.js';
import { icon } from '../icons.js';

const PAGE_SIZE = 8;

export async function render(view) {
  const state = { search: '', type: 'ALL', status: 'ALL', page: 1, balances: [], mine: [] };

  const balanceCards = h('div', { class: 'stats-grid' },
    ...Array.from({ length: 3 }, () => h('div', { class: 'stat-card' }, h('span', { class: 'skeleton skeleton-card' }))));
  const requestButton = h('button', { class: 'btn btn-primary', type: 'button' }, icon('plus', 16), 'Request leave');
  const searchInput = h('input', { type: 'search', placeholder: 'Search requests' });
  const typeSelect = h('select', {},
    h('option', { value: 'ALL' }, 'All types'),
    h('option', { value: 'ANNUAL' }, 'Annual'),
    h('option', { value: 'SICK' }, 'Sick'),
    h('option', { value: 'UNPAID' }, 'Unpaid'));
  const statusSelect = h('select', {},
    h('option', { value: 'ALL' }, 'All statuses'),
    ...['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'].map((status) => h('option', { value: status }, status)));
  const tbody = h('tbody');
  const pagination = h('div', { class: 'pagination' });

  view.append(
    h('div', { class: 'section-head' }, h('h2', {}, 'Leave'), h('span', { class: 'spacer' }), requestButton),
    balanceCards,
    h('div', { class: 'card' },
      h('div', { class: 'toolbar' },
        h('div', { class: 'search' }, icon('search', 16), searchInput),
        typeSelect,
        statusSelect),
      h('div', { class: 'table-wrap' },
        h('table', {},
          h('thead', {}, h('tr', {},
            h('th', {}, 'Type'), h('th', {}, 'From'), h('th', {}, 'To'), h('th', {}, 'Days'),
            h('th', {}, 'Status'), h('th', {}, 'Comment'), h('th', {}, ''))),
          tbody)),
      pagination));

  skeletonRows(tbody, 7);

  async function load() {
    const [balances, mine] = await Promise.all([api.get('/api/leave/balances'), api.get('/api/leave/mine')]);
    state.balances = balances;
    state.mine = mine;
    renderBalances();
    renderTable();
  }

  function renderBalances() {
    balanceCards.replaceChildren(...state.balances.map((balance) => {
      const available = balance.available;
      const percent = balance.allowance ? Math.max(0, Math.min(100, Math.round(((available ?? 0) / balance.allowance) * 100))) : 100;
      const barClass = balance.type === 'ANNUAL' ? '' : balance.type === 'SICK' ? ' bar-amber' : ' bar-green';
      return h('div', { class: 'stat-card' },
        h('span', { class: 'stat-icon' }, icon(balance.type === 'ANNUAL' ? 'calendar-days' : balance.type === 'SICK' ? 'clock' : 'inbox', 18)),
        h('span', { class: 'stat-body' },
          h('span', { class: 'stat-label' }, balance.type.toLowerCase()),
          h('span', { class: 'stat-value' }, available == null ? 'No limit' : available),
          h('span', { class: 'stat-note' }, balance.allowance == null
            ? 'unlimited · ' + balance.pending + ' pending'
            : available + ' of ' + balance.allowance + ' left · ' + balance.pending + ' pending'),
          h('div', { class: 'bar' + barClass }, h('span', { style: 'width:' + percent + '%' }))));
    }));
  }

  function filtered() {
    const term = state.search.trim().toLowerCase();
    return state.mine.filter((request) => {
      if (state.type !== 'ALL' && request.type !== state.type) return false;
      if (state.status !== 'ALL' && request.status !== state.status) return false;
      if (!term) return true;
      return [request.type, request.status, request.startDate, request.endDate,
        request.decisionComment || '', request.workingDays].join(' ').toLowerCase().includes(term);
    });
  }

  function renderTable() {
    const rows = filtered();
    const pages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE));
    state.page = Math.min(state.page, pages);
    const slice = rows.slice((state.page - 1) * PAGE_SIZE, state.page * PAGE_SIZE);
    const today = new Date().toISOString().slice(0, 10);

    renderRows(tbody, slice.map((request) => {
      const canCancel = request.status === 'PENDING'
        || (request.status === 'APPROVED' && request.startDate > today);
      return h('tr', {},
        h('td', {}, request.type),
        h('td', {}, request.startDate),
        h('td', {}, request.endDate),
        h('td', {}, request.workingDays),
        h('td', {}, statusBadge(request.status)),
        h('td', { class: 'muted' }, request.decisionComment || ''),
        h('td', { class: 'actions' },
          h('button', { class: 'btn btn-sm', type: 'button', onClick: () => showDetails(request) }, 'Details'),
          canCancel
            ? h('button', { class: 'btn btn-sm btn-danger', type: 'button', onClick: () => cancel(request) }, 'Cancel')
            : null));
    }), 7);

    renderPagination(pagination, {
      page: state.page,
      pageSize: PAGE_SIZE,
      total: rows.length,
      onChange: (page) => { state.page = page; renderTable(); },
    });
  }

  function showDetails(request) {
    openModal({
      title: 'Leave request',
      content: [
        detailList([
          ['Type', request.type],
          ['Dates', request.startDate + ' to ' + request.endDate],
          ['Working days', request.workingDays],
          ['Status', request.status],
          ['Comment', request.decisionComment],
        ]),
        leaveTimeline(request),
      ],
    });
  }

  async function cancel(request) {
    const confirmed = await confirmDialog({
      title: 'Cancel request?',
      message: 'The ' + request.type + ' leave from ' + request.startDate + ' to ' + request.endDate + ' will be cancelled.',
      confirmLabel: 'Cancel request',
      danger: true,
    });
    if (!confirmed) return;
    try {
      await api.post('/api/leave/' + request.id + '/cancel');
      toast('Request cancelled.', 'success');
      await load();
    } catch (error) {
      toast(error.message, 'error');
    }
  }

  function openRequestForm() {
    const type = h('select', {},
      h('option', { value: 'ANNUAL' }, 'Annual'),
      h('option', { value: 'SICK' }, 'Sick'),
      h('option', { value: 'UNPAID' }, 'Unpaid'));
    const start = h('input', { type: 'date', required: true });
    const end = h('input', { type: 'date', required: true });
    const preview = h('span', { class: 'chip' }, 'Pick dates');
    const error = h('p', { class: 'form-error' });
    const submit = h('button', { class: 'btn btn-primary', type: 'submit' }, 'Request leave');

    async function previewDays() {
      if (!start.value || !end.value) {
        preview.textContent = 'Pick dates';
        return;
      }
      try {
        const data = await api.get('/api/leave/preview?startDate=' + start.value + '&endDate=' + end.value);
        preview.textContent = data.workingDays + ' working day(s)';
      } catch (previewError) {
        preview.textContent = previewError.message;
      }
    }
    start.addEventListener('change', previewDays);
    end.addEventListener('change', previewDays);
    type.addEventListener('change', previewDays);

    const form = h('form', {},
      field('Type', type),
      h('div', { class: 'form-row' }, field('Start date', start), field('End date', end)),
      h('p', {}, preview),
      error,
      h('div', { class: 'form-actions' }, submit));

    const { close } = openModal({ title: 'Request leave', content: form });

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      error.textContent = '';
      submit.disabled = true;
      try {
        await api.post('/api/leave', { type: type.value, startDate: start.value, endDate: end.value });
        close();
        toast('Leave request sent.', 'success');
        await load();
      } catch (submitError) {
        error.textContent = submitError.message;
      } finally {
        submit.disabled = false;
      }
    });
  }

  requestButton.addEventListener('click', openRequestForm);
  searchInput.addEventListener('input', () => { state.search = searchInput.value; state.page = 1; renderTable(); });
  typeSelect.addEventListener('change', () => { state.type = typeSelect.value; state.page = 1; renderTable(); });
  statusSelect.addEventListener('change', () => { state.status = statusSelect.value; state.page = 1; renderTable(); });

  await load();
}
