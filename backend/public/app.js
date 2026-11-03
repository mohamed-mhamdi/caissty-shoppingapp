const views = {
  setup: document.querySelector('#setup-view'),
  login: document.querySelector('#login-view'),
  dashboard: document.querySelector('#dashboard-view'),
};
let token = localStorage.getItem('caissty-token');
let currentUser = null;

function show(name) {
  Object.entries(views).forEach(([key, element]) => element.classList.toggle('hidden', key !== name));
}

async function api(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options.headers ?? {}),
    },
  });
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(payload.error ?? 'Erreur du serveur');
  return payload;
}

async function boot() {
  try {
    const health = await api('/api/health');
    document.querySelector('#connection').textContent = '● Serveur local connecté';
    if (health.needsSetup) return show('setup');
    if (!token) return show('login');
    const me = await api('/api/me');
    currentUser = me.user;
    await loadDashboard();
  } catch {
    token = null;
    localStorage.removeItem('caissty-token');
    show('login');
  }
}

document.querySelector('#setup-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const error = document.querySelector('#setup-error');
  error.textContent = '';
  try {
    const body = Object.fromEntries(new FormData(event.currentTarget));
    await api('/api/setup', { method: 'POST', body: JSON.stringify(body) });
    show('login');
  } catch (exception) {
    error.textContent = exception.message;
  }
});

document.querySelector('#login-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const error = document.querySelector('#login-error');
  error.textContent = '';
  try {
    const body = Object.fromEntries(new FormData(event.currentTarget));
    const result = await api('/api/auth/login', { method: 'POST', body: JSON.stringify(body) });
    token = result.token;
    currentUser = result.user;
    localStorage.setItem('caissty-token', token);
    await loadDashboard();
  } catch (exception) {
    error.textContent = exception.message;
  }
});

document.querySelector('#period').addEventListener('change', loadDashboard);
document.querySelector('#logout').addEventListener('click', async () => {
  try { await api('/api/auth/logout', { method: 'POST' }); } catch { /* local logout still works */ }
  token = null;
  currentUser = null;
  localStorage.removeItem('caissty-token');
  show('login');
});

async function loadDashboard() {
  const days = document.querySelector('#period').value;
  const data = await api(`/api/dashboard?days=${days}`);
  show('dashboard');
  document.querySelector('#welcome').textContent = `Bonjour ${currentUser.displayName}`;
  document.querySelector('#shop-name').textContent = `${currentUser.organizationName} · ${currentUser.shopName}`;
  document.querySelector('#revenue').textContent = money(data.summary.revenue);
  document.querySelector('#sale-count').textContent = data.summary.saleCount;
  document.querySelector('#average-basket').textContent = money(data.summary.averageBasket);
  renderChart(data.daily);
  renderList('#products', data.topProducts, (item) => `
    <div><b>${escapeHtml(item.productName)}</b><small>${escapeHtml(item.barcode)}</small></div>
    <strong>${item.quantity}</strong>
  `);
  renderList('#employees', data.employees, (item) => `
    <div><b>${escapeHtml(item.displayName)}</b><small>${item.saleCount} vente(s)</small></div>
    <strong>${money(item.revenue)}</strong>
  `);
}

function renderChart(values) {
  const chart = document.querySelector('#chart');
  const maximum = Math.max(1, ...values.map((item) => Number(item.revenue)));
  chart.innerHTML = values.length ? values.map((item) => `
    <div class="bar-column">
      <b>${Number(item.revenue).toFixed(0)}</b>
      <div class="bar" style="height:${Math.max(3, Number(item.revenue) / maximum * 165)}px"></div>
      <span>${item.day.slice(5)}</span>
    </div>
  `).join('') : '<p class="muted">Aucune vente pour cette période.</p>';
}

function renderList(selector, values, renderer) {
  document.querySelector(selector).innerHTML = values.length
    ? values.map((value) => `<div class="list-row">${renderer(value)}</div>`).join('')
    : '<p class="muted">Aucune donnée.</p>';
}

function money(value) {
  return `${Number(value).toFixed(3)} DT`;
}

function escapeHtml(value) {
  return String(value).replace(/[&<>'"]/g, (character) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;',
  })[character]);
}

boot();
