# Syspyme — Frontend

React 19 + Vite 7. Consume la API local del backend (`http://localhost:3000`).

## Arranque local

```bash
cd Frontend
cp .env.example .env   # VITE_API_URL=http://localhost:3000
npm install
npm run dev
```

Abre `http://localhost:5173`.

## Comandos

- `npm run dev` — Vite con HMR usando `VITE_API_URL` de `.env`.
- `npm run dev:node` — Vite apuntando al backend Node (`http://localhost:3000`).
- `npm run dev:spring` — Vite apuntando al backend Spring (`http://localhost:8080`).
- `npm run lint` — ESLint (debe pasar sin errores).
- `npm run typecheck` — TypeScript en modo estricto, sin emitir archivos.
- `npm run build` — `tsc --noEmit` + build de producción en `dist/`.
- `npm run build:node` / `npm run build:spring` — build con la URL del backend correspondiente.
- `npm start` — sirve `dist/` con `server.js` en `PORT` o 8080.

## Backends

El frontend puede apuntar a cualquiera de los dos backends:

- Node/Express: `http://localhost:3000`
- Spring Boot: `http://localhost:8080`

Los archivos `.env.node` y `.env.spring` contienen esas URLs. `.env` es local y está ignorado por git; `.env.example` documenta la variable.

En OCI se reemplazará la URL absoluta por un proxy (`/api`) y cada backend tendrá su propio contenedor.

## Estado

- TypeScript estricto en todo `src/` (`.ts`/`.tsx`).
- Los cookies de sesión usan `secure` solo cuando el sitio corre sobre HTTPS, para que el login funcione en local.
- No hay tests de frontend todavía; la verificación es `npm run lint && npm run build`.
- Explicación de la migración: `docs/fase-1-typescript.md`.
