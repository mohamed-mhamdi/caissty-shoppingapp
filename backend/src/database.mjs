import { mkdirSync } from 'node:fs';
import { dirname } from 'node:path';
import { DatabaseSync } from 'node:sqlite';

export function openDatabase(databasePath) {
  if (databasePath !== ':memory:') mkdirSync(dirname(databasePath), { recursive: true });
  const db = new DatabaseSync(databasePath, { timeout: 5000 });
  db.exec('PRAGMA foreign_keys = ON;');
  if (databasePath !== ':memory:') db.exec('PRAGMA journal_mode = WAL;');
  migrate(db);
  return db;
}

function migrate(db) {
  db.exec(`
    CREATE TABLE IF NOT EXISTS organizations (
      id TEXT PRIMARY KEY,
      name TEXT NOT NULL,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS shops (
      id TEXT PRIMARY KEY,
      organization_id TEXT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
      name TEXT NOT NULL,
      region TEXT NOT NULL,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS shop_locations (
      shop_id TEXT PRIMARY KEY REFERENCES shops(id) ON DELETE CASCADE,
      latitude REAL NOT NULL,
      longitude REAL NOT NULL
    );

    CREATE TABLE IF NOT EXISTS users (
      id TEXT PRIMARY KEY,
      email TEXT NOT NULL UNIQUE COLLATE NOCASE,
      display_name TEXT NOT NULL,
      password_hash TEXT NOT NULL,
      active INTEGER NOT NULL DEFAULT 1,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS memberships (
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      organization_id TEXT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
      shop_id TEXT REFERENCES shops(id) ON DELETE SET NULL,
      role TEXT NOT NULL CHECK(role IN ('owner', 'manager', 'cashier')),
      PRIMARY KEY (user_id, organization_id)
    );

    CREATE TABLE IF NOT EXISTS sessions (
      token_hash TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      created_at TEXT NOT NULL,
      expires_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS staff_badges (
      user_id TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
      code_hash TEXT NOT NULL UNIQUE,
      expires_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS plans (
      code TEXT PRIMARY KEY,
      name TEXT NOT NULL,
      monthly_price REAL NOT NULL,
      description TEXT NOT NULL,
      features_json TEXT NOT NULL,
      max_shops INTEGER NOT NULL,
      max_users INTEGER NOT NULL,
      employee_analytics INTEGER NOT NULL DEFAULT 0,
      advanced_analytics INTEGER NOT NULL DEFAULT 0,
      sort_order INTEGER NOT NULL,
      active INTEGER NOT NULL DEFAULT 1
    );

    CREATE TABLE IF NOT EXISTS subscriptions (
      id TEXT PRIMARY KEY,
      organization_id TEXT NOT NULL UNIQUE REFERENCES organizations(id) ON DELETE CASCADE,
      plan_code TEXT NOT NULL REFERENCES plans(code),
      status TEXT NOT NULL CHECK(status IN ('trialing', 'active', 'past_due', 'cancelled', 'inactive')),
      current_period_start TEXT NOT NULL,
      current_period_end TEXT NOT NULL,
      next_billing_date TEXT,
      cancel_at_period_end INTEGER NOT NULL DEFAULT 0,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS subscription_payments (
      id TEXT PRIMARY KEY,
      organization_id TEXT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
      subscription_id TEXT NOT NULL REFERENCES subscriptions(id) ON DELETE CASCADE,
      amount REAL NOT NULL CHECK(amount >= 0),
      currency TEXT NOT NULL DEFAULT 'TND',
      due_at TEXT NOT NULL,
      paid_at TEXT,
      status TEXT NOT NULL CHECK(status IN ('scheduled', 'paid', 'failed', 'cancelled')),
      label TEXT NOT NULL,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS sales (
      id TEXT PRIMARY KEY,
      organization_id TEXT NOT NULL REFERENCES organizations(id),
      shop_id TEXT NOT NULL REFERENCES shops(id),
      employee_id TEXT NOT NULL REFERENCES users(id),
      device_id TEXT NOT NULL,
      sold_at TEXT NOT NULL,
      payment_method TEXT NOT NULL,
      total REAL NOT NULL CHECK(total >= 0),
      received_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS sale_lines (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      sale_id TEXT NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
      barcode TEXT NOT NULL,
      product_name TEXT NOT NULL,
      quantity INTEGER NOT NULL CHECK(quantity > 0),
      unit_price REAL NOT NULL CHECK(unit_price >= 0),
      subtotal REAL NOT NULL CHECK(subtotal >= 0)
    );

    CREATE INDEX IF NOT EXISTS idx_shops_org ON shops(organization_id);
    CREATE INDEX IF NOT EXISTS idx_memberships_org ON memberships(organization_id);
    CREATE INDEX IF NOT EXISTS idx_sales_org_date ON sales(organization_id, sold_at);
    CREATE INDEX IF NOT EXISTS idx_sales_shop_date ON sales(shop_id, sold_at);
    CREATE INDEX IF NOT EXISTS idx_sales_employee_date ON sales(employee_id, sold_at);
    CREATE INDEX IF NOT EXISTS idx_sale_lines_sale ON sale_lines(sale_id);
    CREATE INDEX IF NOT EXISTS idx_subscription_payments_org_due
      ON subscription_payments(organization_id, due_at);
  `);

  const insertPlan = db.prepare(`
    INSERT OR IGNORE INTO plans
      (code, name, monthly_price, description, features_json, max_shops, max_users,
       employee_analytics, advanced_analytics, sort_order, active)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)
  `);
  insertPlan.run(
    'essential', 'Essentiel', 29,
    'Pour démarrer avec une caisse claire et des sauvegardes automatiques.',
    JSON.stringify(['Caisse hors ligne', 'Synchronisation des ventes', 'Tableau de bord essentiel', 'Support par téléphone']),
    1, 3, 0, 0, 1,
  );
  insertPlan.run(
    'pro', 'Pro', 59,
    'Pour suivre une équipe, comprendre les ventes et mieux gérer le stock.',
    JSON.stringify(['Tout Essentiel', 'Performance des employés', 'Analyses sur 90 jours', 'Alertes et exports avancés']),
    1, 12, 1, 1, 2,
  );
  insertPlan.run(
    'network', 'Réseau', 119,
    'Pour les propriétaires de plusieurs magasins qui veulent une vue consolidée.',
    JSON.stringify(['Tout Pro', 'Jusqu’à 5 magasins', '50 comptes employés', 'Statistiques régionales dès disponibilité']),
    5, 50, 1, 1, 3,
  );
}
