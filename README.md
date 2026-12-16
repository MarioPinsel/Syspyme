# Syspyme

Facturador POS educativo para mipymes colombianas con PostgreSQL 16 y frontend React + TypeScript. Corre en local y está desplegado en OCI:

- App: <https://syspyme.duckdns.org> (Spring Boot + Caddy con HTTPS automático).
- Correos y códigos: <http://syspyme.duckdns.org:8025> (Mailpit).

Azure fue retirado del proyecto.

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
# Reiniciar los domicilios demo:
npm run seed:demo -- --reset
```

Credenciales:

```text
Empresa:  Demo SAS
Usuario:  demo@syspyme.local
Handle:   demo
Password: Demo1234!
```

También crea productos `DEMO001`/`DEMO002`, el cliente `1012345678` y tres domicilios Smart City con estados pendiente, pendiente y entregado.

El código de verificación aparece en la consola del backend elegido.

## Smart City

Prototipo funcional en `/smartcity` (requiere sesión de administrador):

- Mapa con Leaflet y OpenStreetMap.
- Búsqueda de dirección con Photon y marcador en el punto encontrado.
- Ajuste manual del punto haciendo clic en el mapa.
- Lista de domicilios con estado: pendiente y completado; la interfaz pasa de pendiente a completado.
- Validación de stock contra inventario.

La API vive en `/deliveries` y existe tanto en Node como en Spring Boot.

## Docker local

Para correr ambos backends y ambos frontends en contenedores:

```bash
docker compose up -d --build
```

| Servicio | URL |
|---|---|
| Frontend Node | `http://localhost:8081` |
| Frontend Spring | `http://localhost:8082` |
| Mailpit | `http://localhost:8025` |
| PostgreSQL | `localhost:5433` |

Cada frontend tiene su nginx con proxy `/api` hacia su backend. La base de Docker es independiente de la base local.

Detalle: `docs/fase-3-docker.md`.

## Despliegue OCI

El entorno público corre en una instancia `VM.Standard.A1.Flex` (aarch64, 1 OCPU / 6 GB) en `mx-queretaro-1`, con Docker Compose:

- `db` (PostgreSQL 16), `mailpit`, `backend-spring`, `frontend-spring` (nginx) y `caddy`.
- Solo se publica el frontend Spring; Node no se despliega allí.
- Las imágenes se compilan para aarch64 y se cargan con `docker load`; el compose de despliegue usa `--no-build`.

```bash
# En la instancia
cd /home/opc/syspyme/deploy/oci
./install.sh          # levanta el stack con las imágenes cargadas
./seed.sh --reset     # recrea la empresa demo y los domicilios
```

Detalle y operación: `deploy/oci/README.md`.

## Verificación

```bash
cd Backend && npm test
cd BackendSpring && ./mvnw test
cd Frontend && npm run lint && npm run build
```

- `Backend/npm test`: 11 pruebas de contrato, incluido Smart City.
- `BackendSpring/./mvnw test`: 15 pruebas con Spring Boot (auth, roles, multi-tenant, CRUD, ventas, Smart City, errores, CORS y rate limit).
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
4. Docker local con contenedores separados — completado.
5. **Smart City** — completado en local (Leaflet/OpenStreetMap y dirección geocodificada).
6. **Despliegue en OCI** — completado (instancia A1, Docker Compose, Caddy con HTTPS, Mailpit y seed demo).

Consulta `AGENTS.md` para las convenciones y trampas del repositorio, e `INICIO_IA.md` para el paquete de contexto que se entrega a un asistente de IA.
