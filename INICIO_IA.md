# INICIO_IA.md — Paquete de contexto para asistentes de IA

> Este archivo sirve para inicializar a una IA en el proyecto Syspyme. Se puede
> pasar completo, o copiar la sección **1** como prompt y adjuntar el repositorio.
> No contiene contraseñas ni llaves: los secretos viven en archivos `.env` locales
> y en la instancia, que están fuera de Git.

## 1. Prompt listo para copiar

```text
Actúa como ingeniero de software senior y arquitecto del proyecto Syspyme
(facturador POS educativo multiempresa para mipymes colombianas).

Te comparto el contexto del repositorio en INICIO_IA.md y AGENTS.md.
Con esa información, devuélveme TODAS las instrucciones necesarias para:
1. Preparar el entorno local desde cero (base de datos, backends y frontend).
2. Ejecutar pruebas y verificar calidad en Node, Spring Boot y Frontend.
3. Levantar el entorno Docker local y la demo.
4. Entender la arquitectura multiempresa, la autenticación y el contrato de API.
5. Desplegar o actualizar el entorno OCI (deploy/oci) sin salir del free tier.
6. Trabajar con Git (ramas, commits y PR hacia main).
7. Diagnosticar errores comunes y aplicar las convenciones del repositorio.
8. Proponer los siguientes pasos técnicos, priorizados y con comandos exactos.

Formato de respuesta: pasos numerados, con comandos copiables, archivos
implicados y una comprobación de éxito al final de cada bloque.
```

## 2. Resumen del proyecto

- **Producto:** POS multiempresa con autenticación en dos pasos, clientes, inventario
  con lotes FIFO, ventas, facturación simulada (XML UBL, CUFE SHA-384, PDF y correo),
  dashboard y prototipo Smart City de domicilios con mapa.
- **Estado:** todas las fases están completas. Migración a TypeScript, backend Spring
  Boot 4 / Java 25 con paridad frente a Node, Docker local, Smart City y despliegue
  en OCI funcionando.
- **Alcance excluido:** DIAN real, pagos, app nativa, GPS real y servicios pagos.
- **Repositorio:** `git@github.com:MarioPinsel/Syspyme.git`. Rama activa `develop`;
  `main` es la rama base y se actualiza por PR.

### URLs y demo

- App desplegada: <https://syspyme.duckdns.org>
- Correos y códigos (Mailpit): <http://syspyme.duckdns.org:8025>
- Salud del backend: `/api/actuator/health`

```text
Empresa:            Demo SAS
Contraseña empresa: Demo1234!
Usuario:            demo
Contraseña:         Demo1234!
```

Domicilios demo: dos `PENDIENTE` y uno `ENTREGADO`.

## 3. Mapa del repositorio

| Ruta | Contenido |
| --- | --- |
| `Backend/` | API Express 5 original (Node 22, ESM). Incluye `scripts/seed-demo.mjs` y `scripts/smoke.mjs`. |
| `BackendSpring/` | API Spring Boot 4 / Java 25 con paridad del flujo principal. |
| `Frontend/` | React 19 + TypeScript + Vite 7, estilos CSS planos. |
| `deploy/oci/` | Despliegue real: `compose.yaml`, `Caddyfile`, `install.sh`, `seed.sh` y `README.md`. |
| `compose.yaml` | Stack Docker local con PostgreSQL, Mailpit, dos backends y dos frontends. |
| `scripts/local-db.sh` | Crea/inicia/detiene el PostgreSQL local. |
| `docs/` | Contexto, arquitectura y fases (ignorado por Git; ver sección 9). |
| `AGENTS.md` | Convenciones y trampas para asistentes de IA. |
| `deploy/oci/README.md` | Operación del entorno desplegado. |

## 4. Stack

- Node.js 22+ y Express 5; Spring Boot 4 con Java 25; React 19, TypeScript estricto
  y Vite 7; PostgreSQL 16; Docker y Docker Compose; Caddy 2 (HTTPS automático);
  Mailpit; Leaflet/OpenStreetMap y Photon para geocodificación.
- Infraestructura: OCI `mx-queretaro-1`, instancia `VM.Standard.A1.Flex` (aarch64),
  1 OCPU / 6 GB, dentro de Always Free. Terraform queda como referencia del
  aprovisionamiento; las llaves y el estado viven fuera del repositorio.

## 5. Comandos

### Entorno local

```bash
bash scripts/local-db.sh init

cd Backend && cp .env.example .env && npm install && npm run dev
cd BackendSpring && cp .env.example .env && ./mvnw spring-boot:run
cd Frontend && cp .env.example .env && npm install && npm run dev:spring
```

- Cluster local: `~/.local/share/syspyme/pgdata`, puerto 5432.
- Correos locales: `Backend/tmp/mail` o `BackendSpring/tmp/mail` según backend.

### Pruebas y calidad

```bash
cd Backend && npm test                     # 11 pruebas de contrato
cd BackendSpring && ./mvnw test            # 15 pruebas de paridad
cd Frontend && npm run lint && npm run typecheck && npm run build
```

Smoke de Node apuntando a Spring:

```bash
cd Backend && SMOKE_BASE_URL=http://localhost:8080 node scripts/smoke.mjs
```

### Seed demo local

```bash
cd Backend && npm run seed:demo           # agrega/reinicia datos demo con --reset
```

### Docker local

```bash
docker compose up -d --build
```

| Servicio | URL |
| --- | --- |
| Frontend Node | <http://localhost:8081> |
| Frontend Spring | <http://localhost:8082> |
| Mailpit | <http://localhost:8025> |
| PostgreSQL | `localhost:5433` |

### Despliegue OCI

```bash
cd /home/opc/syspyme/deploy/oci
./install.sh            # usa --no-build: las imágenes se cargan con docker load
./seed.sh --reset       # recrea la empresa demo y los domicilios
docker compose ps
docker compose logs -f backend-spring
```

Servicios en la instancia: `db`, `mailpit`, `backend-spring`, `frontend-spring` y
`caddy`. Solo se publica el frontend Spring; Node no se despliega en OCI.
Puertos abiertos en la security list: 22, 80, 443 y 8025. `.env` se genera en la
instancia con contraseña de PostgreSQL y `JWT_SECRET` aleatorios.

## 6. Arquitectura y contrato

- **Multiempresa:** BD core con `empresas` y `temp_Empresas`; cada empresa tiene su
  propia base PostgreSQL (`empresas.db_name`). El pool de cada tenant se cachea en
  memoria. Al verificar una empresa se crea su BD y se aplica el esquema de compañía.
- **Login en dos pasos:** `POST /auth/login` con empresa, contraseña de empresa,
  usuario y contraseña → código de 6 dígitos por correo → `POST /auth/verify-login`
  devuelve un JWT de 1 día. El primer usuario de la empresa es `admin`.
- **Ventas:** consumen inventario FIFO por `fecha_ingreso ASC` dentro de una
  transacción; rollback si no hay stock. IVA fijo 19%.
- **Facturación simulada:** venta → XML UBL → CUFE SHA-384 → PDF y XML en ZIP →
  correo por consola o SMTP (Mailpit).
- **Smart City:** `/smartcity` (admin) y API `/deliveries`; mapa Leaflet con un
  marcador por domicilio, dirección geocodificada con Photon limitada a Bogotá.
  Valida stock; no hay GPS ni rutas reales.
- **Rutas principales (Spring y Node):** `/auth/*`, `/customers/*`, `/inventory/*`,
  `/sales/*`, `/dashboard/stats`, `/deliveries`, `/health`.

## 7. Variables de entorno y secretos

- Backend: `PORT`, `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`,
  `DB_ADMIN_DB`, `DB_SSL`, `JWT_SECRET`, `CODE_EXPIRATION_MINUTES`,
  `CORS_ORIGINS`, `MAIL_TRANSPORT`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`,
  `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM`.
- Frontend: `VITE_API_URL` (en Docker y OCI: `/api`).
- `DB_USER` necesita `CREATEDB` porque cada empresa tiene su propia base.
- No se versionan `.env`, llaves SSH, llaves API ni el estado de Terraform.

## 8. Convenciones y trampas

- Backend por capas: `routes` → `controllers` → `services` (errores en
  `SCREAMING_SNAKE_CASE`) → `repositories` (SQL parametrizado).
- `Backend/` es ESM (`import` con `.js` explícito). El frontend es TypeScript
  estricto y usa la instancia `src/config/axios.ts`.
- Todo cambio de contrato se hace en Node y en Spring, y se valida con ambas suites.
- `docker compose up --build` falla en OCI (`additional privileges requested`)
  porque los contextos de build están fuera de `deploy/oci`: las imágenes se
  compilan aparte y se cargan con `docker load`; `install.sh` usa `--no-build`.
- En OCI el free tier no ofrece registro de contenedores: no hay OCIR en el flujo.
- No reintroducir Azure (`@azure/*`, Key Vault, `DefaultAzureCredential`).
- Los montos son `NUMERIC(12,2)` y `pg` los devuelve como string: convertir con
  `Number()` antes de operar.
- El seed debe usar solo estados que la interfaz pueda recorrer; no usar `EN_CAMINO`.

## 9. Git

- Remoto: `origin` → `git@github.com:MarioPinsel/Syspyme.git`.
- `main` es la rama base publicada; `develop` concentra el trabajo de las fases 1–4
  y el despliegue OCI. El flujo recomendado es rama corta → commit → PR a `main`.
- Commits en estilo convencional (`feat`, `fix`, `docs`, `chore`, `test`).
- `docs/` está en `.gitignore` por decisión del proyecto (documentación local).
  Lo que debe viajar en Git va en la raíz (`AGENTS.md`, `README.md`,
  `INICIO_IA.md`, `deploy/oci/`).

## 10. Preguntas que la IA debe poder responder

1. ¿Cómo levanto todo en local desde cero y cómo verifico que funciona?
2. ¿Cómo creo datos demo y cómo entro a la app?
3. ¿Cómo funciona una venta, el FIFO y el rollback?
4. ¿Cómo se aísla cada empresa y cómo se crea una empresa nueva?
5. ¿Cómo se actualiza el despliegue en OCI y dónde se ven los correos?
6. ¿Qué debo tocar si cambio un endpoint y cómo lo pruebo en ambos backends?
7. ¿Qué está fuera de alcance y qué no debe reintroducirse?
8. ¿Qué sigue después de la entrega?
