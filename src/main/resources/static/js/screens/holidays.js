import { api } from '../api.js';
import { h, field, toast, confirmDialog, skeletonRows, renderRows } from '../ui.js';
import { icon } from '../icons.js';

export async function render(view) {
  const state = { holidays: [], search: '' };

  const dateInput = h('input', { type: 'date', required: true });
  const nameInput = h('input', { type: 'text', required: true, placeholder: 'e.g. New Year' });
  const addError = h('p', { class: 'form-error' });
  const addButton = h('button', { class: 'btn btn-primary', type: 'submit' }, icon('plus', 16), 'Add holiday');
  const searchInput = h('input', { type: 'search', placeholder: 'Search holidays' });
  const tbody = h('tbody');

  const form = h('form', {},
    h('div', { class: 'form-row' }, field('Date', dateInput), field('Name', nameInput)),
    addError,
    h('div', { class: 'form-actions' }, addButton));

  view.append(
    h('div', { class: 'section-head' }, h('h2', {}, 'Holidays')),
    h('div', { class: 'card' }, h('h2', {}, 'Add holiday'), form),
    h('div', { class: 'card' },
      h('div', { class: 'toolbar' }, h('div', { class: 'search' }, icon('search', 16), searchInput)),
      h('div', { class: 'table-wrap' },
        h('table', {},
          h('thead', {}, h('tr', {}, h('th', {}, 'Date'), h('th', {}, 'Name'), h('th', {}, ''))),
          tbody))));

  skeletonRows(tbody, 3, 4);

  function filtered() {
    const term = state.search.trim().toLowerCase();
    return state.holidays.filter((holiday) =>
      !term || (holiday.date + ' ' + holiday.name).toLowerCase().includes(term));
  }

  function renderTable() {
    renderRows(tbody, filtered().map((holiday) =>
      h('tr', {},
        h('td', {}, holiday.date),
        h('td', {}, holiday.name),
        h('td', { class: 'actions' },
          h('button', { class: 'btn btn-sm btn-danger', type: 'button', onClick: () => remove(holiday) },
            icon('trash-2', 14), 'Delete')))), 3, 'No holidays.');
  }

  async function load() {
    state.holidays = await api.get('/api/holidays');
    renderTable();
  }

  async function remove(holiday) {
    const confirmed = await confirmDialog({
      title: 'Delete holiday?',
      message: holiday.name + ' on ' + holiday.date + ' will be removed.',
      confirmLabel: 'Delete',
      danger: true,
    });
    if (!confirmed) return;
    try {
      await api.del('/api/holidays/' + holiday.id);
      toast('Holiday deleted.', 'success');
      await load();
    } catch (error) {
      toast(error.message, 'error');
    }
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    addError.textContent = '';
    addButton.disabled = true;
    try {
      await api.post('/api/holidays', { date: dateInput.value, name: nameInput.value.trim() });
      dateInput.value = '';
      nameInput.value = '';
      toast('Holiday added.', 'success');
      await load();
    } catch (error) {
      addError.textContent = error.message;
    } finally {
      addButton.disabled = false;
    }
  });

  searchInput.addEventListener('input', () => {
    state.search = searchInput.value;
    renderTable();
  });

  await load();
}
