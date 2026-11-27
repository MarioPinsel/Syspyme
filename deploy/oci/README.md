# Despliegue OCI (Spring + Caddy)

Instancia A1 en `mx-queretaro-1` con Docker Compose. Solo Spring; Node no se despliega aquí.

## URLs

- App: <https://syspyme.duckdns.org>
- Mailpit (correos y códigos): <http://syspyme.duckdns.org:8025>
- Salud del backend: `/api/actuator/health`

## Servicios

| Servicio | Contenedor |
|---|---|
| PostgreSQL 16 | `syspyme-oci-db-1` |
| Mailpit | `syspyme-oci-mailpit-1` |
| Backend Spring | `syspyme-oci-backend-spring-1` |
| Frontend (nginx) | `syspyme-oci-frontend-spring-1` |
| Caddy (HTTPS) | `syspyme-oci-caddy-1` |

## Cuenta demo

```text
Empresa:  Demo SAS
Empresa contraseña: Demo1234!
Usuario:  demo
Contraseña: Demo1234!
```

Los domicilios de Smart City quedan en `PENDIENTE`, `PENDIENTE` y `ENTREGADO`.

## Operación

```bash
cd /home/opc/syspyme/deploy/oci

./install.sh          # levanta el stack con las imágenes cargadas
./seed.sh --reset     # recrea la empresa demo y los domicilios
docker compose ps
docker compose logs -f backend-spring
```

El archivo `.env` (contraseña de PostgreSQL y `JWT_SECRET`) se genera en el
primer `install.sh` y no se versiona.

## Actualizar la aplicación

Las imágenes se compilan aparte y se cargan con `docker load`:

```bash
docker compose up -d --no-build
```

`install.sh` usa `--no-build` a propósito: el contexto de build apunta fuera de
`deploy/oci` y Docker Compose 5 exige privilegios extra para leerlo.

## Notas

- Caddy renueva el certificado de Let's Encrypt automáticamente.
- Los volúmenes `syspyme_pgdata`, `caddy_data` y `caddy_config` sobreviven a reinicios.
- Puertos abiertos en la security list: 22, 80, 443 y 8025.
