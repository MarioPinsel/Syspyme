CREATE TABLE IF NOT EXISTS temp_Usuarios (
  id SERIAL PRIMARY KEY,
  nombre VARCHAR(50) NOT NULL,
  correo VARCHAR(50) NOT NULL UNIQUE,
  handle VARCHAR(30) NOT NULL,
  password VARCHAR(100) NOT NULL,
  codigo_verificacion INT NOT NULL,
  created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS usuarios (
  id SERIAL PRIMARY KEY,
  nombre VARCHAR(50) NOT NULL,
  correo VARCHAR(50) NOT NULL UNIQUE,
  handle VARCHAR(30) NOT NULL,
  password VARCHAR(100) NOT NULL,
  rol VARCHAR(20) NOT NULL DEFAULT 'empleado',
  codigo_verificacion INT,
  codigo_fecha TIMESTAMP,
  created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS clientes (
  id SERIAL PRIMARY KEY,
  nombre VARCHAR(100) NOT NULL,
  documento VARCHAR(10) UNIQUE NOT NULL,
  telefono VARCHAR(10),
  correo VARCHAR(50)
);

CREATE TABLE IF NOT EXISTS productos (
  id SERIAL PRIMARY KEY,
  codigo VARCHAR(20) UNIQUE NOT NULL,
  tipo_producto VARCHAR(100) NOT NULL,
  descripcion JSONB NOT NULL,
  precio_unitario NUMERIC(12,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS inventario (
  id SERIAL PRIMARY KEY,
  id_producto INT NOT NULL,
  fecha_ingreso TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'America/Bogota') NOT NULL,
  cantidad INT NOT NULL,
  FOREIGN KEY (id_producto) REFERENCES productos(id)
);

CREATE TABLE IF NOT EXISTS facturas (
  id SERIAL PRIMARY KEY,
  cliente_id INT NOT NULL,
  usuario_id INT NOT NULL,
  forma_pago VARCHAR(20) NOT NULL,
  medio_pago VARCHAR(20) NOT NULL,
  plazo_credito INT,
  sub_total NUMERIC(12,2) NOT NULL,
  impuestos NUMERIC(12,2) NOT NULL,
  precio_total NUMERIC(12,2) NOT NULL,
  fecha_venta TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'America/Bogota') NOT NULL,
  cufe VARCHAR(255) UNIQUE,
  firma_digital VARCHAR(150),
  factura_xml XML DEFAULT NULL,
  FOREIGN KEY (cliente_id) REFERENCES clientes(id),
  FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE TABLE IF NOT EXISTS detalles_factura (
  id SERIAL PRIMARY KEY,
  factura_id INT NOT NULL,
  producto_id INT NOT NULL,
  tipo_producto VARCHAR(100) NOT NULL,
  descripcion JSONB NOT NULL,
  unidades INT NOT NULL,
  valor_unitario NUMERIC(12,2) NOT NULL,
  total NUMERIC(12,2) NOT NULL,
  FOREIGN KEY (factura_id) REFERENCES facturas(id),
  FOREIGN KEY (producto_id) REFERENCES productos(id)
);

-- Migración para bases creadas antes de tener roles explícitos
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS rol VARCHAR(20) NOT NULL DEFAULT 'empleado';
UPDATE usuarios SET rol = 'admin' WHERE id = 1 AND rol <> 'admin';

-- Migración para bases creadas antes de usar NUMERIC(12,2)
ALTER TABLE productos ALTER COLUMN precio_unitario TYPE NUMERIC(12,2);
ALTER TABLE facturas ALTER COLUMN sub_total TYPE NUMERIC(12,2);
ALTER TABLE facturas ALTER COLUMN impuestos TYPE NUMERIC(12,2);
ALTER TABLE facturas ALTER COLUMN precio_total TYPE NUMERIC(12,2);
ALTER TABLE detalles_factura ALTER COLUMN valor_unitario TYPE NUMERIC(12,2);
ALTER TABLE detalles_factura ALTER COLUMN total TYPE NUMERIC(12,2);

CREATE TABLE IF NOT EXISTS entregas (
  id SERIAL PRIMARY KEY,
  cliente_nombre VARCHAR(100) NOT NULL,
  direccion VARCHAR(150) NOT NULL,
  latitud NUMERIC(10,7) NOT NULL,
  longitud NUMERIC(10,7) NOT NULL,
  producto_codigo VARCHAR(20) NOT NULL,
  cantidad INT NOT NULL,
  estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
  creado_en TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'America/Bogota'),
  actualizado_en TIMESTAMP DEFAULT (NOW() AT TIME ZONE 'America/Bogota')
);
