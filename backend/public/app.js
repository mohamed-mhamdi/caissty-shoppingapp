const views = ['landing-view', 'setup-view', 'login-view', 'portal-view'];
let token = localStorage.getItem('caissty-token');
let currentUser = null;
let currentSubscription = null;
let publicInfo = { plans: [], contact: {} };

function showView(id) {
  const moveFocus = document.activeElement !== document.body;
  views.forEach((viewId) => document.querySelector(`#${viewId}`).classList.toggle('hidden', viewId !== id));
  document.querySelector('#public-header').classList.toggle('hidden', id !== 'landing-view');
  document.querySelector('#public-footer').classList.toggle('hidden', id !== 'landing-view');
  document.querySelector('.skip-link').href = `#${id}`;
  const view = document.getElementById(id);
  view.tabIndex = -1;
  if (moveFocus && !view.contains(document.activeElement)) view.focus({ preventScroll: true });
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
    loadRegionalTrends();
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

let setupLocation;
document.querySelector('#setup-gps').addEventListener('click', () => {
  const status = document.querySelector('#setup-gps-status');
  if (!navigator.geolocation) {
    status.textContent = 'La localisation est disponible sur localhost ou HTTPS.';
    return;
  }
  setupLocation = null;
  status.textContent = 'Recherche de la position…';
  navigator.geolocation.getCurrentPosition(({ coords }) => {
    setupLocation = { latitude: coords.latitude, longitude: coords.longitude };
    status.textContent = 'Position enregistrée pour le magasin.';
  }, () => {
    status.textContent = 'Position indisponible. Autorisez la localisation et réessayez.';
  }, { enableHighAccuracy: true, timeout: 20000 });
});

document.querySelector('#setup-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const error = document.querySelector('#setup-error');
  error.textContent = '';
  try {
    await api('/api/setup', {
      method: 'POST',
      body: JSON.stringify({ ...Object.fromEntries(new FormData(event.currentTarget)), ...setupLocation }),
    });
    setupLocation = null;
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
  clearStaffBadge();
  document.querySelector('#staff-form').reset();
  document.querySelector('#staff-list').replaceChildren();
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
  document.querySelector('[data-portal-tab=staff]').classList.toggle('hidden', currentUser.role !== 'owner');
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
  document.querySelectorAll('[data-portal-tab]').forEach((button) => {
    const active = button.dataset.portalTab === name;
    button.classList.toggle('active', active);
    button.setAttribute('aria-pressed', String(active));
  });
  document.querySelectorAll('.portal-tab').forEach((tab) => tab.classList.add('hidden'));
  document.querySelector(`#${name}-tab`).classList.remove('hidden');
  if (name === 'overview') await loadDashboard();
  if (name === 'billing') await loadBilling();
  if (name === 'staff' && currentUser.role === 'owner') await loadStaff();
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


let staffBadge;

function staffText(tag, value) {
  const node = document.createElement(tag);
  node.textContent = value;
  return node;
}

function clearStaffBadge() {
  staffBadge = null;
  document.querySelector('#staff-credentials').textContent = '';
  document.querySelector('#staff-result').classList.add('hidden');
}

function showStaffBadge(badge, name) {
  staffBadge = { ...badge, name };
  document.querySelector('#staff-credentials').textContent = [
    name,
    ...(badge.password ? ['Email de connexion : ' + badge.email, 'Mot de passe : ' + badge.password,
      'Conservez ces identifiants. Le mot de passe est affiché une seule fois.'] : []),
    'Badge réutilisable jusqu’à son remplacement ou sa désactivation.',
  ].join('\n');
  document.querySelector('#staff-result').classList.remove('hidden');
  document.querySelector('#print-staff').focus();
}

async function loadStaff() {
  const list = document.querySelector('#staff-list');
  try {
    const [{ employees }, { shops }] = await Promise.all([api('/api/employees'), api('/api/profile')]);
    if (currentUser?.role !== 'owner') return;
    const selector = document.querySelector('#staff-form select');
    const currentShop = selector.value || currentUser.shopId;
    selector.replaceChildren(...shops.map((shop) => {
      const option = staffText('option', shop.name);
      option.value = shop.id;
      option.selected = shop.id === currentShop;
      return option;
    }));
    const staff = employees.filter((employee) => employee.role === 'cashier' && employee.active);
    list.replaceChildren(...staff.map((employee) => {
      const row = document.createElement('div');
      row.className = 'list-row';
      const name = staffText('span', employee.displayName);
      name.append(staffText('small', employee.email + ' · ' + (employee.shopName ?? '')));
      const button = staffText('button', 'Nouveau badge');
      button.type = 'button';
      button.addEventListener('click', async () => {
        button.disabled = true;
        try {
          const badge = await api('/api/employees/' + employee.id + '/badge', { method: 'POST' });
          if (currentUser?.role === 'owner') showStaffBadge(badge, employee.displayName);
        } catch (error) {
          document.querySelector('#staff-error').textContent = error.message;
        } finally {
          button.disabled = false;
        }
      });
      const disable = staffText('button', 'Désactiver le badge');
      disable.type = 'button';
      disable.className = 'secondary';
      disable.addEventListener('click', async () => {
        if (!window.confirm('Désactiver le badge de ' + employee.displayName + ' ?')) return;
        disable.disabled = true;
        try {
          await api('/api/employees/' + employee.id + '/badge', { method: 'DELETE' });
          clearStaffBadge();
          document.querySelector('#staff-error').textContent = 'Badge désactivé.';
        } catch (error) {
          document.querySelector('#staff-error').textContent = error.message;
        } finally {
          disable.disabled = false;
        }
      });
      const actions = document.createElement('div');
      actions.className = 'staff-badge-actions';
      actions.append(button, disable);
      row.append(name, actions);
      return row;
    }));
    if (!staff.length) list.append(staffText('p', 'Aucun compte employé pour le moment.'));
  } catch (error) {
    list.textContent = error.message;
  }
}

document.querySelector('#staff-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const error = document.querySelector('#staff-error');
  const submit = form.querySelector('button');
  submit.disabled = true;
  error.textContent = '';
  try {
    const badge = await api('/api/employees', {
      method: 'POST', body: JSON.stringify(Object.fromEntries(new FormData(form))),
    });
    if (currentUser?.role !== 'owner') return;
    form.reset();
    showStaffBadge(badge, badge.displayName);
    await loadStaff();
  } catch (exception) {
    error.textContent = exception.message;
  } finally {
    submit.disabled = false;
  }
});

function drawStaffBarcode(document, bars) {
  const namespace = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(namespace, 'svg');
  let x = 12;
  for (const pattern of bars.split(' ')) {
    [...pattern].forEach((width, position) => {
      if (position % 2 === 0) {
        const bar = document.createElementNS(namespace, 'rect');
        bar.setAttribute('x', x);
        bar.setAttribute('width', width);
        bar.setAttribute('height', '64');
        svg.append(bar);
      }
      x += Number(width);
    });
  }
  svg.setAttribute('viewBox', '0 0 ' + (x + 12) + ' 64');
  svg.setAttribute('width', '120mm');
  svg.setAttribute('height', '25mm');
  svg.setAttribute('role', 'img');
  svg.setAttribute('aria-label', 'Code-barres de connexion');
  return svg;
}

document.querySelector('#print-staff').addEventListener('click', () => {
  if (!staffBadge) return;
  const printWindow = window.open('', '_blank', 'width=700,height=460');
  if (!printWindow) {
    document.querySelector('#staff-error').textContent = 'Autorisez la fenêtre d’impression pour ce site.';
    return;
  }
  printWindow.opener = null;
  const doc = printWindow.document;
  doc.title = 'Badge Caissty';
  doc.documentElement.lang = 'fr';
  doc.body.style.cssText = 'font: 16px system-ui; padding: 24px';
  doc.body.append(doc.createElement('h1'), doc.createElement('p'));
  doc.body.children[0].textContent = 'Caissty · ' + staffBadge.name;
  doc.body.children[1].textContent = 'Dans l’application, choisissez « Scanner un badge ».';
  doc.body.append(drawStaffBarcode(doc, staffBadge.badgeBars));
  printWindow.print();
});

async function loadRegionalTrends() {
  const container = document.querySelector('#regional-trends');
  try {
    const { products } = await api('/api/public/trends');
    const regions = new Map();
    for (const product of products) {
      if (!regions.has(product.region)) regions.set(product.region, []);
      regions.get(product.region).push(product.productName);
    }
    for (const [region, names] of regions) {
      const card = document.createElement('article');
      const list = document.createElement('ol');
      list.append(...names.map((name) => staffText('li', name)));
      card.append(staffText('h3', region), list);
      container.append(card);
    }
    if (!products.length) container.append(staffText('p', 'Il n’y a pas encore assez de ventes pour publier un classement régional.'));
  } catch {
    container.textContent = 'Le classement régional est momentanément indisponible.';
  }
}
