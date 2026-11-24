import 'dotenv/config';
import path from 'path';
import { pathToFileURL } from 'url';
import server from './server.js';
import { ensureCoreSchema, pool as corePool } from './config/conectionCore.js';
import { closeTenantPools } from './config/tenantDb.js';

export async function startServer({ port = Number(process.env.PORT || 3000) } = {}) {
    if (!process.env.JWT_SECRET) {
        throw new Error('Falta JWT_SECRET en el entorno. Revisa Backend/.env');
    }

    await ensureCoreSchema();

    return await new Promise((resolve, reject) => {
        const httpServer = server.listen(port, () => {
            const address = httpServer.address();
            console.log(`Servidor funcionando en http://localhost:${address.port}`);
            resolve(httpServer);
        });
        httpServer.on('error', reject);
    });
}

export async function stopServer(httpServer) {
    if (httpServer) {
        await new Promise((resolve) => httpServer.close(resolve));
    }
    await closeTenantPools();
    await corePool.end().catch(() => {});
}

const isMain = process.argv[1]
    && pathToFileURL(path.resolve(process.argv[1])).href === import.meta.url;

if (isMain) {
    const httpServer = await startServer();

    async function shutdown(signal) {
        console.log(`${signal} recibido, cerrando servidor...`);
        await stopServer(httpServer);
        process.exit(0);
    }

    process.on('SIGTERM', () => shutdown('SIGTERM'));
    process.on('SIGINT', () => shutdown('SIGINT'));
}
