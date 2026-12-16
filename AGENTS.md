# AGENTS.md

Syspyme: facturador POS educativo para mipymes colombianas. Hay tres piezas independientes: `Backend/` (API Express 5 original), `BackendSpring/` (nueva API Spring Boot 4 / Java 25) y `Frontend/` (React 19 + TypeScript + Vite 7). Durante la Fase 2, Node y Spring conviven para comparar paridad.

Contexto de proyecto y acuerdos: `docs/contexto-proyecto-syspyme.md`. `docs/arquitectura-syspyme.md` describe la arquitectura actual y la evolución objetivo (OCI y Smart City). TypeScript, Spring Boot, Docker local, Smart City y el despliegue en OCI están completos.

Paquete de contexto para asistentes de IA: `INICIO_IA.md` (resumen, comandos, contrato de API, despliegue, Git y un prompt listo para copiar).

## Puesta en marcha local

Requisitos: Node 22+ y PostgreSQL 16 instalado. No se usa Azure ni Gmail.

```bash
# Desde la raíz
bash scripts/local-db.sh init      # crea/inicia cluster local y la BD core

# Backend Node
cd Backend && cp .env.example .env # ajusta credenciales y JWT_SECRET
npm install
npm run dev

# Backend Spring (otra terminal)
cd BackendSpring && cp .env.example .env
./mvnw spring-boot:run

# Frontend (otra terminal)
cd Frontend && cp .env.example .env
npm install
npm run dev:spring   # o dev:node
```

- El cluster local vive en `~/.local/share/syspyme/pgdata`, puerto `5432`, socket en `/tmp/opencode`.
- `scripts/local-db.sh` acepta `init|start|stop|status`.
- `Backend/.env` y `Frontend/.env` están gitignored; `.env.example` es la referencia.
- Sin servidor SMTP, `MAIL_TRANSPORT=console` guarda los correos en `Backend/tmp/mail` y los registra en consola.
- `npm run smoke` (en `Backend/`) recorre registro de empresa, verificación, admin, login, cliente, producto y venta.

## Comandos

Backend (desde `Backend/`):
- `npm run dev` — nodemon, puerto `PORT` (default 3000). `npm start` — node directo.
- `npm run db:init|db:start|db:stop` — atajos al script de PostgreSQL.
- `npm test` — 11 pruebas de contrato con `node:test`; levanta su propio servidor en un puerto efímero y crea/limpia empresas de prueba.
- `npm run smoke` — recorrido end-to-end contra un backend ya levantado.
- `npm run seed:demo` — crea la empresa demo `Demo SAS` / `demo@syspyme.local` / `Demo1234!` con productos, cliente y domicilios Smart City; acepta `SEED_BASE_URL` y `--reset`.
- No hay lint ni typecheck de backend.

Backend Spring (desde `BackendSpring/`):
- `./mvnw spring-boot:run` — API en `PORT` (default 8080).
- `./mvnw test` — 15 pruebas de contrato/paridad contra PostgreSQL local, incluido Smart City.
- `./mvnw -q -DskipTests package` — empaqueta el JAR.
- Requiere Java 25 y el mismo PostgreSQL local; usa las mismas variables `DB_*`, `JWT_SECRET`, `MAIL_*`.

Frontend (desde `Frontend/`):
- `npm run dev`, `npm run dev:node`, `npm run dev:spring`.
- `npm run lint`, `npm run typecheck`, `npm run build`, `npm run build:node`, `npm run build:spring`.
- `.env.node` apunta a `localhost:3000`; `.env.spring` a `localhost:8080`; `.env` local está ignorado.
- `npm run build` ejecuta `tsc --noEmit` antes de Vite; no lo saltes.
- `npm start` sirve `dist/` con `Frontend/server.js` (puerto `PORT` o 8080); requiere `npm run build` antes.
- Verificación recomendada: `npm run lint && npm run build`.

## Docker local

- `docker compose up -d --build` levanta PostgreSQL, Mailpit, ambos backends y dos frontends.
- Frontend Node: `http://localhost:8081`; frontend Spring: `http://localhost:8082`.
- Cada frontend tiene nginx con proxy `/api` hacia su backend; no dependen de CORS.
- PostgreSQL de Docker: `localhost:5433`; volumen `syspyme_pgdata`.
- Los `.env` locales no se copian a las imágenes; la configuración va en `compose.yaml`.
- Detalle: `docs/fase-3-docker.md` (ignorado por git).

## Despliegue OCI

- App pública: `https://syspyme.duckdns.org` (Caddy con HTTPS automático).
- Correos y códigos: `http://syspyme.duckdns.org:8025` (Mailpit).
- Infraestructura: `mx-queretaro-1`, `VM.Standard.A1.Flex` (aarch64), 1 OCPU / 6 GB, dentro de Always Free. Solo se publica el frontend Spring; Node no se despliega allí.
- Servicios: `db` (PostgreSQL 16), `mailpit`, `backend-spring`, `frontend-spring` (nginx) y `caddy`.
- Archivos: `deploy/oci/compose.yaml`, `Caddyfile`, `install.sh`, `seed.sh` y `README.md`.
- Las imágenes se compilan en un equipo aarch64 y se cargan con `docker load`; en la instancia, `install.sh` ejecuta `docker compose up -d --no-build` porque el build con contextos `../BackendSpring` y `../Frontend` falla en Compose 5.
- Secretos: `deploy/oci/.env` se genera en la instancia (contraseña de PostgreSQL y `JWT_SECRET`); no se versiona.
- Puertos abiertos en la security list: 22, 80, 443 y 8025.

```bash
# En la instancia
cd /home/opc/syspyme/deploy/oci
./install.sh          # levanta el stack con las imágenes cargadas
./seed.sh --reset     # recrea la empresa demo y los domicilios
```

## Entorno

- Backend: `PORT`, `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `DB_ADMIN_DB`, `DB_SSL`, `JWT_SECRET`, `CODE_EXPIRATION_MINUTES`, `CORS_ORIGINS`, `MAIL_TRANSPORT`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`, `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM`.
- Frontend: `VITE_API_URL` (default `http://localhost:8080` si falta).
- `DB_USER` necesita permiso `CREATEDB`: cada empresa tiene su propia base de datos local.
- El esquema core se aplica al arrancar (`ensureCoreSchema`), leyendo desde la ruta del módulo, no del cwd.

## Arquitectura y multi-tenant

- BD core (`config/conectionCore.js`, `models/schema.sql`) guarda `empresas` y `temp_Empresas`; `empresas.db_name` apunta a la BD de cada tenant.
- Al verificar una empresa se crea su BD local con `config/tenantDb.js` y se aplica `models/schema-companies.sql`. Los pools se cachean en memoria por `db_name`.
- El JWT lleva `empresaNombre` y `created`; `authToken` carga `req.pool` con `getTenantPool`. Los repositories/services reciben `pool` como primer argumento: nunca uses el pool core para consultas de tenant.
- Los usuarios tienen `rol` (`admin`/`empleado`); el primer usuario de una empresa es admin. El JWT lleva `isAdmin`. El frontend guarda cookies `token` y `role`; los guards están en `Router.tsx` vía `RequireAuth`.
- Login en dos pasos: contraseña → código de 6 dígitos (correo consola/`tmp/mail`) → `/auth/verify-login` devuelve JWT de 1 día.
- Ventas consumen inventario FIFO por `fecha_ingreso ASC` dentro de una transacción (`config/transaction.js`). IVA fijo 19%. CUFE es simulación SHA-384, sin DIAN.
- Factura: venta → XML UBL (`utils/generatexml.js`) → PDF + XML en ZIP (`utils/sendFacturaEmail.js`). El correo sale por `sendMail` (consola o SMTP).
- Smart City: vista `/smartcity` (admin) + API `/deliveries`; mapa Leaflet/OpenStreetMap, dirección geocodificada con Photon y un marcador por domicilio. Valida stock pero no usa GPS ni rutas reales.

## Convenciones

- Backend por capas: `routes` → `controllers` (HTTP/status) → `services` (reglas, errores en `SCREAMING_SNAKE_CASE`) → `repositories` (SQL crudo parametrizado). Mantén el SQL en repositories.
- Backend es `"type": "module"`: imports con extensión `.js` explícita.
- Frontend es TypeScript estricto (`.ts`/`.tsx`). Los tipos compartidos están en `src/types/api.ts` y `src/types/forms.ts`; los errores de API se normalizan con `src/utils/errors.ts`. React Compiler está activo en `vite.config.js`. Estilos en CSS plano bajo `src/styles/`.
- Usa la instancia `src/config/axios.ts` en vez de `axios` directo, para respetar `VITE_API_URL`.
- `main` es la rama base y `develop` concentra el trabajo actual (se integra por PR). Los workflows de Azure se movieron a `docs/legacy/azure-workflows/` y no se ejecutan; el despliegue es OCI.
- `docs/` está en `.gitignore` por decisión del proyecto. Lo que debe versionarse va en la raíz (`AGENTS.md`, `README.md`, `INICIO_IA.md`, `deploy/oci/`).

## Trampas conocidas

- No reintroduzcas Azure (`@azure/*`, Key Vault, `DefaultAzureCredential`): no hay cuenta ni credenciales.
- Para crear una BD de tenant se usa la conexión administrativa (`DB_ADMIN_DB`, por defecto `postgres`); si el rol no tiene `CREATEDB`, el registro de empresa falla.
- Los dos backends deben responder el mismo contrato. Si cambias un endpoint, actualiza Node y Spring, y verifica con `Backend/npm test` y `BackendSpring/./mvnw test`.
- En OCI no hay registro de contenedores del free tier: las imágenes se compilan fuera (aarch64) y se cargan con `docker load`. No reintroduzcas un `--build` en `deploy/oci/install.sh`.
- El seed demo no debe usar el estado `EN_CAMINO`: la interfaz solo permite pasar de `PENDIENTE` a `ENTREGADO` (la API acepta los tres estados).
- `BackendSpring/` usa la misma normalización de nombre de BD que Node; no la cambies sin migrar `empresas.db_name`.
- Los montos se guardan como `NUMERIC(12,2)`; `pg` los devuelve como string. Convierte con `Number()` antes de operar.
- El XML/PDF se generan en memoria; no escribas archivos en rutas relativas al cwd salvo en `tmp/`.
