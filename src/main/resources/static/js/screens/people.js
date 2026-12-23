import { api } from '../api.js';
import { h, field, toast, openModal, confirmDialog, roleBadge, skeletonRows, renderRows, renderPagination } from '../ui.js';
import { icon } from '../icons.js';

const PAGE_SIZE = 8;

export async function render(view) {
  const state = { users: [], search: '', role: 'ALL', active: 'ALL', page: 1 };

  const searchInput = h('input', { type: 'search', placeholder: 'Search people' });
  const roleSelect = h('select', {},
    h('option', { value: 'ALL' }, 'All roles'),
    h('option', { value: 'EMPLOYEE' }, 'Employee'),
    h('option', { value: 'MANAGER' }, 'Manager'),
    h('option', { value: 'HR' }, 'HR'));
  const activeSelect = h('select', {},
    h('option', { value: 'ALL' }, 'Active and inactive'),
    h('option', { value: 'ACTIVE' }, 'Active'),
    h('option', { value: 'INACTIVE' }, 'Inactive'));
  const addButton = h('button', { class: 'btn btn-primary', type: 'button' }, icon('plus', 16), 'Add person');
  const tbody = h('tbody');
  const pagination = h('div', { class: 'pagination' });

  view.append(
    h('div', { class: 'section-head' }, h('h2', {}, 'People'), h('span', { class: 'spacer' }), addButton),
    h('div', { class: 'card' },
      h('div', { class: 'toolbar' },
        h('div', { class: 'search' }, icon('search', 16), searchInput),
        roleSelect,
        activeSelect),
      h('div', { class: 'table-wrap' },
        h('table', {},
          h('thead', {}, h('tr', {},
            h('th', {}, 'Name'), h('th', {}, 'Email'), h('th', {}, 'Role'), h('th', {}, 'Manager'),
            h('th', {}, 'Annual'), h('th', {}, 'Sick'), h('th', {}, 'Active'), h('th', {}, ''))),
          tbody)),
      pagination));

  skeletonRows(tbody, 8, 5);

  function filtered() {
    const term = state.search.trim().toLowerCase();
    return state.users.filter((user) => {
      if (state.role !== 'ALL' && user.role !== state.role) return false;
      if (state.active === 'ACTIVE' && !user.active) return false;
      if (state.active === 'INACTIVE' && user.active) return false;
      if (!term) return true;
      return [user.name, user.email, user.role, user.managerName || ''].join(' ').toLowerCase().includes(term);
    });
  }

  function renderTable() {
    const rows = filtered();
    const pages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE));
    state.page = Math.min(state.page, pages);
    const slice = rows.slice((state.page - 1) * PAGE_SIZE, state.page * PAGE_SIZE);

    renderRows(tbody, slice.map((user) =>
      h('tr', {},
        h('td', {}, user.name),
        h('td', {}, user.email),
        h('td', {}, roleBadge(user.role)),
        h('td', {}, user.managerName || '-'),
        h('td', {}, user.annualAllowance),
        h('td', {}, user.sickAllowance),
        h('td', {}, user.active ? h('span', { class: 'badge badge-approved' }, 'Yes') : h('span', { class: 'badge badge-muted' }, 'No')),
        h('td', { class: 'actions' },
          h('button', { class: 'btn btn-sm', type: 'button', onClick: () => openForm(user) }, icon('pencil', 14), 'Edit'),
          h('button', {
            class: 'btn btn-sm btn-danger',
            type: 'button',
            onClick: () => toggleActive(user),
          }, icon(user.active ? 'user-x' : 'user-check', 14), user.active ? 'Deactivate' : 'Activate')))), 8, 'No people.');

    renderPagination(pagination, {
      page: state.page,
      pageSize: PAGE_SIZE,
      total: rows.length,
      onChange: (page) => { state.page = page; renderTable(); },
    });
  }

  async function load() {
    state.users = await api.get('/api/users');
    renderTable();
  }

  async function toggleActive(user) {
    const confirmed = await confirmDialog({
      title: (user.active ? 'Deactivate ' : 'Activate ') + user.name + '?',
      message: user.active
        ? 'They will not be able to sign in or receive requests.'
        : 'They will be able to sign in again.',
      confirmLabel: user.active ? 'Deactivate' : 'Activate',
      danger: user.active,
    });
    if (!confirmed) return;
    try {
      await api.put('/api/users/' + user.id, { active: !user.active });
      toast('Person updated.', 'success');
      await load();
    } catch (error) {
      toast(error.message, 'error');
    }
  }

  function openForm(user) {
    const editing = Boolean(user);
    const name = h('input', { type: 'text', value: user ? user.name : '', required: true });
    const email = h('input', { type: 'email', value: user ? user.email : '', required: true });
    const password = h('input', { type: 'password', minlength: 8, placeholder: editing ? 'Leave empty to keep' : 'At least 8 characters' });
    const role = h('select', {},
      ...['EMPLOYEE', 'MANAGER', 'HR'].map((value) => {
        const option = h('option', { value }, value);
        if (user && user.role === value) option.selected = true;
        return option;
      }));
    const manager = h('select', {});
    const annual = h('input', { type: 'number', min: 0, value: user ? user.annualAllowance : 20 });
    const sick = h('input', { type: 'number', min: 0, value: user ? user.sickAllowance : 10 });
    const active = h('input', { type: 'checkbox' });
    active.checked = user ? user.active : true;
    const error = h('p', { class: 'form-error' });
    const submit = h('button', { class: 'btn btn-primary', type: 'submit' }, editing ? 'Save changes' : 'Add person');

    manager.replaceChildren(
      h('option', { value: '' }, 'None'),
      ...state.users
        .filter((candidate) => !user || candidate.id !== user.id)
        .map((candidate) => {
          const option = h('option', { value: candidate.id }, candidate.name + ' (' + candidate.role + ')');
          if (user && user.managerId === candidate.id) option.selected = true;
          return option;
        }));

    const form = h('form', {},
      field('Name', name),
      field('Email', email),
      field(editing ? 'New password' : 'Password', password),
      h('div', { class: 'form-row' },
        field('Role', role),
        field('Manager', manager),
        field('Annual allowance', annual),
        field('Sick allowance', sick)),
      editing ? field('Active', active) : null,
      error,
      h('div', { class: 'form-actions' }, submit));

    const { close } = openModal({ title: editing ? 'Edit person' : 'Add person', content: form });

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      error.textContent = '';
      submit.disabled = true;
      const payload = {
        name: name.value.trim(),
        email: email.value.trim(),
        role: role.value,
        managerId: manager.value ? Number(manager.value) : null,
        annualAllowance: Number(annual.value),
        sickAllowance: Number(sick.value),
      };
      if (password.value) payload.password = password.value;
      try {
        if (editing) {
          payload.active = active.checked;
          await api.put('/api/users/' + user.id, payload);
        } else {
          await api.post('/api/users', payload);
        }
        close();
        toast(editing ? 'Person updated.' : 'Person added.', 'success');
        await load();
      } catch (submitError) {
        error.textContent = submitError.message;
      } finally {
        submit.disabled = false;
      }
    });
  }

  addButton.addEventListener('click', () => openForm(null));
  searchInput.addEventListener('input', () => { state.search = searchInput.value; state.page = 1; renderTable(); });
  roleSelect.addEventListener('change', () => { state.role = roleSelect.value; state.page = 1; renderTable(); });
  activeSelect.addEventListener('change', () => { state.active = activeSelect.value; state.page = 1; renderTable(); });

  await load();
}
