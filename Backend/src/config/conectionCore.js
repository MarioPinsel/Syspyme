import pg from 'pg';
import fs from 'fs/promises';
import path from 'path';
import { fileURLToPath } from 'url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

const useSsl = process.env.DB_SSL === 'true';

export const pool = new pg.Pool({
    user: process.env.DB_USER,
    host: process.env.DB_HOST,
    password: process.env.DB_PASSWORD,
    database: process.env.DB_NAME,
    port: Number(process.env.DB_PORT || 5432),
    ssl: useSsl ? { rejectUnauthorized: false } : false
});

export async function ensureCoreSchema() {
    const schema = await fs.readFile(path.join(__dirname, '../../models/schema.sql'), 'utf8');
    await pool.query(schema);
    console.log('Esquema core aplicado correctamente');
}
