const buckets = new Map();

export function rateLimit({ windowMs = 15 * 60 * 1000, max = 20, keyPrefix = 'global' } = {}) {
    return function rateLimitMiddleware(req, res, next) {
        const now = Date.now();
        const key = `${keyPrefix}:${req.ip}`;
        const bucket = buckets.get(key);

        if (!bucket || bucket.resetAt <= now) {
            buckets.set(key, { count: 1, resetAt: now + windowMs });
            return next();
        }

        bucket.count += 1;
        if (bucket.count > max) {
            const retryAfter = Math.ceil((bucket.resetAt - now) / 1000);
            res.set('Retry-After', String(retryAfter));
            return res.status(429).json({ error: 'Demasiados intentos. Intenta de nuevo más tarde.' });
        }

        return next();
    };
}
