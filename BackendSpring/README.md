# Syspyme — Backend Spring Boot

Reescritura del backend Node/Express en Spring Boot 4 (Java 25). Durante la Fase 2 conviven:

- `Backend/` — implementación Node original, usada como referencia y para pruebas de paridad.
- `BackendSpring/` — implementación nueva en Spring Boot.

## Requisitos

- Java 25
- PostgreSQL 16 local
- El cluster local de `scripts/local-db.sh`

## Arranque

```bash
# Desde la raíz
bash scripts/local-db.sh init

cd BackendSpring
cp .env.example .env
./mvnw spring-boot:run
```

La API queda en `http://localhost:8080`:

```bash
curl http://localhost:8080/health
# {"status":"ok"}
```

## Configuración

Usa las mismas variables que el backend Node:

- `PORT` (default 8080)
- `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `DB_ADMIN_DB`, `DB_SSL`
- `JWT_SECRET`
- `CODE_EXPIRATION_MINUTES`
- `CORS_ORIGINS`
- `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM`
- `MAIL_TRANSPORT=console|smtp`

En modo `console`, los correos y las facturas se guardan en `BackendSpring/tmp/mail`.

## Pruebas

```bash
./mvnw test
```

Incluye 15 pruebas: contrato completo, roles, multi-tenant, CRUD de clientes/productos, códigos inválidos/expirados, validaciones, CORS, 404, JSON inválido, rate limit y domicilios Smart City.

También se puede ejecutar el smoke de Node contra Spring Boot:

```bash
cd Backend
SMOKE_BASE_URL=http://localhost:8080 node scripts/smoke.mjs
```

## Estructura

```text
src/main/java/com/syspyme/
  auth/        registro, login, verificación y JWT
  company/     empresas y registros temporales
  customer/    clientes
  inventory/   productos e inventario FIFO
  sale/        ventas, CUFE, XML, PDF y HTML
  delivery/    domicilios simulados Smart City
  mail/        consola/SMTP
  security/    filtros JWT, roles y rate limit
  tenant/      creación y pools de BD por empresa
  config/      propiedades, CORS, esquemas y seguridad
src/main/resources/
  db/schema.sql
  db/schema-companies.sql
  static/logo-syspyme.png
  application.yml
```

## Estado

- Paridad funcional con el backend Node en el flujo principal.
- El XML y la firma siguen siendo simulados: no hay integración DIAN.
- Pendiente: decisiones de despliegue OCI, empaquetado y retiro definitivo de Node.
