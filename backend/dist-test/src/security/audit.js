import { sanitizeLogText } from '../logging/logger.js';
export class FoundationAuditService {
    logger;
    db;
    constructor(logger, db = null) {
        this.logger = logger;
        this.db = db;
    }
    async record(event) {
        const safeEvent = {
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
        // Parameterized insert into audit_logs when PostgreSQL is attached in Phase 4.2+
        try {
            await this.db.query(`INSERT INTO audit_logs (actor_user_id, actor_email, business_id, action, target, source_ip)
         VALUES ($1, $2, $3, $4, $5, $6::inet)`, [
                safeEvent.actorUserId,
                safeEvent.actorEmail,
                safeEvent.businessId,
                safeEvent.action,
                safeEvent.target,
                safeEvent.sourceIp,
            ]);
        }
        catch (err) {
            this.logger.warn('audit_db_write_skipped', {
                requestId: safeEvent.requestId,
                reason: err instanceof Error ? sanitizeLogText(err.message) : 'db_unavailable',
            });
        }
    }
}
//# sourceMappingURL=audit.js.map