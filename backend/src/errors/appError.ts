import type { FastifyError, FastifyReply, FastifyRequest } from 'fastify';
import { sanitizeLogText } from '../logging/logger.js';

export type ErrorCode =
  | 'VALIDATION_ERROR'
  | 'BAD_REQUEST'
  | 'AUTHENTICATION_REQUIRED'
  | 'FORBIDDEN'
  | 'NOT_FOUND'
  | 'CONFLICT'
  | 'RATE_LIMIT_EXCEEDED'
  | 'SERVICE_UNAVAILABLE'
  | 'NOT_IMPLEMENTED'
  | 'INTERNAL_ERROR';

export interface ValidationIssue {
  field: string;
  message: string;
}

export class AppError extends Error {
  public readonly statusCode: number;
  public readonly code: ErrorCode;
  public readonly details: ValidationIssue[] | undefined;

  constructor(
    statusCode: number,
    code: ErrorCode,
    message: string,
    details?: ValidationIssue[],
  ) {
    super(message);
    this.name = 'AppError';
    this.statusCode = statusCode;
    this.code = code;
    this.details = details;
  }
}

export class ValidationError extends AppError {
  constructor(message: string, details: ValidationIssue[] = []) {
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
  public readonly retryAfterSeconds: number;

  constructor(retryAfterSeconds: number, message = 'Too many requests, please try again later') {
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

export interface SafeErrorResponseBody {
  error: {
    code: ErrorCode;
    message: string;
    requestId: string;
    details?: ValidationIssue[];
  };
}

export function buildErrorHandler() {
  return function centralizedErrorHandler(
    err: FastifyError | Error,
    request: FastifyRequest,
    reply: FastifyReply,
  ): void {
    const requestId = String(request.id);

    if (err instanceof AppError) {
      if (err instanceof RateLimitError) {
        void reply.header('Retry-After', String(err.retryAfterSeconds));
      }
      const body: SafeErrorResponseBody = {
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

    const fastifyErr = err as FastifyError;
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

    request.log.error(
      {
        requestId,
        method: request.method,
        url: request.url,
        errName: err.name,
        errMessage: sanitizeLogText(err.message),
      },
      'Unhandled backend error',
    );

    void reply.status(500).send({
      error: {
        code: 'INTERNAL_ERROR',
        message: 'An unexpected internal error occurred',
        requestId,
      },
    });
  };
}
