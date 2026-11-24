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

- `npm run dev` — Vite con HMR.
- `npm run lint` — ESLint (debe pasar sin errores).
- `npm run typecheck` — TypeScript en modo estricto, sin emitir archivos.
- `npm run build` — `tsc --noEmit` + build de producción en `dist/`.
- `npm start` — sirve `dist/` con `server.js` en `PORT` o 8080.

## Estado

- TypeScript estricto en todo `src/` (`.ts`/`.tsx`).
- Los cookies de sesión usan `secure` solo cuando el sitio corre sobre HTTPS, para que el login funcione en local.
- No hay tests de frontend todavía; la verificación es `npm run lint && npm run build`.
- Explicación de la migración: `docs/fase-1-typescript.md`.
