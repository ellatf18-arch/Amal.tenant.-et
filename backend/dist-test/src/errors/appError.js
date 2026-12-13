import { sanitizeLogText } from '../logging/logger.js';
export class AppError extends Error {
    statusCode;
    code;
    details;
    constructor(statusCode, code, message, details) {
        super(message);
        this.name = 'AppError';
        this.statusCode = statusCode;
        this.code = code;
        this.details = details;
    }
}
export class ValidationError extends AppError {
    constructor(message, details = []) {
        super(422, 'VALIDATION_ERROR', message, details);
        this.name = 'ValidationError';
    }
}
export class BadRequestError extends AppError {
    constructor(message = 'Malformed request') {
        super(400, 'BAD_REQUEST', message);
        this.name = 'BadRequestError';
    }
}
export class AuthenticationError extends AppError {
    constructor(message = 'Authentication required') {
        super(401, 'AUTHENTICATION_REQUIRED', message);
        this.name = 'AuthenticationError';
    }
}
export class ForbiddenError extends AppError {
    constructor(message = 'Access denied') {
        super(403, 'FORBIDDEN', message);
        this.name = 'ForbiddenError';
    }
}
export class NotFoundError extends AppError {
    constructor(message = 'Resource not found') {
        super(404, 'NOT_FOUND', message);
        this.name = 'NotFoundError';
    }
}
export class RateLimitError extends AppError {
    retryAfterSeconds;
    constructor(retryAfterSeconds, message = 'Too many requests, please try again later') {
        super(429, 'RATE_LIMIT_EXCEEDED', message);
        this.name = 'RateLimitError';
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
export class ServiceUnavailableError extends AppError {
    constructor(message = 'Service temporarily unavailable') {
        super(503, 'SERVICE_UNAVAILABLE', message);
        this.name = 'ServiceUnavailableError';
    }
}
export class NotImplementedError extends AppError {
    constructor(message = 'Endpoint planned for upcoming phase') {
        super(501, 'NOT_IMPLEMENTED', message);
        this.name = 'NotImplementedError';
    }
}
export function buildErrorHandler() {
    return function centralizedErrorHandler(err, request, reply) {
        const requestId = String(request.id);
        if (err instanceof AppError) {
            if (err instanceof RateLimitError) {
                void reply.header('Retry-After', String(err.retryAfterSeconds));
            }
            const body = {
                error: {
                    code: err.code,
                    message: err.message,
                    requestId,
                    ...(err.details && err.details.length > 0 ? { details: err.details } : {}),
                },
            };
            void reply.status(err.statusCode).send(body);
            return;
        }
        const fastifyErr = err;
        if (fastifyErr.code === 'FST_ERR_CTP_INVALID_MEDIA_TYPE') {
            void reply.status(415).send({
                error: {
                    code: 'BAD_REQUEST',
                    message: 'Unsupported Media Type. Expected application/json',
                    requestId,
                },
            });
            return;
        }
        if (fastifyErr.code === 'FST_ERR_CTP_BODY_TOO_LARGE') {
            void reply.status(413).send({
                error: {
                    code: 'BAD_REQUEST',
                    message: 'Request payload exceeds allowed size limit',
                    requestId,
                },
            });
            return;
        }
        if (fastifyErr.statusCode === 400 || fastifyErr instanceof SyntaxError) {
            void reply.status(400).send({
                error: {
                    code: 'BAD_REQUEST',
                    message: 'Malformed JSON request payload',
                    requestId,
                },
            });
            return;
        }
        request.log.error({
            requestId,
            method: request.method,
            url: request.url,
            errName: err.name,
            errMessage: sanitizeLogText(err.message),
        }, 'Unhandled backend error');
        void reply.status(500).send({
            error: {
                code: 'INTERNAL_ERROR',
                message: 'An unexpected internal error occurred',
                requestId,
            },
        });
    };
}
//# sourceMappingURL=appError.js.map