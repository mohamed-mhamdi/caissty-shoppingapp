const views = ['landing-view', 'setup-view', 'login-view', 'portal-view'];
let token = localStorage.getItem('caissty-token');
let currentUser = null;
let currentSubscription = null;
let publicInfo = { plans: [], contact: {} };

function showView(id) {
  views.forEach((viewId) => document.querySelector(`#${viewId}`).classList.toggle('hidden', viewId !== id));
  document.querySelector('#public-header').classList.toggle('hidden', id !== 'landing-view');
  document.querySelector('#public-footer').classList.toggle('hidden', id !== 'landing-view');
  window.scrollTo({ top: 0, behavior: 'instant' });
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
  if (!response.ok) {
    const error = new Error(payload.error ?? 'Erreur du serveur');
    error.status = response.status;
    throw error;
  }
  return payload;
}

async function boot() {
  try {
    publicInfo = await api('/api/public/site');
    renderPlans('#public-plans');
    renderContact();
    const health = await api('/api/health');
    if (health.needsSetup) return showView('setup-view');
    if (token) return loadSession();
    showView('landing-view');
  } catch (error) {
    console.error(error);
    showView('landing-view');
  }
}

document.querySelectorAll('[data-open-account]').forEach((button) => button.addEventListener('click', () => {
  if (token && currentUser) return openPortal();
  showView('login-view');
}));
document.querySelectorAll('[data-public-site]').forEach((button) => button.addEventListener('click', () => showView('landing-view')));

document.querySelector('#setup-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const error = document.querySelector('#setup-error');
  error.textContent = '';
  try {
    await api('/api/setup', { method: 'POST', body: JSON.stringify(Object.fromEntries(new FormData(event.currentTarget))) });
    showView('login-view');
  } catch (exception) { error.textContent = exception.message; }
});

document.querySelector('#login-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const error = document.querySelector('#login-error');
  error.textContent = '';
  try {
    const result = await api('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(Object.fromEntries(new FormData(event.currentTarget))),
    });
    token = result.token;
    localStorage.setItem('caissty-token', token);
    await loadSession();
  } catch (exception) { error.textContent = exception.message; }
});

document.querySelector('#logout').addEventListener('click', async () => {
  try { await api('/api/auth/logout', { method: 'POST' }); } catch { /* local logout still works */ }
  token = null;
  currentUser = null;
  currentSubscription = null;
  localStorage.removeItem('caissty-token');
  showView('landing-view');
});

document.querySelector('#period').addEventListener('change', loadDashboard);
document.querySelectorAll('[data-portal-tab]').forEach((button) => button.addEventListener('click', () => openPortalTab(button.dataset.portalTab)));

async function loadSession() {
  try {
    const me = await api('/api/me');
    currentUser = me.user;
    currentSubscription = me.subscription;
    openPortal();
  } catch {
    token = null;
    localStorage.removeItem('caissty-token');
    showView('login-view');
  }
}

function openPortal() {
  showView('portal-view');
  document.querySelector('#portal-user-name').textContent = currentUser.displayName;
  document.querySelector('#portal-user-role').textContent = roleLabel(currentUser.role);
  document.querySelector('#user-initial').textContent = currentUser.displayName.slice(0, 1).toUpperCase();
  if (!currentSubscription.accessGranted) {
    document.querySelector('#subscription-wall').classList.remove('hidden');
    document.querySelectorAll('.portal-tab').forEach((tab) => tab.classList.add('hidden'));
    renderPlans('#locked-plans');
    return;
  }
  document.querySelector('#subscription-wall').classList.add('hidden');
  openPortalTab('overview');
}

async function openPortalTab(name) {
  if (!currentSubscription?.accessGranted) return;
  document.querySelectorAll('[data-portal-tab]').forEach((button) => button.classList.toggle('active', button.dataset.portalTab === name));
  document.querySelectorAll('.portal-tab').forEach((tab) => tab.classList.add('hidden'));
  document.querySelector(`#${name}-tab`).classList.remove('hidden');
  if (name === 'overview') await loadDashboard();
  if (name === 'billing') await loadBilling();
}

async function loadDashboard() {
  const days = document.querySelector('#period').value;
  try {
    const data = await api(`/api/dashboard?days=${days}`);
    document.querySelector('#welcome').textContent = `Bonjour ${currentUser.displayName}`;
    document.querySelector('#shop-name').textContent = `${currentUser.organizationName} · ${currentUser.shopName}`;
    document.querySelector('#revenue').textContent = money(data.summary.revenue);
    document.querySelector('#sale-count').textContent = data.summary.saleCount;
    document.querySelector('#average-basket').textContent = money(data.summary.averageBasket);
    document.querySelector('#plan-badge').textContent = `Formule ${currentSubscription.planName}`;
    document.querySelector('#plan-summary').textContent = `Prochaine échéance : ${dateLabel(currentSubscription.nextBillingDate)} · ${money(currentSubscription.monthlyPrice)}`;
    renderChart(data.daily);
    renderList('#products', data.topProducts, (item) => `<div><b>${escapeHtml(item.productName)}</b><small>${escapeHtml(item.barcode)}</small></div><strong>${item.quantity}</strong>`);
    const employeePanel = document.querySelector('#employee-panel');
    employeePanel.querySelector('.feature-lock').classList.toggle('hidden', !data.lockedFeatures.includes('employeeAnalytics'));
    renderList('#employees', data.employees, (item) => `<div><b>${escapeHtml(item.displayName)}</b><small>${item.saleCount} vente(s)</small></div><strong>${money(item.revenue)}</strong>`);
  } catch (error) {
    if (error.status === 402) return loadSession();
    throw error;
  }
}

async function loadBilling() {
  const data = await api('/api/subscription');
  currentSubscription = data.subscription;
  const subscription = data.subscription;
  document.querySelector('#current-subscription').innerHTML = `
    <span class="eyebrow light">Formule actuelle</span>
    <h2>${escapeHtml(subscription.planName)} · ${money(subscription.monthlyPrice)} / mois</h2>
    <p>${subscription.entitlements.maxUsers} comptes et ${subscription.entitlements.maxShops} magasin(s) inclus.</p>
    <div class="renewal">Prochain renouvellement prévu le <b>${dateLabel(subscription.nextBillingDate)}</b></div>
  `;
  document.querySelector('#payments').innerHTML = data.payments.length ? data.payments.map((payment) => `
    <div class="payment-row">
      <div><b>${escapeHtml(payment.label)}</b><small>Échéance ${dateLabel(payment.dueAt)}</small></div>
      <strong>${money(payment.amount)}</strong>
      <span class="payment-status ${payment.status}">${paymentStatus(payment.status)}</span>
    </div>
  `).join('') : '<p class="muted">Aucune échéance enregistrée.</p>';
}

function renderPlans(selector) {
  document.querySelector(selector).innerHTML = publicInfo.plans.map((plan) => `
    <article class="plan-card ${plan.code === 'pro' ? 'featured' : ''}">
      ${plan.code === 'pro' ? '<span class="plan-tag">Le plus choisi</span>' : ''}
      <h3>${escapeHtml(plan.name)}</h3><p>${escapeHtml(plan.description)}</p>
      <div class="plan-price"><strong>${Number(plan.monthlyPrice).toFixed(0)}</strong><span>DT / mois</span></div>
      <ul>${plan.features.map((feature) => `<li>${escapeHtml(feature)}</li>`).join('')}</ul>
      <button data-plan="${plan.code}">Choisir ${escapeHtml(plan.name)}</button>
    </article>
  `).join('');
  document.querySelectorAll(`${selector} [data-plan]`).forEach((button) => button.addEventListener('click', () => {
    if (selector === '#locked-plans') showView('landing-view');
    requestAnimationFrame(() => document.querySelector('#contact').scrollIntoView({ behavior: 'smooth' }));
  }));
}

function renderContact() {
  const phone = publicInfo.contact.phone;
  const email = publicInfo.contact.email;
  const phoneElement = document.querySelector('#contact-phone');
  phoneElement.querySelector('b').textContent = phone;
  phoneElement.href = `tel:${phone.replace(/[^+\d]/g, '')}`;
  const emailElement = document.querySelector('#contact-email');
  emailElement.querySelector('b').textContent = email;
  emailElement.href = `mailto:${email}`;
}

function renderChart(values) {
  const chart = document.querySelector('#chart');
  const maximum = Math.max(1, ...values.map((item) => Number(item.revenue)));
  chart.innerHTML = values.length ? values.map((item) => `<div class="bar-column"><b>${Number(item.revenue).toFixed(0)}</b><div class="bar" style="height:${Math.max(3, Number(item.revenue) / maximum * 165)}px"></div><span>${item.day.slice(5)}</span></div>`).join('') : '<p class="muted">Aucune vente pour cette période.</p>';
}

function renderList(selector, values, renderer) {
  document.querySelector(selector).innerHTML = values.length ? values.map((value) => `<div class="list-row">${renderer(value)}</div>`).join('') : '<p class="muted">Aucune donnée.</p>';
}

function money(value) { return `${Number(value).toFixed(3)} DT`; }
function dateLabel(value) { return value ? new Intl.DateTimeFormat('fr-TN', { day: '2-digit', month: 'long', year: 'numeric' }).format(new Date(value)) : '—'; }
function roleLabel(role) { return ({ owner: 'Propriétaire', manager: 'Responsable', cashier: 'Caissier' })[role] ?? role; }
function paymentStatus(status) { return ({ paid: 'Payé', scheduled: 'À venir', failed: 'Échec', cancelled: 'Annulé' })[status] ?? status; }
function escapeHtml(value) { return String(value).replace(/[&<>'"]/g, (character) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;' })[character]); }

boot();
