import 'dotenv/config';
import pg from 'pg';

const baseUrl = process.env.SEED_BASE_URL || 'http://localhost:8080';
const company = 'Demo SAS';
const companyEmail = 'demo@syspyme.local';
const companyPassword = 'Demo1234!';
const adminHandle = 'demo';
const adminName = 'Administrador Demo';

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
  return { status: response.status, data, text };
}

async function ensureCompany(core) {
  const existing = await core.query('SELECT id, db_name FROM empresas WHERE nombre = $1', [company]);
  if (existing.rowCount > 0) {
    return { dbName: existing.rows[0].db_name, companyToken: null };
  }

  const register = await request('/auth/registerEmpresa', {
    body: { nombre: company, nit: '9001234567', correo: companyEmail, password: companyPassword }
  });
  if (register.status !== 201) throw new Error(`Registro empresa: ${register.status} ${register.text}`);

  const code = (await core.query(
    'SELECT codigo_verificacion FROM temp_Empresas WHERE correo = $1', [companyEmail]
  )).rows[0].codigo_verificacion;

  const verify = await request('/auth/verify', {
    token: register.data.token,
    body: { codigo: String(code) }
  });
  if (verify.status !== 200) throw new Error(`Verificación empresa: ${verify.status} ${verify.text}`);

  return {
    dbName: (await core.query('SELECT db_name FROM empresas WHERE nombre = $1', [company])).rows[0].db_name,
    companyToken: verify.data.token
  };
}

async function ensureAdmin(tenant, companyToken) {
  const existing = await tenant.query('SELECT id FROM usuarios WHERE correo = $1', [companyEmail]);
  if (existing.rowCount > 0) {
    return null;
  }
  if (!companyToken) {
    throw new Error('La empresa Demo existe pero no tiene administrador. Elimínala para recrearla.');
  }

  const register = await request('/auth/registerUser', {
    token: companyToken,
    body: {
      nombre: adminName,
      correo: companyEmail,
      handle: adminHandle,
      password: companyPassword
    }
  });
  if (register.status !== 201) throw new Error(`Registro admin: ${register.status} ${register.text}`);

  const code = (await tenant.query(
    'SELECT codigo_verificacion FROM temp_Usuarios WHERE correo = $1', [companyEmail]
  )).rows[0].codigo_verificacion;

  const verify = await request('/auth/verify', {
    token: register.data.token,
    body: { codigo: String(code) }
  });
  if (verify.status !== 200) throw new Error(`Verificación admin: ${verify.status} ${verify.text}`);
  return verify.data.token;
}

async function login(tenant) {
  const step = await request('/auth/login', {
    body: {
      empresa: company,
      empresaPassword: companyPassword,
      usuario: companyEmail,
      password: companyPassword
    }
  });
  if (step.status !== 200) throw new Error(`Login: ${step.status} ${step.text}`);

  const code = (await tenant.query(
    'SELECT codigo_verificacion FROM usuarios WHERE correo = $1', [companyEmail]
  )).rows[0].codigo_verificacion;

  const verify = await request('/auth/verify-login', {
    token: step.data.token,
    body: { codigo: String(code) }
  });
  if (verify.status !== 200) throw new Error(`Verificación login: ${verify.status} ${verify.text}`);
  return verify.data.token;
}

const core = new pg.Client(dbConfig(process.env.DB_NAME));
await core.connect();

try {
  const { dbName, companyToken } = await ensureCompany(core);
  const tenant = new pg.Client(dbConfig(dbName));
  await tenant.connect();

  const createdAdminToken = await ensureAdmin(tenant, companyToken);
  const token = createdAdminToken || await login(tenant);

  const products = await request('/inventory/getProducts', { method: 'GET', token });
  const existingProducts = Array.isArray(products.data) ? products.data : [];
  const demoProducts = [
    { code: 'DEMO001', type: 'Alimento', description: { texto: 'Arroz 1 kg' }, unitPrice: 4500, quantity: 20 },
    { code: 'DEMO002', type: 'Alimento', description: { texto: 'Aceite 1 L' }, unitPrice: 12000, quantity: 15 }
  ];
  for (const product of demoProducts) {
    if (!existingProducts.some((item) => item.product?.codigo === product.code)) {
      const response = await request('/inventory/createProduct', { token, body: product });
      if (response.status !== 201) throw new Error(`Producto ${product.code}: ${response.status} ${response.text}`);
    }
  }

  const customers = await request('/customers/getCustomers', { method: 'GET', token });
  const existingCustomers = customers.data?.data || [];
  if (!existingCustomers.some((customer) => customer.documento === '1012345678')) {
    const response = await request('/customers/createCustomer', {
      token,
      body: {
        name: 'Cliente Demo',
        document: '1012345678',
        phone: '3001234567',
        email: 'cliente.demo@syspyme.local'
      }
    });
    if (response.status !== 201) throw new Error(`Cliente: ${response.status} ${response.text}`);
  }

  const resetDeliveries = process.argv.includes('--reset') || process.env.SEED_RESET === 'true';
  if (resetDeliveries) {
    await tenant.query('DELETE FROM entregas');
    console.log('Domicilios anteriores eliminados.');
  }

  const deliveries = await request('/deliveries', { method: 'GET', token });
  if (deliveries.status !== 200) {
    throw new Error(`Listado de domicilios: ${deliveries.status} ${deliveries.text}`);
  }
  const existingDeliveries = deliveries.data?.data || [];
  const demoDeliveries = [
    {
      clienteNombre: 'Cliente Demo Centro',
      direccion: 'Calle 26 # 68-35, Bogotá',
      latitud: 4.6486,
      longitud: -74.0836,
      productoCode: 'DEMO001',
      cantidad: 2,
      estadoFinal: 'PENDIENTE'
    },
    {
      clienteNombre: 'Cliente Demo Norte',
      direccion: 'Calle 72 # 10-34, Bogotá',
      latitud: 4.6533,
      longitud: -74.0836,
      productoCode: 'DEMO002',
      cantidad: 1,
      estadoFinal: 'PENDIENTE'
    },
    {
      clienteNombre: 'Cliente Demo Sur',
      direccion: 'Calle 26 Sur # 68-35, Bogotá',
      latitud: 4.6438,
      longitud: -74.0668,
      productoCode: 'DEMO001',
      cantidad: 1,
      estadoFinal: 'ENTREGADO'
    }
  ];

  let deliveryCount = existingDeliveries.length;
  for (const demoDelivery of demoDeliveries) {
    const current = existingDeliveries.find(
      (item) => item.cliente_nombre === demoDelivery.clienteNombre
    );

    let delivery = current;
    if (!delivery) {
      const created = await request('/deliveries', {
        token,
        body: {
          clienteNombre: demoDelivery.clienteNombre,
          direccion: demoDelivery.direccion,
          latitud: demoDelivery.latitud,
          longitud: demoDelivery.longitud,
          productoCode: demoDelivery.productoCode,
          cantidad: demoDelivery.cantidad
        }
      });
      if (created.status !== 201) {
        throw new Error(`Domicilio ${demoDelivery.clienteNombre}: ${created.status} ${created.text}`);
      }
      delivery = created.data.data;
      deliveryCount += 1;
    }

    if (delivery && demoDelivery.estadoFinal && delivery.estado !== demoDelivery.estadoFinal) {
      const updated = await request(`/deliveries/${delivery.id}/status`, {
        method: 'PATCH',
        token,
        body: { estado: demoDelivery.estadoFinal }
      });
      if (updated.status !== 200) {
        throw new Error(`Estado ${demoDelivery.clienteNombre}: ${updated.status} ${updated.text}`);
      }
    }
  }

  await tenant.end();
  console.log('Demo lista.');
  console.log(`  Empresa:  ${company}`);
  console.log(`  Usuario:  ${companyEmail}`);
  console.log(`  Handle:   ${adminHandle}`);
  console.log(`  Password: ${companyPassword}`);
  console.log(`  Domicilios Smart City: ${deliveryCount}`);
  console.log('  El código de verificación aparece en la consola del backend o en tmp/mail.');
} finally {
  await core.end();
}
