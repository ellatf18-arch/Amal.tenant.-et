import { RateLimitError } from '../errors/appError.js';
/**
 * Process-local in-memory rate limit store.
 *
 * IMPORTANT ARCHITECTURE LIMITATION:
 * Buckets live only inside this Node.js process's memory. This does NOT provide
 * distributed rate limiting across multiple backend replicas/instances in production.
 * Before multi-instance production scaling, bind a shared store (e.g., Redis)
 * implementing `RateLimitStore`.
 */
export class InMemoryRateLimitStore {
    buckets = new Map();
    maxTrackedKeys;
    constructor(maxTrackedKeys = 50_000) {
        this.maxTrackedKeys = maxTrackedKeys;
    }
    consume(key, limit, windowMs, nowMs = Date.now()) {
        const existing = this.buckets.get(key);
        let entry;
        if (!existing || nowMs - existing.windowStartMs >= windowMs) {
            if (this.buckets.size >= this.maxTrackedKeys) {
                this.evictExpired(nowMs, windowMs);
                if (this.buckets.size >= this.maxTrackedKeys) {
                    const oldestKey = this.buckets.keys().next().value;
                    if (oldestKey !== undefined)
                        this.buckets.delete(oldestKey);
                }
            }
            entry = { count: 1, windowStartMs: nowMs };
            this.buckets.set(key, entry);
        }
        else {
            entry = { count: existing.count + 1, windowStartMs: existing.windowStartMs };
            this.buckets.set(key, entry);
        }
        const windowEndMs = entry.windowStartMs + windowMs;
        const resetEpochSeconds = Math.ceil(windowEndMs / 1000);
        const retryAfterSeconds = Math.max(1, Math.ceil((windowEndMs - nowMs) / 1000));
        const remaining = Math.max(0, limit - entry.count);
        return {
            allowed: entry.count <= limit,
            limit,
            remaining,
            resetEpochSeconds,
            retryAfterSeconds,
        };
    }
    evictExpired(nowMs, windowMs) {
        for (const [k, v] of this.buckets.entries()) {
            if (nowMs - v.windowStartMs >= windowMs) {
                this.buckets.delete(k);
            }
        }
    }
}
function defaultKeyForRequest(request, bucketGroup) {
    return `${bucketGroup}:${request.ip}`;
}
export function registerRateLimiting(app, config, store = new InMemoryRateLimitStore(), nowProvider = () => Date.now()) {
    app.addHook('onRequest', async (request, reply) => {
        const rawPath = request.url.split('?')[0] ?? request.url;
        const path = rawPath.toLowerCase();
        // Skip health probes from consumer throttling so orchestrators never flap
        if (path === '/health' || path === '/health/live' || path === '/health/ready') {
            return;
        }
        const isAuthRoute = path.startsWith('/api/v1/auth/');
        const group = isAuthRoute ? 'auth' : 'api';
        const limit = isAuthRoute ? config.rateLimit.authMaxRequests : config.rateLimit.maxRequests;
        const key = defaultKeyForRequest(request, group);
        const decision = await store.consume(key, limit, config.rateLimit.windowMs, nowProvider());
        void reply.header('X-RateLimit-Limit', String(decision.limit));
        void reply.header('X-RateLimit-Remaining', String(decision.remaining));
        void reply.header('X-RateLimit-Reset', String(decision.resetEpochSeconds));
        if (!decision.allowed) {
            throw new RateLimitError(decision.retryAfterSeconds);
        }
    });
}
//# sourceMappingURL=rateLimiter.js.map