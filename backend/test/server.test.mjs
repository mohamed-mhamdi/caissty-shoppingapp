import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { once } from 'node:events';
import { createCaisstyServer } from '../src/server.mjs';

test('setup, roles, idempotent sync and dashboard', async (context) => {
  const directory = mkdtempSync(join(tmpdir(), 'caissty-backend-test-'));
  const { server, db } = createCaisstyServer({
    databasePath: join(directory, 'test.db'),
    allowedOrigin: 'http://localhost',
  });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  const address = server.address();
  const baseUrl = `http://127.0.0.1:${address.port}`;
  context.after(async () => {
    server.close();
    await once(server, 'close');
    db.close();
    rmSync(directory, { recursive: true, force: true });
  });

  const initialHealth = await request(baseUrl, '/api/health');
  assert.equal(initialHealth.status, 200);
  assert.equal(initialHealth.body.needsSetup, true);
  const publicSite = await request(baseUrl, '/api/public/site');
  assert.equal(publicSite.status, 200);
  assert.equal(publicSite.body.plans.length, 3);

  const setup = await request(baseUrl, '/api/setup', {
    method: 'POST',
    body: {
      businessName: 'Test Commerce',
      shopName: 'Test Ariana',
      region: 'Ariana',
      ownerName: 'Owner',
      ownerEmail: 'owner@example.test',
      password: 'StrongPassword123!',
    },
  });
  assert.equal(setup.status, 201);

  const login = await request(baseUrl, '/api/auth/login', {
    method: 'POST',
    body: { email: 'owner@example.test', password: 'StrongPassword123!' },
  });
  assert.equal(login.status, 200);
  assert.equal(login.body.user.role, 'owner');
  const ownerToken = login.body.token;

  const blockedWithoutSubscription = await request(baseUrl, '/api/dashboard', { token: ownerToken });
  assert.equal(blockedWithoutSubscription.status, 402);
  const now = new Date();
  const nextMonth = new Date(now);
  nextMonth.setMonth(nextMonth.getMonth() + 1);
  db.prepare(`
    INSERT INTO subscriptions
      (id, organization_id, plan_code, status, current_period_start, current_period_end,
       next_billing_date, cancel_at_period_end, created_at)
    VALUES (?, ?, 'pro', 'active', ?, ?, ?, 0, ?)
  `).run(
    'test-subscription',
    login.body.user.organizationId,
    now.toISOString(),
    nextMonth.toISOString(),
    nextMonth.toISOString(),
    now.toISOString(),
  );

  const employee = await request(baseUrl, '/api/employees', {
    method: 'POST',
    token: ownerToken,
    body: {
      email: 'cashier@example.test',
      displayName: 'Cashier',
      password: 'CashierPassword123!',
      role: 'cashier',
    },
  });
  assert.equal(employee.status, 201);

  const cashierLogin = await request(baseUrl, '/api/auth/login', {
    method: 'POST',
    body: { email: 'cashier@example.test', password: 'CashierPassword123!' },
  });
  const cashierToken = cashierLogin.body.token;
  const generated = await request(baseUrl, '/api/employees', {
    method: 'POST', token: ownerToken, body: { firstName: 'Amira', lastName: 'Ben Ali' },
  });
  assert.equal(generated.status, 201);
  assert.equal(generated.body.displayName, 'Amira Ben Ali');
  assert.match(generated.body.badgeBars, /^[1-4 ]+$/);
  const passwordLogin = await request(baseUrl, '/api/auth/login', {
    method: 'POST', body: { email: generated.body.email, password: generated.body.password },
  });
  assert.equal(passwordLogin.body.user.id, generated.body.id);

  const newBadgePath = '/api/employees/' + generated.body.id + '/badge';
  const forbiddenBadge = await request(baseUrl, newBadgePath, { method: 'POST', token: cashierToken });
  assert.equal(forbiddenBadge.status, 403);
  const replacement = await request(baseUrl, newBadgePath, { method: 'POST', token: ownerToken });
  assert.equal(replacement.status, 201);
  const scan = (code) => request(baseUrl, '/api/auth/badge', { method: 'POST', body: { code } });
  assert.equal((await scan(generated.body.badgeCode)).status, 401);
  const badgeLogin = await scan(replacement.body.badgeCode);
  assert.equal(badgeLogin.status, 200);
  assert.equal(badgeLogin.body.user.id, generated.body.id);
  assert.equal((await scan(replacement.body.badgeCode)).status, 200);
  assert.equal((await request(baseUrl, newBadgePath, { method: 'DELETE', token: ownerToken })).status, 200);
  assert.equal((await scan(replacement.body.badgeCode)).status, 401);
  const primaryShop = login.body.user.shopId;
  const newShop = await request(baseUrl, '/api/shops', {
    method: 'POST', token: ownerToken, body: { name: 'Deuxième boutique', region: 'Ariana', latitude: 36.85, longitude: 10.18 },
  });
  assert.equal(newShop.status, 201);
  const locationPath = '/api/shops/' + primaryShop + '/location';
  assert.equal((await request(baseUrl, locationPath, {
    method: 'PUT', token: cashierToken, body: { latitude: 36.85, longitude: 10.18 },
  })).status, 403);
  assert.equal((await request(baseUrl, locationPath, {
    method: 'PUT', token: ownerToken, body: { latitude: 36.85, longitude: 10.18 },
  })).status, 200);
  const otherStaff = await request(baseUrl, '/api/employees', {
    method: 'POST', token: ownerToken, body: { firstName: 'Ali', lastName: 'Test', shopId: newShop.body.id },
  });
  assert.equal(otherStaff.status, 201);
  const ownerProfile = await request(baseUrl, '/api/profile', { token: ownerToken });
  assert.equal(ownerProfile.body.shops.length, 2);
  assert.equal(ownerProfile.body.team.find((member) => member.displayName === 'Ali Test').shopId, newShop.body.id);
  const cashierProfile = await request(baseUrl, '/api/profile', { token: cashierToken });
  assert.equal(cashierProfile.body.shops.length, 1);
  assert.ok(!cashierProfile.body.team.some((member) => member.displayName === 'Ali Test'));
  const nearbyPath = '/api/shops/' + primaryShop + '/trends';
  assert.equal((await request(baseUrl, '/api/shops/' + newShop.body.id + '/trends', { token: cashierToken })).status, 404);
  const forbiddenDashboard = await request(baseUrl, '/api/dashboard', { token: cashierToken });
  assert.equal(forbiddenDashboard.status, 403);

  const saleId = 'phone-sale-0001';
  const syncBody = {
    deviceId: 'android-test-phone',
    sales: [{
      id: saleId,
      soldAt: new Date().toISOString(),
      paymentMethod: 'CASH',
      lines: [
        { barcode: '619000000001', productName: 'Yaourt vanille', quantity: 2, unitPrice: 0.75 },
        { barcode: '619000000002', productName: 'Eau 1.5 L', quantity: 1, unitPrice: 0.9 },
      ],
    }],
  };
  const firstSync = await request(baseUrl, '/api/sync/sales', {
    method: 'POST', token: cashierToken, body: syncBody,
  });
  assert.deepEqual(
    { inserted: firstSync.body.inserted, duplicates: firstSync.body.duplicates },
    { inserted: 1, duplicates: 0 },
  );
  const retrySync = await request(baseUrl, '/api/sync/sales', {
    method: 'POST', token: cashierToken, body: syncBody,
  });
  assert.deepEqual(
    { inserted: retrySync.body.inserted, duplicates: retrySync.body.duplicates },
    { inserted: 0, duplicates: 1 },
  );

  const dashboard = await request(baseUrl, '/api/dashboard?days=7', { token: ownerToken });
  assert.equal(dashboard.status, 200);
  assert.equal(dashboard.body.summary.saleCount, 1);
  assert.equal(dashboard.body.summary.revenue, 2.4);
  assert.equal(dashboard.body.topProducts[0].productName, 'Yaourt vanille');
  assert.equal(dashboard.body.entitlements.employeeAnalytics, true);

  const previousWeek = db.prepare("SELECT date('now', '-6 days', 'weekday 1', '-4 days') AS day").get().day;
  db.prepare('UPDATE sales SET sold_at = ? WHERE id = ?').run(previousWeek, saleId);
  assert.deepEqual((await request(baseUrl, '/api/public/trends')).body.products, []);
  for (let index = 2; index <= 3; index++) {
    const id = 'regional-shop-' + index;
    db.prepare('INSERT INTO organizations VALUES (?, ?, ?)').run(id, id, previousWeek);
    db.prepare('INSERT INTO shops VALUES (?, ?, ?, ?, ?)').run(id, id, id, 'Ariana', previousWeek);
    db.prepare('INSERT INTO shop_locations VALUES (?, ?, ?)').run(id, 36.85 + index / 1000, 10.18);
    db.prepare('INSERT INTO sales VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)')
      .run(id, id, id, generated.body.id, 'test-device', previousWeek, 'CASH', 1, previousWeek);
    db.prepare('INSERT INTO sale_lines VALUES (NULL, ?, ?, ?, ?, ?, ?)')
      .run(id, '619000000001', 'Yaourt vanille', 1, 1, 1);
  }
  assert.deepEqual((await request(baseUrl, '/api/public/trends')).body.products,
    [{ region: 'Ariana', productName: 'Yaourt vanille', rank: 1 }]);
  assert.deepEqual((await request(baseUrl, nearbyPath, { token: cashierToken })).body,
    { radiusKm: 10, located: true, products: [{ productName: 'Yaourt vanille', rank: 1 }] });
  db.prepare('UPDATE shop_locations SET latitude = 34 WHERE shop_id = ?').run('regional-shop-3');
  assert.deepEqual((await request(baseUrl, nearbyPath, { token: cashierToken })).body.products, []);
});

async function request(baseUrl, path, options = {}) {
  const response = await fetch(`${baseUrl}${path}`, {
    method: options.method ?? 'GET',
    signal: AbortSignal.timeout(5000),
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  });
  return { status: response.status, body: await response.json() };
}
