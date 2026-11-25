# Syspyme — Backend

API Express 5 (ESM) para el facturador POS educativo Syspyme. Corre completamente en local: PostgreSQL 16, sin Azure y sin Gmail.

## Requisitos

- Node.js 22+
- PostgreSQL 16 instalado

## Arranque local

Desde la raíz del repositorio:

```bash
bash scripts/local-db.sh init   # crea/inicia el cluster y la BD core
cd Backend
cp .env.example .env            # ajusta DB_* y JWT_SECRET
npm install
npm run dev
```

La API queda en `http://localhost:3000` y `GET /health` responde `{"status":"ok"}`.

- El cluster local vive en `~/.local/share/syspyme/pgdata` (puerto 5432).
- `scripts/local-db.sh start|stop|status` controla el cluster.
- `DB_USER` necesita permiso `CREATEDB`: cada empresa registrada crea su propia base.
- Sin SMTP, `MAIL_TRANSPORT=console` guarda los correos en `Backend/tmp/mail`.
- `npm test` ejecuta la suite de contrato (levanta su propio servidor y limpia sus datos).
- `npm run seed:demo` crea/verifica la empresa demo `Demo SAS` con `demo@syspyme.local` / `Demo1234!`, productos, cliente y domicilios Smart City. Funciona contra Node o Spring usando `SEED_BASE_URL=http://localhost:8080`. Usa `npm run seed:demo -- --reset` para dejar solo los tres domicilios demo.
- `npm run smoke` ejecuta el flujo completo contra un backend ya levantado: empresa → verificación → admin → login → cliente → producto → venta.

## Estructura

- `src/routes` → `src/controllers` → `src/services` → `src/repositories`
- `src/config/conectionCore.js`: pool de la BD core
- `src/config/tenantDb.js`: creación y pools de las BD por empresa
- `models/schema.sql`: esquema core
- `models/schema-companies.sql`: esquema de cada empresa
- `scripts/smoke.mjs`: prueba end-to-end local

## Estado

- Sin Azure, sin Key Vault y sin dependencias `@azure/*`.
- Docker y despliegue en OCI quedan para fases posteriores.
- Migración a Spring Boot y frontend a TypeScript: pendientes.
