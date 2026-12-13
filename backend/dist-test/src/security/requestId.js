import crypto from 'node:crypto';
const VALID_REQUEST_ID = /^[a-zA-Z0-9._-]{8,64}$/;
export function resolveRequestId(rawHeader) {
    const candidate = Array.isArray(rawHeader) ? rawHeader[0] : rawHeader;
    if (typeof candidate === 'string' && VALID_REQUEST_ID.test(candidate.trim())) {
        return candidate.trim();
    }
    return crypto.randomUUID();
}
export function registerRequestIdHook(app) {
    app.addHook('onSend', async (request, reply, payload) => {
        void reply.header('X-Request-Id', String(request.id));
        return payload;
    });
}
//# sourceMappingURL=requestId.js.map