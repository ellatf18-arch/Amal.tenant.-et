import type { DatabasePool } from '../db/pool.js';
import type { StructuredLogger } from '../logging/logger.js';
import { sanitizeLogText } from '../logging/logger.js';

export interface AuditEventInput {
  actorUserId: string | null;
  actorEmail: string;
  businessId: string | null;
  action: string;
  target: string;
  sourceIp: string | null;
  requestId: string;
}

export interface AuditService {
  record(event: AuditEventInput): Promise<void>;
}

export class FoundationAuditService implements AuditService {
  constructor(
    private readonly logger: StructuredLogger,
    private readonly db: DatabasePool | null = null,
  ) {}

  async record(event: AuditEventInput): Promise<void> {
    const safeEvent: AuditEventInput = {
      actorUserId: event.actorUserId,
      actorEmail: sanitizeLogText(event.actorEmail),
      businessId: event.businessId,
      action: sanitizeLogText(event.action),
      target: sanitizeLogText(event.target),
      sourceIp: event.sourceIp,
      requestId: event.requestId,
    };

    this.logger.info('audit_event', { ...safeEvent });

    if (!this.db || !this.db.isConfigured()) {
      return;
    }

    // Persist authenticated events inside a transaction with the actor's
    // transaction-local RLS identity. Anonymous events remain in structured logs.
    if (!safeEvent.actorUserId) {
      return;
    }

    try {
      await this.db.withUserTransaction(safeEvent.actorUserId, (client) =>
        client.query(
          `INSERT INTO audit_logs (actor_user_id, actor_email, business_id, action, target, source_ip)
           VALUES ($1, $2, $3, $4, $5, $6::inet)`,
          [
            safeEvent.actorUserId,
            safeEvent.actorEmail,
            safeEvent.businessId,
            safeEvent.action,
            safeEvent.target,
            safeEvent.sourceIp,
          ],
        ),
      );
    } catch (err) {
      this.logger.warn('audit_db_write_skipped', {
        requestId: safeEvent.requestId,
        reason: err instanceof Error ? sanitizeLogText(err.message) : 'db_unavailable',
      });
    }
  }
}
