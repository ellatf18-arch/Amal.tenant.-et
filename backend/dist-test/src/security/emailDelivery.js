import { ServiceUnavailableError } from '../errors/appError.js';
/**
 * Default fail-closed email delivery service when no SMTP / transactional email
 * provider is configured. Prevents creating undeliverable password-reset flows
 * or leaking reset tokens in HTTP responses or logs.
 */
export class UnconfiguredEmailDeliveryService {
    isConfigured() {
        return false;
    }
    async sendPasswordResetEmail(_payload) {
        throw new ServiceUnavailableError('Password reset email delivery is unavailable: no email provider is configured');
    }
}
//# sourceMappingURL=emailDelivery.js.map