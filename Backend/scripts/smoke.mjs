import 'dotenv/config';
import pg from 'pg';

const baseUrl = process.env.SMOKE_BASE_URL || `http://localhost:${process.env.PORT || 3000}`;
const suffix = Date.now().toString().slice(-5);
const company = `Smoke ${suffix}`;
const email = `smoke${suffix}@syspyme.local`;
const password = 'Demo1234!';
const nit = `9${String(Date.now()).slice(-9)}`;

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

async function request(path, { method = 'POST', body, token } = {}) {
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
    if (!response.ok) {
        throw new Error(`${method} ${path} -> ${response.status}: ${JSON.stringify(data)}`);
    }
    return data;
}

function assert(condition, message) {
    if (!condition) throw new Error(`ASSERT: ${message}`);
}

const core = new pg.Client(dbConfig(process.env.DB_NAME));
await core.connect();

try {
    console.log('1. Registrando empresa...');
    const companyRegistration = await request('/auth/registerEmpresa', {
        body: { nombre: company, nit, correo: email, password }
    });

    const companyCode = (await core.query(
        'SELECT codigo_verificacion FROM temp_Empresas WHERE correo = $1',
        [email]
    )).rows[0].codigo_verificacion;

    console.log('2. Verificando empresa...');
    const companyVerified = await request('/auth/verify', {
        token: companyRegistration.token,
        body: { codigo: String(companyCode) }
    });

    const companyRow = (await core.query(
        'SELECT db_name FROM empresas WHERE nombre = $1',
        [company]
    )).rows[0];

    const tenant = new pg.Client(dbConfig(companyRow.db_name));
    await tenant.connect();

    console.log('3. Registrando usuario administrador...');
    const adminRegistration = await request('/auth/registerUser', {
        token: companyVerified.token,
        body: { nombre: 'Admin Smoke', correo: email, handle: `smoke${suffix}`, password }
    });

    const userCode = (await tenant.query(
        'SELECT codigo_verificacion FROM temp_Usuarios WHERE correo = $1',
        [email]
    )).rows[0].codigo_verificacion;

    console.log('4. Verificando usuario administrador...');
    const adminVerified = await request('/auth/verify', {
        token: adminRegistration.token,
        body: { codigo: String(userCode) }
    });

    console.log('5. Login (paso 1)...');
    const login = await request('/auth/login', {
        body: { empresa: company, empresaPassword: password, usuario: email, password }
    });

    const loginCode = (await tenant.query(
        'SELECT codigo_verificacion FROM usuarios WHERE correo = $1',
        [email]
    )).rows[0].codigo_verificacion;

    console.log('6. Login (paso 2)...');
    const session = await request('/auth/verify-login', {
        token: login.token,
        body: { codigo: String(loginCode) }
    });

    const token = session.token;
    const customerDocument = `10${String(Date.now()).slice(-8)}`;

    console.log('7. Creando cliente...');
    await request('/customers/createCustomer', {
        token,
        body: { name: 'Cliente Smoke', document: customerDocument, phone: '3001234567', email: `cliente${suffix}@syspyme.local` }
    });

    console.log('8. Creando producto...');
    await request('/inventory/createProduct', {
        token,
        body: { type: 'Smoke', description: { texto: 'Producto de prueba' }, unitPrice: 1000, quantity: 10, code: `SMK${suffix}` }
    });

    console.log('9. Creando venta...');
    const sale = await request('/sales/createSale', {
        token,
        body: {
            document: customerDocument,
            items: [{ code: `SMK${suffix}`, quantity: 2 }],
            paymentMethod: 'EFECTIVO',
            paymentType: 'CONTADO',
            creditTerm: 0
        }
    });

    const invoice = (await tenant.query(
        'SELECT id, forma_pago, medio_pago, plazo_credito, sub_total, impuestos, precio_total, cufe FROM facturas WHERE id = $1',
        [sale.receiptId]
    )).rows[0];
    const invoiceXml = (await tenant.query(
        'SELECT factura_xml FROM facturas WHERE id = $1',
        [sale.receiptId]
    )).rows[0].factura_xml;

    const stock = (await tenant.query(
        'SELECT COALESCE(SUM(cantidad), 0) AS total FROM inventario WHERE id_producto = (SELECT id FROM productos WHERE codigo = $1)',
        [`SMK${suffix}`]
    )).rows[0];

    assert(invoice.forma_pago === 'CONTADO', 'forma_pago debe ser CONTADO');
    assert(invoice.medio_pago === 'EFECTIVO', 'medio_pago debe ser EFECTIVO');
    assert(Number(invoice.plazo_credito) === 0, 'plazo_credito debe ser 0');
    assert(Number(invoice.sub_total) === 2000, 'sub_total debe ser 2000');
    assert(Number(invoice.impuestos) === 380, 'impuestos debe ser 380');
    assert(Number(invoice.precio_total) === 2380, 'precio_total debe ser 2380');
    assert(invoice.cufe && invoice.cufe.length === 96, 'CUFE debe ser SHA-384 hex');
    assert(invoiceXml.includes(invoice.cufe), 'el XML debe contener el CUFE');
    assert(Number(stock.total) === 8, 'el stock restante debe ser 8');

    const invoiceResponse = await fetch(`${baseUrl}/sales/getSale/${sale.receiptId}`, {
        headers: { Authorization: `Bearer ${token}` }
    });
    const invoiceHtml = await invoiceResponse.text();
    assert(invoiceResponse.ok && invoiceHtml.includes('Factura'), 'getSale debe devolver HTML de la factura');

    console.log('10. Probando rollback de venta...');
    await request('/inventory/createProduct', {
        token,
        body: { type: 'Rollback', description: { texto: 'Stock insuficiente' }, unitPrice: 500, quantity: 1, code: `ROLL${suffix}` }
    });

    const rollbackResponse = await fetch(`${baseUrl}/sales/createSale`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({
            document: customerDocument,
            items: [{ code: `SMK${suffix}`, quantity: 2 }, { code: `ROLL${suffix}`, quantity: 5 }],
            paymentMethod: 'EFECTIVO',
            paymentType: 'CONTADO',
            creditTerm: 0
        })
    });
    assert(rollbackResponse.status === 409, 'la venta sin stock debe responder 409');

    const stockAfterRollback = (await tenant.query(
        'SELECT COALESCE(SUM(cantidad), 0) AS total FROM inventario WHERE id_producto = (SELECT id FROM productos WHERE codigo = $1)',
        [`SMK${suffix}`]
    )).rows[0];
    const invoiceCount = (await tenant.query('SELECT COUNT(*) AS total FROM facturas')).rows[0];

    assert(Number(stockAfterRollback.total) === 8, 'el rollback debe restaurar el stock');
    assert(Number(invoiceCount.total) === 1, 'el rollback no debe dejar facturas');

    console.log('\nRESULTADO');
    console.log('empresa:', company, '| db:', companyRow.db_name);
    console.log('admin token isAdmin:', adminVerified.token ? '(emitido)' : 'no');
    console.log('factura:', invoice);
    console.log('stock restante:', stock.total);
    console.log('venta:', sale);
    console.log('\nSMOKE OK');

    await tenant.end();
} finally {
    await core.end();
}
