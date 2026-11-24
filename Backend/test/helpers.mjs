import 'dotenv/config';
import pg from 'pg';

export function dbConfig(database) {
    return {
        user: process.env.DB_USER,
        host: process.env.DB_HOST,
        password: process.env.DB_PASSWORD,
        database,
        port: Number(process.env.DB_PORT || 5432),
        ssl: process.env.DB_SSL === 'true' ? { rejectUnauthorized: false } : false
    };
}

export async function request(baseUrl, path, { method = 'POST', body, token } = {}) {
    const response = await fetch(`${baseUrl}${path}`, {
        method,
        headers: {
            'Content-Type': 'application/json',
            ...(token ? { Authorization: `Bearer ${token}` } : {})
        },
        body: body ? JSON.stringify(body) : undefined
    });
    const text = await response.text();
    let data;
    try { data = JSON.parse(text); } catch { data = text; }
    return { status: response.status, data, text, headers: response.headers };
}

export function uniqueSuffix() {
    return `${Date.now().toString().slice(-6)}${Math.floor(Math.random() * 90 + 10)}`;
}

export async function createVerifiedCompany(baseUrl, core, { prefix = 'Test' } = {}) {
    const suffix = uniqueSuffix();
    const password = 'Demo1234!';
    const company = {
        suffix,
        name: `${prefix} ${suffix}`,
        email: `${prefix.toLowerCase()}${suffix}@syspyme.local`,
        password,
        nit: `9${String(Date.now()).slice(-9)}`,
        handle: `test${suffix}`
    };

    const register = await request(baseUrl, '/auth/registerEmpresa', {
        body: { nombre: company.name, nit: company.nit, correo: company.email, password }
    });
    if (register.status !== 201) {
        throw new Error(`No se pudo registrar la empresa: ${register.status} ${register.text}`);
    }

    const code = (await core.query(
        'SELECT codigo_verificacion FROM temp_Empresas WHERE correo = $1',
        [company.email]
    )).rows[0]?.codigo_verificacion;
    if (!code) throw new Error('No se encontró el código de la empresa');

    const verify = await request(baseUrl, '/auth/verify', {
        token: register.data.token,
        body: { codigo: String(code) }
    });
    if (verify.status !== 200) {
        throw new Error(`No se pudo verificar la empresa: ${verify.status} ${verify.text}`);
    }

    const row = (await core.query('SELECT db_name FROM empresas WHERE nombre = $1', [company.name])).rows[0];
    company.dbName = row.db_name;
    company.token = verify.data.token;

    return company;
}

export async function createVerifiedAdmin(baseUrl, core, company) {
    const register = await request(baseUrl, '/auth/registerUser', {
        token: company.token,
        body: {
            nombre: 'Admin Test',
            correo: company.email,
            handle: company.handle,
            password: company.password
        }
    });
    if (register.status !== 201) {
        throw new Error(`No se pudo registrar el admin: ${register.status} ${register.text}`);
    }

    const tenant = new pg.Client(dbConfig(company.dbName));
    await tenant.connect();

    const code = (await tenant.query(
        'SELECT codigo_verificacion FROM temp_Usuarios WHERE correo = $1',
        [company.email]
    )).rows[0]?.codigo_verificacion;
    if (!code) throw new Error('No se encontró el código del admin');

    const verify = await request(baseUrl, '/auth/verify', {
        token: register.data.token,
        body: { codigo: String(code) }
    });
    if (verify.status !== 200) {
        throw new Error(`No se pudo verificar el admin: ${verify.status} ${verify.text}`);
    }

    company.tenant = tenant;
    company.adminToken = verify.data.token;
    return company;
}

export async function login(baseUrl, tenant, company) {
    const loginStep = await request(baseUrl, '/auth/login', {
        body: {
            empresa: company.name,
            empresaPassword: company.password,
            usuario: company.email,
            password: company.password
        }
    });
    if (loginStep.status !== 200) {
        throw new Error(`Login falló: ${loginStep.status} ${loginStep.text}`);
    }

    const code = (await tenant.query(
        'SELECT codigo_verificacion FROM usuarios WHERE correo = $1',
        [company.email]
    )).rows[0]?.codigo_verificacion;

    const verify = await request(baseUrl, '/auth/verify-login', {
        token: loginStep.data.token,
        body: { codigo: String(code) }
    });
    if (verify.status !== 200) {
        throw new Error(`Verificación de login falló: ${verify.status} ${verify.text}`);
    }

    return verify.data.token;
}

export async function cleanupCompany(core, company) {
    if (!company) return;

    if (company.tenant) {
        await company.tenant.end().catch(() => {});
    }

    if (company.dbName) {
        await core.query(
            'SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = $1 AND pid <> pg_backend_pid()',
            [company.dbName]
        );
        await core.query(`DROP DATABASE IF EXISTS "${company.dbName}"`);
    }

    await core.query('DELETE FROM empresas WHERE nombre = $1', [company.name]).catch(() => {});
    await core.query('DELETE FROM temp_Empresas WHERE correo = $1', [company.email]).catch(() => {});
}
