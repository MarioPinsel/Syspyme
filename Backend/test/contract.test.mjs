import test, { before, after } from 'node:test';
import assert from 'node:assert/strict';
import pg from 'pg';
import { startServer, stopServer } from '../src/app.js';
import {
    dbConfig,
    request,
    createVerifiedCompany,
    createVerifiedAdmin,
    login,
    cleanupCompany
} from './helpers.mjs';

let httpServer;
let baseUrl;
let core;
let company;
let tenant;
let token;
let secondCompany;
let customerDocument;
let productCode;
let rollbackCode;

before(async () => {
    httpServer = await startServer({ port: 0 });
    baseUrl = `http://127.0.0.1:${httpServer.address().port}`;

    core = new pg.Client(dbConfig(process.env.DB_NAME));
    await core.connect();

    company = await createVerifiedCompany(baseUrl, core, { prefix: 'Contract' });
    await createVerifiedAdmin(baseUrl, core, company);
    tenant = company.tenant;

    customerDocument = `10${String(Date.now()).slice(-8)}`;
    productCode = `CTR${company.suffix}`;
    rollbackCode = `ROL${company.suffix}`;
});

after(async () => {
    // Cierra primero los pools del servidor de pruebas para que no queden
    // conexiones vivas cuando se eliminen las BD de los tenants.
    await stopServer(httpServer);
    await cleanupCompany(core, secondCompany);
    await cleanupCompany(core, company);
    await core?.end().catch(() => {});
});

test('contrato local', async (t) => {
    await t.test('health responde ok', async () => {
        const response = await request(baseUrl, '/health', { method: 'GET' });
        assert.equal(response.status, 200);
        assert.equal(response.data.status, 'ok');
    });

    await t.test('rechaza acceso sin token', async () => {
        const response = await request(baseUrl, '/inventory/getProducts', { method: 'GET' });
        assert.equal(response.status, 401);
    });

    await t.test('login en dos pasos devuelve sesión', async () => {
        token = await login(baseUrl, tenant, company);
        assert.ok(token);

        const invalidCode = await request(baseUrl, '/auth/verify-login', {
            token,
            body: { codigo: '000000' }
        });
        assert.equal(invalidCode.status, 400);
    });

    await t.test('crea cliente', async () => {
        const response = await request(baseUrl, '/customers/createCustomer', {
            token,
            body: {
                name: 'Cliente <b>Contrato</b>',
                document: customerDocument,
                phone: '3001234567',
                email: `cliente${company.suffix}@syspyme.local`
            }
        });
        assert.equal(response.status, 201);
        assert.equal(response.data.success, true);
    });

    await t.test('crea producto y lo lista', async () => {
        const created = await request(baseUrl, '/inventory/createProduct', {
            token,
            body: {
                type: 'Contrato',
                description: { texto: 'Producto de contrato' },
                unitPrice: 1000,
                quantity: 10,
                code: productCode
            }
        });
        assert.equal(created.status, 201);

        const listed = await request(baseUrl, '/inventory/getProducts', {
            method: 'GET',
            token
        });
        assert.equal(listed.status, 200);
        assert.ok(Array.isArray(listed.data));
        assert.ok(listed.data.some((item) => item.product.codigo === productCode));
    });

    await t.test('crea y actualiza domicilio simulado', async () => {
        const created = await request(baseUrl, '/deliveries', {
            token,
            body: {
                clienteNombre: 'Cliente Smart City',
                direccion: 'Calle 26 # 68-35, Bogotá',
                latitud: 4.6486,
                longitud: -74.0836,
                productoCode: productCode,
                cantidad: 2
            }
        });
        assert.equal(created.status, 201);
        assert.equal(created.data.data.estado, 'PENDIENTE');

        const list = await request(baseUrl, '/deliveries', { method: 'GET', token });
        assert.equal(list.status, 200);
        assert.equal(list.data.data.length, 1);

        const updated = await request(baseUrl, `/deliveries/${created.data.data.id}/status`, {
            method: 'PATCH',
            token,
            body: { estado: 'EN_CAMINO' }
        });
        assert.equal(updated.status, 200);
        assert.equal(updated.data.data.estado, 'EN_CAMINO');

        const invalid = await fetch(`${baseUrl}/deliveries`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
            body: JSON.stringify({
                clienteNombre: 'Sin stock',
                direccion: 'Bogotá',
                latitud: 4.6486,
                longitud: -74.0836,
                productoCode: productCode,
                cantidad: 999
            })
        });
        assert.equal(invalid.status, 409);
    });

    await t.test('crea venta con montos correctos y descuenta FIFO', async () => {
        const sale = await request(baseUrl, '/sales/createSale', {
            token,
            body: {
                document: customerDocument,
                items: [{ code: productCode, quantity: 2 }],
                paymentMethod: 'EFECTIVO',
                paymentType: 'CONTADO',
                creditTerm: 0
            }
        });
        assert.equal(sale.status, 201);
        assert.equal(sale.data.success, true);

        const invoice = (await tenant.query(
            'SELECT id, forma_pago, medio_pago, plazo_credito, sub_total, impuestos, precio_total, cufe FROM facturas WHERE id = $1',
            [sale.data.receiptId]
        )).rows[0];

        assert.equal(invoice.forma_pago, 'CONTADO');
        assert.equal(invoice.medio_pago, 'EFECTIVO');
        assert.equal(Number(invoice.plazo_credito), 0);
        assert.equal(Number(invoice.sub_total), 2000);
        assert.equal(Number(invoice.impuestos), 380);
        assert.equal(Number(invoice.precio_total), 2380);
        assert.equal(invoice.cufe.length, 96);

        const xml = (await tenant.query(
            'SELECT factura_xml FROM facturas WHERE id = $1',
            [sale.data.receiptId]
        )).rows[0].factura_xml;
        assert.ok(xml.includes(invoice.cufe));
        assert.ok(xml.includes('<cac:PaymentMeans>'));
        assert.ok(xml.includes('<cbc:PaymentMeansCode>EFECTIVO</cbc:PaymentMeansCode>'));
        assert.ok(xml.includes('<cbc:ID>CONTADO</cbc:ID>'));

        const stock = (await tenant.query(
            'SELECT COALESCE(SUM(cantidad), 0) AS total FROM inventario WHERE id_producto = (SELECT id FROM productos WHERE codigo = $1)',
            [productCode]
        )).rows[0];
        assert.equal(Number(stock.total), 8);

        const html = await request(baseUrl, `/sales/getSale/${sale.data.receiptId}`, {
            method: 'GET',
            token
        });
        assert.equal(html.status, 200);
        assert.ok(html.text.includes('Factura'));
        assert.ok(html.text.includes('EFECTIVO'));
        assert.ok(html.text.includes('CONTADO'));
        assert.ok(html.text.includes('&lt;b&gt;Contrato&lt;/b&gt;'));
        assert.ok(!html.text.includes('<b>Contrato</b>'));
    });

    await t.test('rollback de venta sin stock', async () => {
        await request(baseUrl, '/inventory/createProduct', {
            token,
            body: {
                type: 'Rollback',
                description: { texto: 'Stock insuficiente' },
                unitPrice: 500,
                quantity: 1,
                code: rollbackCode
            }
        });

        const sale = await request(baseUrl, '/sales/createSale', {
            token,
            body: {
                document: customerDocument,
                items: [
                    { code: productCode, quantity: 2 },
                    { code: rollbackCode, quantity: 5 }
                ],
                paymentMethod: 'EFECTIVO',
                paymentType: 'CONTADO',
                creditTerm: 0
            }
        });
        assert.equal(sale.status, 409);

        const stock = (await tenant.query(
            'SELECT COALESCE(SUM(cantidad), 0) AS total FROM inventario WHERE id_producto = (SELECT id FROM productos WHERE codigo = $1)',
            [productCode]
        )).rows[0];
        const invoiceCount = (await tenant.query('SELECT COUNT(*) AS total FROM facturas')).rows[0];

        assert.equal(Number(stock.total), 8);
        assert.equal(Number(invoiceCount.total), 1);
    });

    await t.test('distingue admin de empleado', async () => {
        const employeeEmail = `empleado${company.suffix}@syspyme.local`;
        const employeePassword = 'Empleado123!';

        const created = await request(baseUrl, '/auth/registerUser', {
            token,
            body: {
                nombre: 'Empleado Test',
                correo: employeeEmail,
                handle: `emp${company.suffix}`,
                password: employeePassword
            }
        });
        assert.equal(created.status, 201);

        const loginStep = await request(baseUrl, '/auth/login', {
            body: {
                empresa: company.name,
                empresaPassword: company.password,
                usuario: employeeEmail,
                password: employeePassword
            }
        });
        assert.equal(loginStep.status, 200);

        const code = (await tenant.query(
            'SELECT codigo_verificacion FROM usuarios WHERE correo = $1',
            [employeeEmail]
        )).rows[0].codigo_verificacion;

        const verified = await request(baseUrl, '/auth/verify-login', {
            token: loginStep.data.token,
            body: { codigo: String(code) }
        });
        assert.equal(verified.status, 200);

        const payload = JSON.parse(Buffer.from(verified.data.token.split('.')[1], 'base64url').toString());
        assert.equal(payload.isAdmin, false);

        const forbidden = await request(baseUrl, '/inventory/getProducts', {
            method: 'GET',
            token: verified.data.token
        });
        assert.equal(forbidden.status, 403);
    });

    await t.test('aísla datos entre empresas', async () => {
        secondCompany = await createVerifiedCompany(baseUrl, core, { prefix: 'Tenant' });
        await createVerifiedAdmin(baseUrl, core, secondCompany);

        const listed = await request(baseUrl, '/inventory/getProducts', {
            method: 'GET',
            token: secondCompany.adminToken
        });
        assert.equal(listed.status, 200);
        assert.deepEqual(listed.data, []);
    });
});
