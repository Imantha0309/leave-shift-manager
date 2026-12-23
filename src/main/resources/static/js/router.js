import { h } from './ui.js';
import { icon } from './icons.js';
import { session } from './session.js';

const screens = [];
let current = null;

export function registerScreen(definition) {
  screens.push(definition);
}

export function availableScreens() {
  const role = session.user ? session.user.role : null;
  return screens.filter((screen) => !screen.roles || screen.roles.includes(role));
}

export function renderNav() {
  const nav = document.getElementById('nav');
  nav.replaceChildren(...availableScreens().map((screen) =>
    h('button', {
      class: 'nav-link',
      type: 'button',
      dataset: { screen: screen.name },
      onClick: () => navigate(screen.name),
    }, icon(screen.icon), screen.label)));
}

export async function navigate(name) {
  const screen = screens.find((candidate) => candidate.name === name);
  if (!screen) return navigate('dashboard');
  const role = session.user ? session.user.role : null;
  if (screen.roles && !screen.roles.includes(role)) return navigate('dashboard');

  current = name;
  history.replaceState(null, '', '#' + name);
  document.getElementById('page-title').textContent = screen.title;
  document.querySelectorAll('.nav-link').forEach((link) => {
    link.classList.toggle('active', link.dataset.screen === name);
  });
  document.body.classList.remove('sidebar-open');

  const view = document.getElementById('view');
  view.replaceChildren();
  try {
    await screen.render(view);
  } catch (error) {
    view.append(h('div', { class: 'card' },
      h('h2', {}, 'Something went wrong'),
      h('p', { class: 'muted' }, error.message || 'Could not load this screen.')));
  }
}

export function currentScreen() {
  return current;
}
