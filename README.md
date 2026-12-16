# Syspyme

Facturador POS educativo y multiempresa para mipymes colombianas. Permite
gestionar clientes, inventario con lotes FIFO, ventas, facturación simulada
(XML UBL, CUFE, PDF y correo), dashboard y un prototipo de domicilios Smart City
con mapa.

- **Backend:** Java 25 + Spring Boot 4
- **Frontend:** React 19 + TypeScript + Vite 7

> La facturación es **simulada** con fines académicos: no tiene validez fiscal
> ni integración con la DIAN.

## Funcionalidades

- **Cuentas por empresa:** registro de empresa con verificación por correo,
  usuario administrador y empleados.
- **Login en dos pasos:** contraseña de empresa y usuario → código de 6 dígitos
  por correo → JWT de sesión.
- **Multiempresa real:** una base de datos PostgreSQL independiente por empresa.
- **Clientes:** creación, listado y actualización.
- **Inventario:** productos, lotes por fecha de ingreso y consumo FIFO.
- **Ventas:** múltiples ítems, stock validado, transacción con rollback, IVA del
  19 %, pago `EFECTIVO`/`TARJETA`/`TRANSFERENCIA` y forma `CONTADO`/`CREDITO`.
- **Facturación simulada:** XML tipo UBL, CUFE con SHA-384, firma simulada,
  PDF, vista HTML de la factura y envío por correo del ZIP (XML + PDF).
- **Dashboard:** cantidad de productos y facturas de la empresa.
- **Smart City:** domicilios con dirección geocodificada, mapa Leaflet con
  OpenStreetMap, validación de stock y cambio de estado.

## Stack

| Capa | Tecnología |
|---|---|
| Backend | Java 25, Spring Boot 4.2, Spring Web MVC, Spring JDBC, Bean Validation, Spring Mail, jjwt 0.12, OpenPDF 2.2 |
| Base de datos | PostgreSQL 16 |
| Frontend | React 19, TypeScript 6, Vite 7, React Router 7, TanStack Query 5, axios, Leaflet |
| Infraestructura | Docker Compose, Caddy 2 (HTTPS automático), Mailpit |
| CI | GitHub Actions |

## Arquitectura

```text
navegador
   │ HTTPS
   ▼
Caddy ──► nginx (Frontend estático) ──► /api ──► Spring Boot :8080
                                                   │
                                                   ├──► PostgreSQL "syspyme_core" (empresas)
                                                   └──► PostgreSQL por empresa (datos del tenant)
                                                              ▲
Mailpit / SMTP ◄── códigos y facturas ────────────────────────┘
```

### Backend

Organizado por capas dentro de `BackendSpring/src/main/java/com/syspyme`:

- `auth`, `company`, `user`: registro, verificación, login en dos pasos y JWT.
- `customer`, `inventory`, `sale`, `dashboard`: lógica de negocio del POS.
- `delivery`: domicilios del prototipo Smart City.
- `tenant`: `TenantDataSourceRegistry` crea y cachea un pool Hikari por empresa
  y aplica el esquema de la base del tenant al provisionarla.
- `security`: `JwtAuthFilter` valida el token, carga la empresa y exige
  administrador en `/inventory` y `/dashboard`; `RateLimitFilter` limita los
  intentos en login, verificación y registro.
- `mail`, `sale`: plantilla de correo, XML, CUFE, firma, HTML y PDF.
- `demo`: `DemoSeeder` carga los datos de demostración con el perfil `seed`.
- `common`: `ApiException` y `GlobalExceptionHandler` con respuestas JSON
  consistentes.

Decisiones principales:

- **Una base por empresa:** la BD central guarda `empresas` y `temp_Empresas`;
  cada empresa tiene su propia base PostgreSQL, creada al verificar la cuenta
  con el rol administrador (`DB_ADMIN_DB`).
- **SQL explícito:** el acceso a datos usa `JdbcTemplate` con consultas
  parametrizadas en repositorios, sin ORM.
- **Sesión sin estado:** JWT firmado con `JWT_SECRET` (1 día por defecto) y
  códigos de verificación de 6 dígitos con expiración configurable (15 min).
- **Venta transaccional:** la venta y el descuento FIFO se ejecutan en una
  transacción sobre la base del tenant; ante stock insuficiente hay rollback.
- **Facturación en memoria:** XML, PDF y ZIP se generan en memoria; con
  `MAIL_TRANSPORT=console` los archivos quedan en `BackendSpring/tmp/mail` y,
  con `smtp`, se envían por correo.
- **Frontend sin CORS en Docker:** nginx y Caddy exponen el frontend y
  enrutan `/api` al backend; en desarrollo directo se permite el origen del
  frontend con `CORS_ORIGINS`.

### Esquema de datos

- **Base core:** `empresas`, `temp_Empresas`.
- **Base de cada empresa:** `usuarios`, `temp_Usuarios`, `clientes`, `productos`,
  `inventario`, `facturas`, `detalles_factura`, `entregas`.

## Estructura del repositorio

```text
BackendSpring/      API Java/Spring Boot, pruebas y Dockerfile
Frontend/           React + TypeScript (Vite) y Dockerfile con nginx
deploy/oci/         Compose de producción, Caddyfile, install.sh y seed.sh
scripts/local-db.sh Crea/inicia/detiene el PostgreSQL local
compose.yaml        Stack Docker local (db, Mailpit, backend y frontend)
.github/workflows/  CI: lint/build del frontend y pruebas de Spring
```

## Cómo ejecutarlo

### Requisitos

- Java 25
- Node.js 22+
- PostgreSQL 16
- Docker y Docker Compose (opcional)

### Local

```bash
# 1. Base de datos local (cluster en ~/.local/share/syspyme/pgdata, puerto 5432)
bash scripts/local-db.sh init

# 2. Backend Spring Boot
cd BackendSpring
cp .env.example .env        # ajusta credenciales y JWT_SECRET
./mvnw spring-boot:run      # http://localhost:8080

# 3. Frontend (otra terminal)
cd Frontend
cp .env.example .env
npm install
npm run dev:spring          # http://localhost:5173 apuntando a Spring
```

Variables principales del backend (`BackendSpring/.env`):

| Variable | Uso | Por defecto |
|---|---|---|
| `PORT` | Puerto HTTP | `8080` |
| `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME` | Conexión a la base core | `127.0.0.1`, `5432`, `syspyme`, `syspyme`, `syspyme_core` |
| `DB_ADMIN_DB` | Base administrativa para crear bases de empresa | `postgres` |
| `DB_SSL` | SSL hacia PostgreSQL | `false` |
| `JWT_SECRET` | Firma de los JWT | — |
| `JWT_EXPIRATION_MINUTES` | Duración de la sesión | `1440` |
| `CODE_EXPIRATION_MINUTES` | Vigencia de códigos | `15` |
| `CORS_ORIGINS` | Orígenes permitidos (separados por coma) | `http://localhost:5173,http://127.0.0.1:5173` |
| `MAIL_TRANSPORT` | `console` o `smtp` | `console` |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_AUTH` | Servidor SMTP | `127.0.0.1`, `1025`, vacío, vacío, `false` |
| `MAIL_FROM` | Remitente | `SysPyME <no-reply@syspyme.local>` |
| `app.rate-limit.max` | Intentos por ventana de 15 min | `30` |

El frontend usa `VITE_API_URL` (por defecto `http://localhost:8080`).

### Datos de demostración

El seed crea la empresa **Demo SAS**, el administrador `demo`, dos productos
(`DEMO001`, `DEMO002`), un cliente y tres domicilios (dos `PENDIENTE` y uno
`ENTREGADO`):

```bash
cd BackendSpring
SPRING_PROFILES_ACTIVE=seed SEED_RESET=true ./mvnw spring-boot:run
```

```text
Empresa:            Demo SAS
Contraseña empresa: Demo1234!
Usuario:            demo
Contraseña:         Demo1234!
```

Con `MAIL_TRANSPORT=console` los códigos de verificación aparecen en la consola
del backend y las facturas generadas se guardan en `BackendSpring/tmp/mail`.

### Pruebas

```bash
cd BackendSpring && ./mvnw test          # 15 pruebas
cd Frontend && npm run lint && npm run typecheck && npm run build
```

Las pruebas de Spring usan el PostgreSQL local y cubren: flujo completo
(registro, verificación, login en dos pasos, cliente, producto, venta y
factura), roles, aislamiento entre empresas, códigos inválidos y expirados,
CRUD y validaciones, domicilios, CORS, tokens, rate limit, ruta inexistente,
JSON inválido y generación de PDF.

### Docker local

```bash
docker compose up -d --build
```

| Servicio | URL / puerto |
|---|---|
| Frontend (nginx + proxy `/api`) | <http://localhost:8082> |
| Mailpit | <http://localhost:8025> |
| PostgreSQL | `localhost:5433` |

Seed dentro de Docker:

```bash
docker compose run --rm -e SPRING_PROFILES_ACTIVE=seed -e SEED_RESET=true backend-spring
```

### Despliegue con Docker Compose

`deploy/oci/` contiene un compose de producción con `db`, `mailpit`,
`backend-spring`, `frontend-spring` y `caddy` (HTTPS automático). Las imágenes se
compilan fuera del servidor y se cargan con `docker load`; por eso el compose se
levanta con `--no-build`.

```bash
# Construir y empaquetar las imágenes (por ejemplo, para arm64)
docker buildx build --platform linux/arm64 --load \
  -t syspyme-oci-backend-spring:latest -f BackendSpring/Dockerfile BackendSpring
docker buildx build --platform linux/arm64 --load \
  -t syspyme-oci-frontend-spring:latest -f Frontend/Dockerfile Frontend
docker save syspyme-oci-backend-spring:latest syspyme-oci-frontend-spring:latest \
  | gzip > images.tar.gz
```

```bash
# En el servidor, con las fuentes y las imágenes copiadas
gunzip -c images.tar.gz | docker load
cd deploy/oci
./install.sh            # genera .env y ejecuta docker compose up -d --no-build
./seed.sh --reset       # ejecuta el seed Java en un contenedor temporal
```

## API

Todas las rutas devuelven JSON salvo la vista HTML de la factura. Las rutas
protegidas esperan `Authorization: Bearer <token>`.

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/health` | público | Estado del backend y la base |
| POST | `/auth/registerEmpresa` | público | Registra la empresa y envía el código |
| POST | `/auth/verify` | token de registro | Verifica empresa o usuario |
| POST | `/auth/login` | público | Valida credenciales y envía el código |
| POST | `/auth/verify-login` | token temporal | Devuelve el JWT de sesión |
| POST | `/auth/registerUser` | admin | Crea un usuario de la empresa |
| POST | `/customers/createCustomer` | usuario | Crea cliente |
| GET | `/customers/getCustomers` | usuario | Lista clientes |
| PATCH | `/customers/updateCustomer` | usuario | Actualiza cliente |
| POST | `/inventory/createProduct` | admin | Crea producto con stock inicial |
| POST | `/inventory/addProduct` | admin | Agrega lote a un producto |
| PATCH | `/inventory/updateProduct` | admin | Actualiza producto o lote |
| GET | `/inventory/getProducts` | admin | Lista productos con stock |
| DELETE | `/inventory/deleteProducts` | admin | Vacía inventario o elimina producto |
| POST | `/sales/createSale` | usuario | Registra venta y genera factura |
| GET | `/sales/getSale/{id}` | usuario | Factura en HTML |
| GET | `/dashboard/stats` | admin | Totales de productos y facturas |
| GET | `/deliveries` | usuario | Lista domicilios |
| POST | `/deliveries` | usuario | Crea domicilio (valida stock) |
| PATCH | `/deliveries/{id}/status` | usuario | Cambia estado del domicilio |

`/actuator/health` expone el estado con grupos `liveness` y `readiness`.

## Limitaciones

- **Facturación electrónica simulada:** el CUFE es un hash SHA-384, la firma es
  de prueba y no hay integración con la DIAN ni validez fiscal.
- **Correo:** pensado para Mailpit o consola; no se envía a destinatarios reales.
- **Pagos:** no se procesan pagos; solo se registra el método y la forma de pago.
- **Smart City:** prototipo con datos ficticios; no hay GPS real, seguimiento en
  vivo ni optimización de rutas. La geocodificación usa Nominatim/OpenStreetMap
  acotado a Bogotá y el mapa usa mosaicos públicos.
- **Una sola instancia:** no hay alta disponibilidad ni réplica; el despliegue
  es de demostración.
- **Sin app móvil nativa** ni integraciones con sistemas contables externos.
