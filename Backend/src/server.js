import express from 'express';
import cors from 'cors';
import authRouter from './routes/authRouter.js';
import inventoryRouter from './routes/inventoryRouter.js'
import customersRouter from './routes/customersRouter.js';
import salesRouter from './routes/salesRouter.js'
import statsRouter from './routes/statsRouter.js';
import deliveriesRouter from './routes/deliveriesRouter.js';
import { pool } from './config/conectionCore.js';
import { corsConfig } from './config/cors.js';

const app = express();
app.disable('x-powered-by');

app.use((req, res, next) => {
    res.set('X-Content-Type-Options', 'nosniff');
    res.set('X-Frame-Options', 'DENY');
    res.set('Referrer-Policy', 'no-referrer');
    next();
});
app.use(express.json({ limit: '1mb' }));
app.use(cors(corsConfig));

app.get('/health', async (req, res) => {
    try {
        await pool.query('SELECT 1');
        res.json({ status: 'ok' });
    } catch (error) {
        res.status(503).json({ status: 'error', message: 'Base de datos no disponible' });
    }
});

app.use('/auth', authRouter)
app.use('/inventory', inventoryRouter)
app.use('/customers', customersRouter)
app.use('/sales', salesRouter)
app.use('/dashboard', statsRouter)
app.use('/deliveries', deliveriesRouter)

app.use((err, req, res, next) => {
    if (res.headersSent) return next(err);
    if (err?.type === 'entity.parse.failed') {
        return res.status(400).json({ error: 'JSON inválido.' });
    }
    console.error('Error no manejado:', err?.message || err);
    return res.status(500).json({ error: 'Error interno del servidor.' });
});

export default app;
