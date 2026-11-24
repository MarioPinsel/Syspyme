import pg from 'pg';
import fs from 'fs/promises';
import path from 'path';
import crypto from 'crypto';
import { fileURLToPath } from 'url';
import { pool as corePool } from './conectionCore.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const tenantSchemaPath = path.join(__dirname, '../../models/schema-companies.sql');
const pools = new Map();

function dbConfig(database) {
    return {
        user: process.env.DB_USER,
        host: process.env.DB_HOST,
        password: process.env.DB_PASSWORD,
        database,
        port: Number(process.env.DB_PORT || 5432),
        ssl: process.env.DB_SSL === 'true' ? { rejectUnauthorized: false } : false
    };
}

export function normalizeDbName(companyName) {
    const slug = String(companyName)
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, '_')
        .replace(/^_+|_+$/g, '')
        .slice(0, 40) || 'empresa';
    const suffix = crypto.createHash('sha1').update(String(companyName)).digest('hex').slice(0, 6);
    return `syspyme_${slug}_${suffix}`;
}

function assertSafeDbName(dbName) {
    if (!/^[a-z0-9_]+$/.test(dbName)) {
        throw new Error(`Nombre de base de datos inválido: ${dbName}`);
    }
}

async function withAdminClient(fn) {
    const client = new pg.Client(dbConfig(process.env.DB_ADMIN_DB || 'postgres'));
    await client.connect();
    try {
        return await fn(client);
    } finally {
        await client.end();
    }
}

async function applyTenantSchema(tenantPool) {
    const schema = await fs.readFile(tenantSchemaPath, 'utf8');
    await tenantPool.query(schema);
}

export async function provisionTenantDatabase(dbName) {
    assertSafeDbName(dbName);

    let created = false;
    await withAdminClient(async (admin) => {
        const exists = await admin.query('SELECT 1 FROM pg_database WHERE datname = $1', [dbName]);
        if (exists.rowCount === 0) {
            await admin.query(`CREATE DATABASE "${dbName}"`);
            created = true;
        }
    });

    const tenantPool = new pg.Pool(dbConfig(dbName));
    try {
        await applyTenantSchema(tenantPool);
        pools.set(dbName, tenantPool);
        return dbName;
    } catch (err) {
        await tenantPool.end().catch(() => {});
        if (created) {
            await withAdminClient(async (admin) => {
                await admin.query(`DROP DATABASE IF EXISTS "${dbName}"`);
            }).catch((dropErr) => {
                console.error(`No se pudo borrar la BD ${dbName} tras un fallo:`, dropErr.message);
            });
        }
        throw err;
    }
}

export async function getTenantPool(companyName) {
    const result = await corePool.query('SELECT db_name FROM empresas WHERE LOWER(nombre) = LOWER($1)', [companyName]);
    if (result.rowCount === 0) {
        throw new Error(`Empresa no encontrada: ${companyName}`);
    }

    const dbName = result.rows[0].db_name || normalizeDbName(companyName);
    if (pools.has(dbName)) {
        return pools.get(dbName);
    }

    const tenantPool = new pg.Pool(dbConfig(dbName));
    try {
        await tenantPool.query('SELECT 1');
        await applyTenantSchema(tenantPool);
    } catch (err) {
        await tenantPool.end().catch(() => {});
        throw err;
    }
    pools.set(dbName, tenantPool);
    return tenantPool;
}

export async function closeTenantPools() {
    const openPools = [...pools.values()];
    pools.clear();
    await Promise.all(openPools.map((tenantPool) => tenantPool.end().catch(() => {})));
}
