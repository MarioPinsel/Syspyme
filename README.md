# Syspyme

Facturador POS educativo para mipymes colombianas. Corre **100% en local** con PostgreSQL 16 y un frontend React + TypeScript. Azure fue retirado del proyecto.

Hay dos backends separados y ambos son funcionales:

- `Backend/` — Node/Express en `http://localhost:3000`.
- `BackendSpring/` — Spring Boot 4 / Java 25 en `http://localhost:8080`.

## Arranque rápido

Requisitos: Node.js 22+, Java 25 y PostgreSQL 16.

```bash
bash scripts/local-db.sh init

# Backend Node
cd Backend
cp .env.example .env
npm install
npm run dev
```

```bash
# Backend Spring (otra terminal)
cd BackendSpring
cp .env.example .env
./mvnw spring-boot:run
```

```bash
# Frontend (otra terminal)
cd Frontend
cp .env.example .env
npm install
npm run dev:spring   # o npm run dev:node
```

- Frontend: `http://localhost:5173`
- Node: `http://localhost:3000/health`
- Spring: `http://localhost:8080/health`
- Correos locales: `Backend/tmp/mail` o `BackendSpring/tmp/mail` según el backend.

## Usuario demo

Para crear datos de prueba fijos:

```bash
cd Backend
npm run seed:demo
```

Credenciales:

```text
Empresa:  Demo SAS
Usuario:  demo@syspyme.local
Handle:   demo
Password: Demo1234!
```

El código de verificación aparece en la consola del backend elegido.

## Verificación

```bash
cd Backend && npm test
cd BackendSpring && ./mvnw test
cd Frontend && npm run lint && npm run build
```

- `Backend/npm test`: 10 pruebas de contrato.
- `BackendSpring/./mvnw test`: 14 pruebas con Spring Boot (auth, roles, multi-tenant, CRUD, ventas, errores, CORS y rate limit).
- El smoke de Node también puede apuntar a Spring:
  `cd Backend && SMOKE_BASE_URL=http://localhost:8080 node scripts/smoke.mjs`.

## Estructura

- `Backend/` — API Express 5 original, PostgreSQL, multiempresa con una BD por empresa.
- `BackendSpring/` — nueva API Spring Boot 4 (Java 25), con paridad funcional del flujo principal.
- `Frontend/` — React 19 + TypeScript + Vite 7.
- `docs/` — contexto del proyecto y arquitectura.
- `docs/legacy/azure-workflows/` — workflows de Azure desactivados.

## Fases

1. **Local y sin Azure** — completado.
2. **Frontend JavaScript → TypeScript** — completado (typecheck, lint y build en verde).
3. **Backend Node/Express → Spring Boot** — completado en local; ambos backends conviven por ahora.
4. Despliegue en OCI (proxy + contenedores separados para frontend y backend).
5. Smart City (prototipo con Leaflet/OpenStreetMap y datos simulados).
6. Docker (se hará cuando el proyecto esté estable, antes de OCI).

Consulta `AGENTS.md` para las convenciones y trampas del repositorio.
