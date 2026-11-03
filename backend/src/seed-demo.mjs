import { randomUUID } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { openDatabase } from './database.mjs';
import { hashPassword } from './security.mjs';

const moduleDirectory = dirname(fileURLToPath(import.meta.url));
const databasePath = process.env.CAISSTY_DB ?? join(moduleDirectory, '..', 'data', 'caissty.db');
const db = openDatabase(databasePath);
const existing = Number(db.prepare('SELECT COUNT(*) AS count FROM users').get().count);

if (existing === 0) {
const ids = {
  organization: randomUUID(),
  shop: randomUUID(),
  owner: randomUUID(),
  cashier: randomUUID(),
};
const now = new Date().toISOString();

db.exec('BEGIN IMMEDIATE');
try {
  db.prepare('INSERT INTO organizations VALUES (?, ?, ?)')
    .run(ids.organization, 'Caissty Démo', now);
  db.prepare('INSERT INTO shops VALUES (?, ?, ?, ?, ?)')
    .run(ids.shop, ids.organization, 'Épicerie Ariana', 'Ariana', now);
  db.prepare('INSERT INTO users VALUES (?, ?, ?, ?, 1, ?)')
    .run(ids.owner, 'boss@caissty.local', 'Mohamed (Propriétaire)', hashPassword('CaisstyDemo2026!'), now);
  db.prepare('INSERT INTO users VALUES (?, ?, ?, ?, 1, ?)')
    .run(ids.cashier, 'cashier@caissty.local', 'Amira (Caissière)', hashPassword('CaisstyDemo2026!'), now);
  db.prepare('INSERT INTO memberships VALUES (?, ?, ?, ?)')
    .run(ids.owner, ids.organization, ids.shop, 'owner');
  db.prepare('INSERT INTO memberships VALUES (?, ?, ?, ?)')
    .run(ids.cashier, ids.organization, ids.shop, 'cashier');

  const products = [
    ['6194000000011', 'Natilait Yaourt Vanille', 0.750],
    ['6194000000028', 'Natilait Yaourt Fraise', 0.750],
    ['6194000000035', 'Eau 1.5 L', 0.900],
    ['6194000000042', 'Jus Orange 1 L', 3.600],
    ['6194000000059', 'Cake Chocolat', 1.500],
  ];
  const insertSale = db.prepare(`
    INSERT INTO sales VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const insertLine = db.prepare(`
    INSERT INTO sale_lines (sale_id, barcode, product_name, quantity, unit_price, subtotal)
    VALUES (?, ?, ?, ?, ?, ?)
  `);

  for (let day = 13; day >= 0; day -= 1) {
    const salesToday = 5 + ((day * 7) % 9);
    for (let index = 0; index < salesToday; index += 1) {
      const saleId = randomUUID();
      const employeeId = index % 4 === 0 ? ids.owner : ids.cashier;
      const soldAt = new Date(Date.now() - day * 86_400_000 + index * 1_900_000).toISOString();
      const chosen = [products[(day + index) % products.length]];
      if (index % 2 === 0) chosen.push(products[(day + index + 2) % products.length]);
      let total = 0;
      const lines = chosen.map((product, lineIndex) => {
        const quantity = 1 + ((day + index + lineIndex) % 3);
        const subtotal = Math.round(quantity * product[2] * 1000) / 1000;
        total += subtotal;
        return { product, quantity, subtotal };
      });
      insertSale.run(
        saleId,
        ids.organization,
        ids.shop,
        employeeId,
        'demo-pc',
        soldAt,
        'CASH',
        Math.round(total * 1000) / 1000,
        now,
      );
      for (const line of lines) {
        insertLine.run(saleId, line.product[0], line.product[1], line.quantity, line.product[2], line.subtotal);
      }
    }
  }
  db.exec('COMMIT');
} catch (error) {
  db.exec('ROLLBACK');
  throw error;
}
}

const demoOrganization = db.prepare("SELECT id FROM organizations WHERE name = 'Caissty Démo' LIMIT 1").get();
if (demoOrganization) {
  const subscriptionId = randomUUID();
  const periodStart = new Date();
  const periodEnd = addMonths(periodStart, 1);
  db.prepare(`
    INSERT OR IGNORE INTO subscriptions
      (id, organization_id, plan_code, status, current_period_start, current_period_end,
       next_billing_date, cancel_at_period_end, created_at)
    VALUES (?, ?, 'pro', 'active', ?, ?, ?, 0, ?)
  `).run(
    subscriptionId,
    demoOrganization.id,
    periodStart.toISOString(),
    periodEnd.toISOString(),
    periodEnd.toISOString(),
    periodStart.toISOString(),
  );
  const subscription = db.prepare('SELECT id FROM subscriptions WHERE organization_id = ?')
    .get(demoOrganization.id);
  const insertPayment = db.prepare(`
    INSERT OR IGNORE INTO subscription_payments
      (id, organization_id, subscription_id, amount, currency, due_at, paid_at, status, label, created_at)
    VALUES (?, ?, ?, 59, 'TND', ?, ?, ?, ?, ?)
  `);
  const paidDate = addMonths(periodStart, -1);
  insertPayment.run(
    `demo-paid-${demoOrganization.id}`,
    demoOrganization.id,
    subscription.id,
    paidDate.toISOString(),
    paidDate.toISOString(),
    'paid',
    'Abonnement Pro — mois précédent',
    periodStart.toISOString(),
  );
  for (let month = 1; month <= 3; month += 1) {
    const dueDate = addMonths(periodStart, month);
    insertPayment.run(
      `demo-future-${month}-${demoOrganization.id}`,
      demoOrganization.id,
      subscription.id,
      dueDate.toISOString(),
      null,
      'scheduled',
      `Abonnement Pro — échéance ${month}`,
      periodStart.toISOString(),
    );
  }
}

if (!db.prepare("SELECT id FROM users WHERE email = 'visitor@caissty.local'").get()) {
  const organizationId = randomUUID();
  const shopId = randomUUID();
  const userId = randomUUID();
  const createdAt = new Date().toISOString();
  db.exec('BEGIN IMMEDIATE');
  try {
    db.prepare('INSERT INTO organizations VALUES (?, ?, ?)')
      .run(organizationId, 'Commerce Sans Abonnement', createdAt);
    db.prepare('INSERT INTO shops VALUES (?, ?, ?, ?, ?)')
      .run(shopId, organizationId, 'Magasin découverte', 'Ariana', createdAt);
    db.prepare('INSERT INTO users VALUES (?, ?, ?, ?, 1, ?)')
      .run(userId, 'visitor@caissty.local', 'Compte découverte', hashPassword('CaisstyDemo2026!'), createdAt);
    db.prepare('INSERT INTO memberships VALUES (?, ?, ?, ?)')
      .run(userId, organizationId, shopId, 'owner');
    db.exec('COMMIT');
  } catch (error) {
    db.exec('ROLLBACK');
    throw error;
  }
}

db.close();

console.log('Démonstration Caissty créée.');
console.log('Propriétaire : boss@caissty.local');
console.log('Mot de passe : CaisstyDemo2026!');
console.log('Sans abonnement : visitor@caissty.local');
console.log('Mot de passe : CaisstyDemo2026!');

function addMonths(date, months) {
  const result = new Date(date);
  result.setMonth(result.getMonth() + months);
  return result;
}
console.log('Caissière : cashier@caissty.local');
console.log('Mot de passe : CaisstyDemo2026!');
