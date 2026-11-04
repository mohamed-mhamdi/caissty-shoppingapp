import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { randomBytes, randomUUID } from 'node:crypto';
import { openDatabase } from './database.mjs';
import {
  createSessionToken,
  hashPassword,
  hashToken,
  verifyPassword,
} from './security.mjs';

const moduleDirectory = dirname(fileURLToPath(import.meta.url));
const publicDirectory = join(moduleDirectory, '..', 'public');
const defaultDatabasePath = join(moduleDirectory, '..', 'data', 'caissty.db');
const DAY_MS = 86_400_000;

export function createCaisstyServer(options = {}) {
  const db = openDatabase(options.databasePath ?? defaultDatabasePath);
  const allowedOrigin = options.allowedOrigin ?? process.env.CAISSTY_ALLOWED_ORIGIN ?? '*';
  const server = createServer(async (request, response) => {
    addCorsHeaders(response, allowedOrigin);
    if (request.method === 'OPTIONS') return end(response, 204);

    try {
      const url = new URL(request.url, 'http://localhost');
      if (request.method === 'GET' && url.pathname === '/api/health') {
        const userCount = Number(db.prepare('SELECT COUNT(*) AS count FROM users').get().count);
        return json(response, 200, {
          status: 'ok',
          service: 'caissty-local-backend',
          needsSetup: userCount === 0,
          time: new Date().toISOString(),
        });
      }

      if (request.method === 'GET' && url.pathname === '/api/public/site') {
        const plans = db.prepare(`
          SELECT code, name, monthly_price AS monthlyPrice, description, features_json AS features,
                 max_shops AS maxShops, max_users AS maxUsers
          FROM plans WHERE active = 1 ORDER BY sort_order
        `).all().map((plan) => ({ ...normalizeRow(plan), features: JSON.parse(plan.features) }));
        return json(response, 200, {
          plans,
          contact: {
            phone: process.env.CAISSTY_CONTACT_PHONE ?? '+216 XX XXX XXX',
            email: process.env.CAISSTY_CONTACT_EMAIL ?? 'contact@caissty.tn',
          },
        });
      }

      if (request.method === 'POST' && url.pathname === '/api/setup') {
        return await handleSetup(db, request, response);
      }

      if (request.method === 'POST' && url.pathname === '/api/auth/badge') {
        return await handleBadgeLogin(db, request, response);
      }

      if (request.method === 'GET' && url.pathname === '/api/public/trends') {
        return handleRegionalTrends(db, response);
      }

      if (['POST', 'DELETE'].includes(request.method) && /^\/api\/employees\/[a-f0-9-]+\/badge$/.test(url.pathname)) {
        const actor = requireRole(authenticate(db, request), ['owner']);
        const id = url.pathname.split('/')[3];
        const employee = db.prepare(`
          SELECT u.id FROM users u JOIN memberships m ON m.user_id = u.id
          WHERE u.id = ? AND m.organization_id = ? AND m.role = 'cashier' AND u.active = 1
        `).get(id, actor.organization_id);
        if (!employee) throw httpError(404, 'Compte employé introuvable.');
        if (request.method === 'DELETE') {
          db.prepare('DELETE FROM staff_badges WHERE user_id = ?').run(id);
          return json(response, 200, { ok: true });
        }
        return json(response, 201, issueBadge(db, id));
      }

      if (request.method === 'POST' && url.pathname === '/api/auth/login') {
        return await handleLogin(db, request, response);
      }

      if (request.method === 'POST' && url.pathname === '/api/auth/logout') {
        const actor = authenticate(db, request);
        db.prepare('DELETE FROM sessions WHERE token_hash = ?').run(actor.tokenHash);
        return json(response, 200, { ok: true });
      }

      if (request.method === 'GET' && url.pathname === '/api/me') {
        const actor = authenticate(db, request);
        return json(response, 200, {
          user: publicActor(actor),
          subscription: subscriptionForOrganization(db, actor.organization_id),
        });
      }

      if (request.method === 'GET' && url.pathname === '/api/subscription') {
        const actor = authenticate(db, request);
        const subscription = subscriptionForOrganization(db, actor.organization_id);
        const payments = db.prepare(`
          SELECT id, amount, currency, due_at AS dueAt, paid_at AS paidAt, status, label
          FROM subscription_payments WHERE organization_id = ?
          ORDER BY due_at DESC LIMIT 12
        `).all(actor.organization_id);
        return json(response, 200, { subscription, payments: normalizeRows(payments) });
      }

      if (request.method === 'GET' && url.pathname === '/api/profile') {
        return handleProfile(db, authenticate(db, request), response);
      }

      if (request.method === 'POST' && url.pathname === '/api/shops') {
        return await saveShop(db, requireRole(authenticate(db, request), ['owner']), request, response);
      }

      const shopRoute = /^\/api\/shops\/([a-z0-9-]+)\/(location|trends)$/.exec(url.pathname);
      if (shopRoute && request.method === 'PUT' && shopRoute[2] === 'location') {
        return await saveShop(db, requireRole(authenticate(db, request), ['owner']), request, response, shopRoute[1]);
      }
      if (shopRoute && request.method === 'GET' && shopRoute[2] === 'trends') {
        return handleNearbyTrends(db, authenticate(db, request), shopRoute[1], response);
      }

      if (request.method === 'GET' && url.pathname === '/api/employees') {
        const actor = requireRole(authenticate(db, request), ['owner', 'manager']);
        const rows = db.prepare(`
          SELECT u.id, u.email, u.display_name AS displayName, u.active,
                 m.role, m.shop_id AS shopId, s.name AS shopName
          FROM memberships m
          JOIN users u ON u.id = m.user_id
          LEFT JOIN shops s ON s.id = m.shop_id
          WHERE m.organization_id = ? AND (? = 'owner' OR m.shop_id = ?)
          ORDER BY m.role, u.display_name
        `).all(actor.organization_id, actor.role, actor.shop_id);
        return json(response, 200, { employees: normalizeRows(rows) });
      }

      if (request.method === 'POST' && url.pathname === '/api/employees') {
        const actor = requireRole(authenticate(db, request), ['owner']);
        return await handleCreateEmployee(db, actor, request, response);
      }

      if (request.method === 'POST' && url.pathname === '/api/sync/sales') {
        const actor = authenticate(db, request);
        return await handleSalesSync(db, actor, request, response);
      }

      if (request.method === 'GET' && url.pathname === '/api/dashboard') {
        const actor = requireRole(authenticate(db, request), ['owner', 'manager']);
        const subscription = requireActiveSubscription(db, actor.organization_id);
        return handleDashboard(db, actor, subscription, url, response);
      }

      if (request.method === 'GET' && !url.pathname.startsWith('/api/')) {
        return await serveStatic(url.pathname, response);
      }

      return json(response, 404, { error: 'Route introuvable.' });
    } catch (error) {
      const status = error.statusCode ?? 500;
      if (status >= 500) console.error(error);
      return json(response, status, { error: status >= 500 ? 'Erreur interne.' : error.message });
    }
  });

  return { server, db };
}

async function handleSetup(db, request, response) {
  const count = Number(db.prepare('SELECT COUNT(*) AS count FROM users').get().count);
  if (count > 0) throw httpError(409, 'Le serveur est déjà configuré.');
  const body = await readJson(request);
  requireText(body.businessName, 'Nom de l’entreprise');
  requireText(body.shopName, 'Nom du magasin');
  requireText(body.region, 'Région');
  requireEmail(body.ownerEmail);
  requireText(body.ownerName, 'Nom du propriétaire');

  const now = new Date().toISOString();
  const organizationId = randomUUID();
  const shopId = randomUUID();
  const userId = randomUUID();
  const passwordHash = hashPassword(body.password);
  const location = body.latitude != null || body.longitude != null ? coordinates(body) : null;

  transaction(db, () => {
    db.prepare('INSERT INTO organizations VALUES (?, ?, ?)')
      .run(organizationId, body.businessName.trim(), now);
    db.prepare('INSERT INTO shops VALUES (?, ?, ?, ?, ?)')
      .run(shopId, organizationId, body.shopName.trim(), body.region.trim(), now);
    if (location) saveShopLocation(db, shopId, location);
    db.prepare('INSERT INTO users VALUES (?, ?, ?, ?, 1, ?)')
      .run(userId, body.ownerEmail.trim().toLowerCase(), body.ownerName.trim(), passwordHash, now);
    db.prepare('INSERT INTO memberships VALUES (?, ?, ?, ?)')
      .run(userId, organizationId, shopId, 'owner');
  });

  return json(response, 201, { ok: true, organizationId, shopId });
}

async function handleLogin(db, request, response) {
  const body = await readJson(request);
  requireEmail(body.email);
  const row = db.prepare(`
    SELECT u.id, u.email, u.display_name, u.password_hash, u.active,
           m.organization_id, m.shop_id, m.role, o.name AS organization_name,
           s.name AS shop_name
    FROM users u
    JOIN memberships m ON m.user_id = u.id
    JOIN organizations o ON o.id = m.organization_id
    LEFT JOIN shops s ON s.id = m.shop_id
    WHERE u.email = ? COLLATE NOCASE
    LIMIT 1
  `).get(body.email.trim());
  if (!row || !row.active || !verifyPassword(body.password ?? '', row.password_hash)) {
    throw httpError(401, 'Email ou mot de passe incorrect.');
  }

  return json(response, 200, issueSession(db, row));
}

function issueSession(db, row) {
  const token = createSessionToken();
  const now = new Date();
  const expires = new Date(now.getTime() + 30 * DAY_MS);
  db.prepare('DELETE FROM sessions WHERE expires_at < ?').run(now.toISOString());
  db.prepare('INSERT INTO sessions VALUES (?, ?, ?, ?)')
    .run(hashToken(token), row.id, now.toISOString(), expires.toISOString());

  return { token, expiresAt: expires.toISOString(), user: publicActor(row) };
}

async function handleCreateEmployee(db, actor, request, response) {
  const body = await readJson(request);
  const generated = 'firstName' in body || 'lastName' in body;
  const firstName = generated ? requireText(body.firstName, 'Prénom') : '';
  const lastName = generated ? requireText(body.lastName, 'Nom') : '';
  if (firstName.length > 80 || lastName.length > 80) throw httpError(400, 'Nom trop long.');
  const displayName = generated ? firstName + ' ' + lastName : requireText(body.displayName, 'Nom');
  const email = generated ? 'staff-' + randomBytes(8).toString('hex') + '@caissty.invalid' : body.email;
  requireEmail(email);
  const password = generated ? randomBytes(15).toString('base64url') : body.password;
  const role = !generated && body.role === 'manager' ? 'manager' : 'cashier';
  const shopId = body.shopId ?? actor.shop_id;
  const shop = db.prepare('SELECT id FROM shops WHERE id = ? AND organization_id = ?')
    .get(shopId, actor.organization_id);
  if (!shop) throw httpError(400, 'Magasin invalide.');

  const userId = randomUUID();
  const now = new Date().toISOString();
  let badge;
  try {
    transaction(db, () => {
      db.prepare('INSERT INTO users VALUES (?, ?, ?, ?, 1, ?)')
        .run(userId, email.trim().toLowerCase(), displayName, hashPassword(password), now);
      db.prepare('INSERT INTO memberships VALUES (?, ?, ?, ?)')
        .run(userId, actor.organization_id, shopId, role);
      if (generated) badge = issueBadge(db, userId);
    });
  } catch (error) {
    if (String(error.message).includes('UNIQUE')) throw httpError(409, 'Cet email existe déjà.');
    throw error;
  }
  return json(response, 201, { id: userId, role, ...(generated && { displayName, email, password, ...badge }) });
}


// Code 128 B symbol widths, including the stop symbol.
const badgePatterns = '212222 222122 222221 121223 121322 131222 122213 122312 132212 221213 221312 231212 112232 122132 122231 113222 123122 123221 223211 221132 221231 213212 223112 312131 311222 321122 321221 312212 322112 322211 212123 212321 232121 111323 131123 131321 112313 132113 132311 211313 231113 231311 112133 112331 132131 113123 113321 133121 313121 211331 231131 213113 213311 213131 311123 311321 331121 312113 312311 332111 314111 221411 431111 111224 111422 121124 121421 141122 141221 112214 112412 122114 122411 142112 142211 241211 221114 413111 241112 134111 111242 121142 121241 114212 124112 124211 411212 421112 421211 212141 214121 412121 111143 111341 131141 114113 114311 411113 411311 113141 114131 311141 411131 211412 211214 211232 2331112'.split(' ');

function issueBadge(db, userId) {
  const badgeCode = 'CS-' + randomBytes(16).toString('base64url');
  db.prepare(`
    INSERT INTO staff_badges (user_id, code_hash, expires_at) VALUES (?, ?, '')
    ON CONFLICT(user_id) DO UPDATE SET code_hash = excluded.code_hash, expires_at = excluded.expires_at
  `).run(userId, hashToken(badgeCode));
  const symbols = [104, ...Array.from(badgeCode, (character) => character.charCodeAt(0) - 32)];
  const checksum = symbols.reduce((total, symbol, position) => total + symbol * (position || 1), 0);
  symbols.push(checksum % 103, 106);
  return { badgeCode, badgeBars: symbols.map((symbol) => badgePatterns[symbol]).join(' ') };
}

async function handleBadgeLogin(db, request, response) {
  const { code } = await readJson(request);
  if (typeof code !== 'string' || !/^CS-[A-Za-z0-9_-]{22}$/.test(code)) {
    throw httpError(401, 'Badge invalide ou désactivé.');
  }
  const session = transaction(db, () => {
    const hash = hashToken(code);
    const row = db.prepare(`
      SELECT u.id, u.email, u.display_name, m.organization_id, m.shop_id,
             m.role, o.name AS organization_name, s.name AS shop_name
      FROM staff_badges b JOIN users u ON u.id = b.user_id
      JOIN memberships m ON m.user_id = u.id
      JOIN organizations o ON o.id = m.organization_id
      JOIN shops s ON s.id = m.shop_id
      WHERE b.code_hash = ? AND u.active = 1 AND m.role = 'cashier'
    `).get(hash);
    if (!row) throw httpError(401, 'Badge invalide ou désactivé.');
    return issueSession(db, row);
  });
  return json(response, 200, session);
}


function coordinates(body) {
  const { latitude, longitude } = body;
  if (!Number.isFinite(latitude) || Math.abs(latitude) > 90 ||
      !Number.isFinite(longitude) || Math.abs(longitude) > 180) {
    throw httpError(400, 'Position GPS invalide.');
  }
  return { latitude, longitude };
}

function saveShopLocation(db, shopId, location) {
  db.prepare(`
    INSERT INTO shop_locations VALUES (?, ?, ?)
    ON CONFLICT(shop_id) DO UPDATE SET latitude = excluded.latitude, longitude = excluded.longitude
  `).run(shopId, location.latitude, location.longitude);
}

function shopsForActor(db, actor) {
  return normalizeRows(db.prepare(`
    SELECT s.id, s.name, s.region, CASE WHEN g.shop_id IS NULL THEN 0 ELSE 1 END AS located
    FROM shops s LEFT JOIN shop_locations g ON g.shop_id = s.id
    WHERE s.organization_id = ? AND (? = 'owner' OR s.id = ?) ORDER BY s.name
  `).all(actor.organization_id, actor.role, actor.shop_id));
}

function handleProfile(db, actor, response) {
  const shops = shopsForActor(db, actor);
  const team = db.prepare(`
    SELECT u.display_name AS displayName, m.role, m.shop_id AS shopId
    FROM memberships m JOIN users u ON u.id = m.user_id
    WHERE m.organization_id = ? AND u.active = 1 AND u.id <> ?
      AND (m.role = 'owner' OR ? = 'owner' OR m.shop_id = ?)
    ORDER BY m.role, u.display_name
  `).all(actor.organization_id, actor.id, actor.role, actor.shop_id);
  return json(response, 200, { user: publicActor(actor), shops, team: normalizeRows(team) });
}

async function saveShop(db, actor, request, response, existingId) {
  const body = await readJson(request);
  const location = coordinates(body);
  const id = existingId ?? randomUUID();
  if (existingId) {
    if (!shopsForActor(db, actor).some((shop) => shop.id === id)) throw httpError(404, 'Magasin introuvable.');
    saveShopLocation(db, id, location);
  } else {
    const name = requireText(body.name, 'Nom du magasin');
    const region = requireText(body.region, 'Région');
    transaction(db, () => {
      db.prepare('INSERT INTO shops VALUES (?, ?, ?, ?, ?)').run(id, actor.organization_id, name, region, new Date().toISOString());
      saveShopLocation(db, id, location);
    });
  }
  return json(response, existingId ? 200 : 201, { id });
}

function handleNearbyTrends(db, actor, id, response) {
  if (!shopsForActor(db, actor).some((shop) => shop.id === id)) throw httpError(404, 'Magasin introuvable.');
  const origin = db.prepare('SELECT latitude, longitude FROM shop_locations WHERE shop_id = ?').get(id);
  const radiusKm = 10;
  if (!origin) return json(response, 200, { radiusKm, located: false, products: [] });
  const radians = (degrees) => degrees * Math.PI / 180;
  const nearby = db.prepare('SELECT * FROM shop_locations').all().filter((shop) => {
    const a = Math.sin(radians(shop.latitude - origin.latitude) / 2) ** 2
      + Math.cos(radians(origin.latitude)) * Math.cos(radians(shop.latitude))
      * Math.sin(radians(shop.longitude - origin.longitude) / 2) ** 2;
    return 12742 * Math.asin(Math.min(1, Math.sqrt(a))) <= radiusKm;
  }).map((shop) => shop.shop_id);
  const products = db.prepare(`
    SELECT min(l.product_name) AS productName,
           row_number() OVER (ORDER BY sum(l.quantity) DESC, l.barcode) AS rank
    FROM sale_lines l JOIN sales s ON s.id = l.sale_id
    WHERE s.shop_id IN (SELECT value FROM json_each(?))
      AND s.sold_at >= date('now', '-6 days', 'weekday 1', '-7 days')
      AND s.sold_at < date('now', '-6 days', 'weekday 1')
    GROUP BY l.barcode HAVING count(DISTINCT s.organization_id) >= 3
    ORDER BY rank LIMIT 5
  `).all(JSON.stringify(nearby));
  return json(response, 200, { radiusKm, located: true, products: normalizeRows(products) });
}

function handleRegionalTrends(db, response) {
  const rows = db.prepare(`
    WITH product_totals AS (
      SELECT lower(trim(sh.region)) AS area, min(trim(sh.region)) AS region, l.barcode,
             min(l.product_name) AS productName, sum(l.quantity) AS units
      FROM sale_lines l JOIN sales s ON s.id = l.sale_id JOIN shops sh ON sh.id = s.shop_id
      WHERE s.sold_at >= date('now', '-6 days', 'weekday 1', '-7 days')
        AND s.sold_at < date('now', '-6 days', 'weekday 1')
      GROUP BY area, l.barcode
      HAVING count(DISTINCT s.organization_id) >= 3
    ), ranked AS (
      SELECT region, productName, row_number() OVER (PARTITION BY area ORDER BY units DESC, barcode) AS rank
      FROM product_totals
    )
    SELECT region, productName, rank FROM ranked WHERE rank <= 5 ORDER BY region, rank
  `).all();
  return json(response, 200, { products: normalizeRows(rows) });
}

async function handleSalesSync(db, actor, request, response) {
  const body = await readJson(request, 1_000_000);
  requireText(body.deviceId, 'Identifiant de l’appareil');
  if (!Array.isArray(body.sales) || body.sales.length === 0 || body.sales.length > 100) {
    throw httpError(400, 'Le lot doit contenir entre 1 et 100 ventes.');
  }
  const shopId = actor.shop_id;
  if (!shopId) throw httpError(400, 'Aucun magasin associé à cet utilisateur.');

  let inserted = 0;
  let duplicates = 0;
  const acceptedIds = [];
  transaction(db, () => {
    for (const sale of body.sales) {
      validateSale(sale);
      const lines = sale.lines.map((line) => ({
        barcode: requireText(line.barcode, 'Code-barres'),
        productName: requireText(line.productName, 'Produit'),
        quantity: positiveInteger(line.quantity, 'Quantité'),
        unitPrice: nonNegativeNumber(line.unitPrice, 'Prix'),
      }));
      const total = money(lines.reduce((sum, line) => sum + line.quantity * line.unitPrice, 0));
      const result = db.prepare(`
        INSERT OR IGNORE INTO sales
          (id, organization_id, shop_id, employee_id, device_id, sold_at, payment_method, total, received_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
      `).run(
        sale.id,
        actor.organization_id,
        shopId,
        actor.id,
        body.deviceId.trim(),
        new Date(sale.soldAt).toISOString(),
        String(sale.paymentMethod ?? 'CASH').slice(0, 30),
        total,
        new Date().toISOString(),
      );
      if (Number(result.changes) === 0) {
        duplicates += 1;
      } else {
        inserted += 1;
        const insertLine = db.prepare(`
          INSERT INTO sale_lines (sale_id, barcode, product_name, quantity, unit_price, subtotal)
          VALUES (?, ?, ?, ?, ?, ?)
        `);
        for (const line of lines) {
          insertLine.run(
            sale.id,
            line.barcode,
            line.productName,
            line.quantity,
            line.unitPrice,
            money(line.quantity * line.unitPrice),
          );
        }
      }
      acceptedIds.push(sale.id);
    }
  });

  return json(response, 200, { inserted, duplicates, acceptedIds, serverTime: new Date().toISOString() });
}

function handleDashboard(db, actor, subscription, url, response) {
  const days = Math.min(90, Math.max(1, Number(url.searchParams.get('days') ?? 7)));
  const since = new Date(Date.now() - (days - 1) * DAY_MS);
  since.setHours(0, 0, 0, 0);
  const shopClause = actor.role === 'owner' ? '' : ' AND shop_id = ?';
  const lineShopClause = actor.role === 'owner' ? '' : ' AND s.shop_id = ?';
  const parameters = actor.role === 'owner'
    ? [actor.organization_id, since.toISOString()]
    : [actor.organization_id, since.toISOString(), actor.shop_id];

  const summary = db.prepare(`
    SELECT COUNT(*) AS saleCount, COALESCE(SUM(total), 0) AS revenue,
           COALESCE(AVG(total), 0) AS averageBasket
    FROM sales WHERE organization_id = ? AND sold_at >= ? ${shopClause}
  `).get(...parameters);
  const topProducts = db.prepare(`
    SELECT sl.barcode, sl.product_name AS productName,
           SUM(sl.quantity) AS quantity, ROUND(SUM(sl.subtotal), 3) AS revenue
    FROM sale_lines sl JOIN sales s ON s.id = sl.sale_id
    WHERE s.organization_id = ? AND s.sold_at >= ? ${lineShopClause}
    GROUP BY sl.barcode, sl.product_name
    ORDER BY quantity DESC, revenue DESC LIMIT 8
  `).all(...parameters);
  const employeeParameters = actor.role === 'owner'
    ? [since.toISOString(), actor.organization_id]
    : [since.toISOString(), actor.organization_id, actor.shop_id];
  const employeeShopClause = actor.role === 'owner' ? '' : ' AND m.shop_id = ?';
  const employees = db.prepare(`
    SELECT u.id, u.display_name AS displayName, COUNT(s.id) AS saleCount,
           ROUND(COALESCE(SUM(s.total), 0), 3) AS revenue
    FROM memberships m JOIN users u ON u.id = m.user_id
    LEFT JOIN sales s ON s.employee_id = u.id AND s.sold_at >= ?
                       AND s.organization_id = m.organization_id
    WHERE m.organization_id = ? ${employeeShopClause}
    GROUP BY u.id, u.display_name ORDER BY revenue DESC
  `).all(...employeeParameters);
  const daily = db.prepare(`
    SELECT substr(sold_at, 1, 10) AS day, COUNT(*) AS saleCount,
           ROUND(SUM(total), 3) AS revenue
    FROM sales WHERE organization_id = ? AND sold_at >= ? ${shopClause}
    GROUP BY substr(sold_at, 1, 10) ORDER BY day
  `).all(...parameters);

  return json(response, 200, {
    periodDays: days,
    summary: normalizeRow(summary),
    topProducts: normalizeRows(topProducts),
    employees: subscription.entitlements.employeeAnalytics ? normalizeRows(employees) : [],
    daily: normalizeRows(daily),
    entitlements: subscription.entitlements,
    lockedFeatures: subscription.entitlements.employeeAnalytics ? [] : ['employeeAnalytics'],
  });
}

function subscriptionForOrganization(db, organizationId) {
  const row = db.prepare(`
    SELECT s.id, s.status, s.current_period_start AS currentPeriodStart,
           s.current_period_end AS currentPeriodEnd, s.next_billing_date AS nextBillingDate,
           s.cancel_at_period_end AS cancelAtPeriodEnd, p.code AS planCode, p.name AS planName,
           p.monthly_price AS monthlyPrice, p.max_shops AS maxShops, p.max_users AS maxUsers,
           p.employee_analytics AS employeeAnalytics, p.advanced_analytics AS advancedAnalytics
    FROM subscriptions s JOIN plans p ON p.code = s.plan_code
    WHERE s.organization_id = ? LIMIT 1
  `).get(organizationId);
  if (!row) {
    return {
      status: 'inactive',
      accessGranted: false,
      planCode: null,
      planName: null,
      entitlements: { employeeAnalytics: false, advancedAnalytics: false },
    };
  }
  const normalized = normalizeRow(row);
  const accessGranted = ['active', 'trialing'].includes(normalized.status)
    && Date.parse(normalized.currentPeriodEnd) > Date.now();
  return {
    ...normalized,
    accessGranted,
    cancelAtPeriodEnd: Boolean(normalized.cancelAtPeriodEnd),
    entitlements: {
      maxShops: normalized.maxShops,
      maxUsers: normalized.maxUsers,
      employeeAnalytics: Boolean(normalized.employeeAnalytics),
      advancedAnalytics: Boolean(normalized.advancedAnalytics),
    },
  };
}

function requireActiveSubscription(db, organizationId) {
  const subscription = subscriptionForOrganization(db, organizationId);
  if (!subscription.accessGranted) {
    throw httpError(402, 'Un abonnement actif est nécessaire pour consulter ces données.');
  }
  return subscription;
}

function authenticate(db, request) {
  const header = request.headers.authorization ?? '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : '';
  if (!token) throw httpError(401, 'Authentification nécessaire.');
  const tokenHash = hashToken(token);
  const actor = db.prepare(`
    SELECT u.id, u.email, u.display_name, u.active, m.organization_id,
           m.shop_id, m.role, o.name AS organization_name, s.name AS shop_name
    FROM sessions session
    JOIN users u ON u.id = session.user_id
    JOIN memberships m ON m.user_id = u.id
    JOIN organizations o ON o.id = m.organization_id
    LEFT JOIN shops s ON s.id = m.shop_id
    WHERE session.token_hash = ? AND session.expires_at > ? LIMIT 1
  `).get(tokenHash, new Date().toISOString());
  if (!actor || !actor.active) throw httpError(401, 'Session expirée.');
  return { ...actor, tokenHash };
}

function requireRole(actor, roles) {
  if (!roles.includes(actor.role)) throw httpError(403, 'Permission insuffisante.');
  return actor;
}

async function serveStatic(pathname, response) {
  const files = {
    '/': ['index.html', 'text/html; charset=utf-8'],
    '/index.html': ['index.html', 'text/html; charset=utf-8'],
    '/remboursements.html': ['remboursements.html', 'text/html; charset=utf-8'],
    '/confidentialite.html': ['confidentialite.html', 'text/html; charset=utf-8'],
    '/conditions.html': ['conditions.html', 'text/html; charset=utf-8'],
    '/cookies.html': ['cookies.html', 'text/html; charset=utf-8'],
    '/hero-film.js': ['hero-film.js', 'text/javascript; charset=utf-8'],
    '/app.js': ['app.js', 'text/javascript; charset=utf-8'],
    '/styles.css': ['styles.css', 'text/css; charset=utf-8'],
  };
  const filmAsset = /^\/hero-film\/(?:[0-3][0-9]|poster)\.webp$/.test(pathname);
  const entry = filmAsset ? [pathname.slice(1), 'image/webp'] : files[pathname];
  if (!entry) return json(response, 404, { error: 'Fichier introuvable.' });
  const content = await readFile(join(publicDirectory, entry[0]));
  response.writeHead(200, { 'Content-Type': entry[1], 'Cache-Control': 'no-store' });
  response.end(content);
}

function publicActor(actor) {
  return {
    id: actor.id,
    email: actor.email,
    displayName: actor.display_name,
    role: actor.role,
    organizationId: actor.organization_id,
    organizationName: actor.organization_name,
    shopId: actor.shop_id,
    shopName: actor.shop_name,
  };
}

async function readJson(request, maximumBytes = 100_000) {
  let size = 0;
  const chunks = [];
  for await (const chunk of request) {
    size += chunk.length;
    if (size > maximumBytes) throw httpError(413, 'Requête trop volumineuse.');
    chunks.push(chunk);
  }
  try {
    return JSON.parse(Buffer.concat(chunks).toString('utf8') || '{}');
  } catch {
    throw httpError(400, 'JSON invalide.');
  }
}

function validateSale(sale) {
  requireText(sale.id, 'Identifiant de vente');
  if (sale.id.length > 100) throw httpError(400, 'Identifiant de vente invalide.');
  if (Number.isNaN(Date.parse(sale.soldAt))) throw httpError(400, 'Date de vente invalide.');
  if (!Array.isArray(sale.lines) || sale.lines.length === 0 || sale.lines.length > 200) {
    throw httpError(400, 'Une vente doit contenir entre 1 et 200 lignes.');
  }
}

function requireText(value, label) {
  if (typeof value !== 'string' || !value.trim()) throw httpError(400, `${label} obligatoire.`);
  if (value.length > 300) throw httpError(400, `${label} trop long.`);
  return value.trim();
}

function requireEmail(value) {
  if (typeof value !== 'string' || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) {
    throw httpError(400, 'Adresse email invalide.');
  }
}

function positiveInteger(value, label) {
  const number = Number(value);
  if (!Number.isInteger(number) || number <= 0 || number > 100_000) {
    throw httpError(400, `${label} invalide.`);
  }
  return number;
}

function nonNegativeNumber(value, label) {
  const number = Number(value);
  if (!Number.isFinite(number) || number < 0 || number > 1_000_000) {
    throw httpError(400, `${label} invalide.`);
  }
  return number;
}

function money(value) {
  return Math.round((value + Number.EPSILON) * 1000) / 1000;
}

function transaction(db, action) {
  db.exec('BEGIN IMMEDIATE');
  try {
    const result = action();
    db.exec('COMMIT');
    return result;
  } catch (error) {
    db.exec('ROLLBACK');
    throw error;
  }
}

function normalizeRows(rows) {
  return rows.map(normalizeRow);
}

function normalizeRow(row) {
  return Object.fromEntries(Object.entries(row).map(([key, value]) => [
    key,
    typeof value === 'bigint' ? Number(value) : value,
  ]));
}

function addCorsHeaders(response, origin) {
  response.setHeader('Access-Control-Allow-Origin', origin);
  response.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');
  response.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, DELETE, OPTIONS');
}

function json(response, status, payload) {
  response.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
  response.end(JSON.stringify(payload));
}

function end(response, status) {
  response.writeHead(status);
  response.end();
}

function httpError(statusCode, message) {
  return Object.assign(new Error(message), { statusCode });
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const port = Number(process.env.CAISSTY_PORT ?? 8787);
  const host = process.env.CAISSTY_HOST ?? '0.0.0.0';
  const { server } = createCaisstyServer();
  server.listen(port, host, () => {
    console.log(`Caissty backend: http://localhost:${port}`);
    console.log('Le téléphone doit utiliser l’adresse IPv4 de ce PC sur le même Wi-Fi.');
  });
}
