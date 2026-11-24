# Syspyme

Facturador POS educativo para mipymes colombianas. Actualmente corre **100% en local**: PostgreSQL 16, backend Express y frontend React. Azure fue retirado del proyecto.

## Arranque rápido

Requisitos: Node.js 22+ y PostgreSQL 16 instalado.

```bash
bash scripts/local-db.sh init

cd Backend
cp .env.example .env
npm install
npm run dev
```

En otra terminal:

```bash
cd Frontend
cp .env.example .env
npm install
npm run dev
```

- Frontend: `http://localhost:5173`
- Backend: `http://localhost:3000` (`GET /health`)
- Correos locales: `Backend/tmp/mail` (transporte `console`) o SMTP configurable.

## Verificación

```bash
cd Backend && npm test
cd Frontend && npm run lint && npm run build
```

`npm test` levanta su propio servidor y prueba health, auth en dos pasos, cliente, producto, venta, FIFO, rollback, escape de HTML y aislamiento entre empresas. `npm run smoke` sigue disponible para un recorrido manual contra un backend ya levantado.

## Estructura

- `Backend/` — API Express 5 original, PostgreSQL, multiempresa con una BD por empresa.
- `BackendSpring/` — nueva API Spring Boot 4 (Java 25), con paridad funcional del flujo principal.
- `Frontend/` — React 19 + TypeScript + Vite 7.
- `docs/` — contexto del proyecto y arquitectura.
- `docs/legacy/azure-workflows/` — workflows de Azure desactivados.

## Fases

1. **Local y sin Azure** — completado.
2. **Frontend JavaScript → TypeScript** — completado (typecheck, lint y build en verde).
3. **Backend Node/Express → Spring Boot** — en curso (`BackendSpring/` ya cubre el flujo principal).
4. Despliegue en OCI.
5. Smart City (prototipo con Leaflet/OpenStreetMap y datos simulados).
6. Docker (se hará cuando el proyecto esté estable, antes de OCI).

Consulta `AGENTS.md` para las convenciones y trampas del repositorio.
