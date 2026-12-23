import test from 'node:test';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { createCaisstyServer } from '../src/server.mjs';
import { hashPassword, hashToken, verifyPassword } from '../src/security.mjs';

// Un serveur en mémoire par test : aucun fichier, aucune donnée partagée.
async function start(context) {
  const { server, db } = createCaisstyServer({ databasePath: ':memory:' });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  const base = `http://127.0.0.1:${server.address().port}`;
  context.after(async () => {
    server.close();
    await once(server, 'close');
    db.close();
  });
  const call = async (path, { method = 'GET', token, body, raw } = {}) => {
    const response = await fetch(base + path, {
      method,
      signal: AbortSignal.timeout(5000),
      headers: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(body || raw ? { 'Content-Type': 'application/json' } : {}),
      },
      body: raw ?? (body ? JSON.stringify(body) : undefined),
    });
    return { status: response.status, body: await response.json() };
  };
  return { db, call };
}

const account = {
  businessName: 'Épicerie Test', shopName: 'Ariana', region: 'Ariana',
  ownerName: 'Propriétaire', ownerEmail: 'owner@example.test', password: 'MotDePasse123!',
};

async function signedIn(context) {
  const app = await start(context);
  assert.equal((await app.call('/api/setup', { method: 'POST', body: account })).status, 201);
  const login = await app.call('/api/auth/login', {
    method: 'POST', body: { email: account.ownerEmail, password: account.password },
  });
  return { ...app, token: login.body.token };
}

const sale = (id, lines) => ({ id, soldAt: new Date().toISOString(), paymentMethod: 'CASH', lines });
const milk = { barcode: '1', productName: 'Lait 1 L', quantity: 2, unitPrice: 1.5 };
const biscuits = { barcode: '2', productName: 'Biscuits', quantity: 1, unitPrice: 2 };

test('un mot de passe est haché avec un sel et vérifiable', () => {
  const first = hashPassword('MotDePasse123!');
  assert.notEqual(first, hashPassword('MotDePasse123!'));
  assert.ok(!first.includes('MotDePasse123!'));
  assert.equal(verifyPassword('MotDePasse123!', first), true);
  assert.equal(verifyPassword('mauvais', first), false);
});

test('401 sans jeton, avec un faux jeton et avec un mauvais mot de passe', async (context) => {
  const { call } = await signedIn(context);
  assert.equal((await call('/api/me')).status, 401);
  assert.equal((await call('/api/me', { token: 'faux-jeton' })).status, 401);
  assert.equal((await call('/api/auth/login', {
    method: 'POST', body: { email: account.ownerEmail, password: 'mauvais' },
  })).status, 401);
});

test('le jeton est stocké sous forme de hash et la déconnexion le révoque', async (context) => {
  const { call, db, token } = await signedIn(context);
  const stored = db.prepare('SELECT token_hash FROM sessions').get().token_hash;
  assert.equal(stored, hashToken(token));
  assert.equal((await call('/api/auth/logout', { method: 'POST', token })).status, 200);
  assert.equal((await call('/api/me', { token })).status, 401);
});

test('la première configuration ne peut pas être rejouée', async (context) => {
  const { call } = await signedIn(context);
  assert.equal((await call('/api/setup', { method: 'POST', body: account })).status, 409);
});

test('400 et 404 : JSON invalide, lot vide, route inconnue', async (context) => {
  const { call, token } = await signedIn(context);
  assert.equal((await call('/api/sync/sales', { method: 'POST', token, raw: '{oups' })).status, 400);
  assert.equal((await call('/api/sync/sales', {
    method: 'POST', token, body: { deviceId: 'tel', sales: [] },
  })).status, 400);
  assert.equal((await call('/api/inconnue')).status, 404);
});

test('le serveur recalcule le total du panier de référence : 5,000 DT', async (context) => {
  const { call, db, token } = await signedIn(context);
  const result = await call('/api/sync/sales', {
    method: 'POST', token,
    body: { deviceId: 'tel', sales: [{ ...sale('v1', [milk, biscuits]), total: 999 }] },
  });
  assert.deepEqual(result.body.acceptedIds, ['v1']);
  assert.equal(db.prepare('SELECT total FROM sales WHERE id = ?').get('v1').total, 5);
});

test('un lot contenant une vente invalide est annulé en entier', async (context) => {
  const { call, db, token } = await signedIn(context);
  const result = await call('/api/sync/sales', {
    method: 'POST', token,
    body: { deviceId: 'tel', sales: [sale('ok', [milk]), sale('ko', [{ ...milk, quantity: -1 }])] },
  });
  assert.equal(result.status, 400);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM sales').get().n, 0);
});
