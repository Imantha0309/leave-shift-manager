import { icon } from './icons.js';

/** Tiny hyperscript helper. Children are text or nodes; user data is always inserted as text. */
export function h(tag, attrs, ...children) {
  const node = document.createElement(tag);
  if (attrs) {
    for (const [key, value] of Object.entries(attrs)) {
      if (value == null || value === false) continue;
      if (key === 'class') node.className = value;
      else if (key === 'dataset') Object.assign(node.dataset, value);
      else if (key === 'colspan') node.colSpan = value;
      else if (key.startsWith('on') && typeof value === 'function') {
        node.addEventListener(key.slice(2).toLowerCase(), value);
      } else node.setAttribute(key, value === true ? '' : value);
    }
  }
  for (const child of children.flat(Infinity)) {
    if (child == null || child === false) continue;
    node.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return node;
}

export function field(label, input, errorText) {
  return h('label', { class: 'field' },
    h('span', {}, label),
    input,
    errorText === undefined ? null : h('span', { class: 'field-error' }, errorText));
}

export function detailList(entries) {
  return h('dl', { class: 'detail-list' },
    ...entries.flatMap(([term, value]) => [h('dt', {}, term), h('dd', {}, value == null || value === '' ? '-' : value)]));
}

export function fmtDateTime(value) {
  if (!value) return '';
  return new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}

export function fmtDate(value) {
  if (!value) return '';
  return new Date(value + 'T00:00:00').toLocaleDateString(undefined, { dateStyle: 'medium' });
}

/* Toasts */

export function toast(message, type = 'info') {
  const root = document.getElementById('toast-root');
  const iconName = type === 'success' ? 'circle-check' : type === 'error' ? 'circle-alert' : 'info';
  const node = h('div', { class: 'toast toast-' + type, role: 'status' },
    icon(iconName, 16),
    h('span', {}, message));
  root.append(node);
  setTimeout(() => node.remove(), 4200);
}

/* Modal */

export function openModal({ title, content, actions = [], wide = false, onClose }) {
  const root = document.getElementById('modal-root');
  const overlay = h('div', { class: 'modal-overlay' });

  const close = () => {
    overlay.remove();
    document.removeEventListener('keydown', onKey);
    if (onClose) onClose();
  };
  const onKey = (event) => {
    if (event.key === 'Escape') close();
  };

  const modal = h('div', { class: 'modal' + (wide ? ' modal-wide' : ''), role: 'dialog', 'aria-modal': 'true' },
    h('div', { class: 'modal-head' },
      h('h2', {}, title),
      h('button', { class: 'icon-button', type: 'button', 'aria-label': 'Close', onClick: close }, icon('x'))),
    h('div', { class: 'modal-body' }, content),
    actions.length ? h('div', { class: 'modal-foot' }, ...actions) : null);

  overlay.append(modal);
  overlay.addEventListener('click', (event) => {
    if (event.target === overlay) close();
  });
  root.append(overlay);
  document.addEventListener('keydown', onKey);
  const focusable = modal.querySelector('input, select, textarea, button.btn');
  if (focusable) focusable.focus();

  return { close, modal };
}

export function confirmDialog({ title = 'Are you sure?', message = '', confirmLabel = 'Confirm', danger = false }) {
  return new Promise((resolve) => {
    const { close } = openModal({
      title,
      content: h('p', { class: 'muted' }, message),
      actions: [
        h('button', { class: 'btn', type: 'button', onClick: () => { close(); resolve(false); } }, 'Cancel'),
        h('button', {
          class: 'btn ' + (danger ? 'btn-danger' : 'btn-primary'),
          type: 'button',
          onClick: () => { close(); resolve(true); },
        }, confirmLabel),
      ],
      onClose: () => resolve(false),
    });
  });
}

/* Badges */

export function statusBadge(status) {
  return h('span', { class: 'badge badge-' + status.toLowerCase() }, status.replaceAll('_', ' '));
}

export function roleBadge(role) {
  return h('span', { class: 'badge badge-role badge-' + role.toLowerCase() }, role);
}

/* Tables */

export function skeletonRows(tbody, columns, count = 4) {
  tbody.replaceChildren(...Array.from({ length: count }, () =>
    h('tr', {}, ...Array.from({ length: columns }, () => h('td', {}, h('span', { class: 'skeleton' }))))));
}

export function renderRows(tbody, rows, columns, emptyText = 'No requests.') {
  tbody.replaceChildren(...(rows.length ? rows : [
    h('tr', { class: 'empty-row' }, h('td', { colspan: columns }, emptyText)),
  ]));
}

export function renderPagination(container, { page, pageSize, total, onChange }) {
  const pages = Math.max(1, Math.ceil(total / pageSize));
  container.replaceChildren(
    h('span', {}, total + ' item(s)'),
    h('button', { class: 'btn btn-sm', type: 'button', disabled: page <= 1, 'aria-label': 'Previous page', onClick: () => onChange(page - 1) }, icon('chevron-left', 14)),
    h('span', {}, 'Page ' + page + ' of ' + pages),
    h('button', { class: 'btn btn-sm', type: 'button', disabled: page >= pages, 'aria-label': 'Next page', onClick: () => onChange(page + 1) }, icon('chevron-right', 14)));
}

export function fillSelect(select, options, placeholder) {
  const nodes = [];
  if (placeholder != null) nodes.push(h('option', { value: '' }, placeholder));
  for (const option of options) nodes.push(h('option', { value: option.value }, option.label));
  select.replaceChildren(...nodes);
}

/* Timeline */

export function leaveTimeline(request) {
  const items = [
    h('li', { class: 'done' },
      h('span', { class: 'dot' }),
      h('div', { class: 'tl-title' }, 'Requested'),
      h('div', { class: 'tl-meta' }, fmtDateTime(request.createdAt))),
  ];
  if (request.status === 'PENDING') {
    items.push(h('li', {},
      h('span', { class: 'dot' }),
      h('div', { class: 'tl-title' }, 'Waiting for approval'),
      h('div', { class: 'tl-meta' }, 'A manager or HR will decide.')));
  } else if (request.status === 'CANCELLED') {
    items.push(h('li', {},
      h('span', { class: 'dot' }),
      h('div', { class: 'tl-title' }, 'Cancelled')));
  } else {
    const approved = request.status === 'APPROVED';
    items.push(h('li', { class: approved ? 'approved' : 'rejected' },
      h('span', { class: 'dot' }),
      h('div', { class: 'tl-title' }, approved ? 'Approved' : 'Rejected'),
      h('div', { class: 'tl-meta' }, 'by ' + (request.decidedByName || 'unknown')),
      request.decisionComment ? h('div', { class: 'tl-comment' }, request.decisionComment) : null));
  }
  return h('ol', { class: 'timeline' }, ...items);
}

export function swapTimeline(swap) {
  const items = [
    h('li', { class: 'done' },
      h('span', { class: 'dot' }),
      h('div', { class: 'tl-title' }, 'Proposed'),
      h('div', { class: 'tl-meta' }, fmtDateTime(swap.createdAt) + ' by ' + swap.requesterName)),
  ];
  if (swap.status === 'AWAITING_COLLEAGUE') {
    items.push(h('li', {}, h('span', { class: 'dot' }), h('div', { class: 'tl-title' }, 'Waiting for the colleague'), h('div', { class: 'tl-meta' }, swap.colleagueName + ' has not answered yet.')));
  } else if (swap.status === 'DECLINED') {
    items.push(h('li', { class: 'rejected' }, h('span', { class: 'dot' }), h('div', { class: 'tl-title' }, 'Declined'), h('div', { class: 'tl-meta' }, swap.colleagueName + ' declined.')));
  } else if (swap.status === 'CANCELLED') {
    items.push(h('li', {}, h('span', { class: 'dot' }), h('div', { class: 'tl-title' }, 'Cancelled')));
  } else if (swap.status === 'PENDING') {
    items.push(h('li', { class: 'done' }, h('span', { class: 'dot' }), h('div', { class: 'tl-title' }, 'Accepted by colleague')));
    items.push(h('li', {}, h('span', { class: 'dot' }), h('div', { class: 'tl-title' }, 'Waiting for manager approval')));
  } else {
    items.push(h('li', { class: 'done' }, h('span', { class: 'dot' }), h('div', { class: 'tl-title' }, 'Accepted by colleague')));
    const approved = swap.status === 'APPROVED';
    items.push(h('li', { class: approved ? 'approved' : 'rejected' },
      h('span', { class: 'dot' }),
      h('div', { class: 'tl-title' }, approved ? 'Approved' : 'Rejected'),
      h('div', { class: 'tl-meta' }, 'by ' + (swap.decidedByName || 'unknown')),
      swap.decisionComment ? h('div', { class: 'tl-comment' }, swap.decisionComment) : null));
  }
  return h('ol', { class: 'timeline' }, ...items);
}
