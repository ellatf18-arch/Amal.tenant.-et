import { ServiceUnavailableError } from '../errors/appError.js';

export interface PasswordResetEmailPayload {
  toEmail: string;
  resetToken: string;
  expiresAt: Date;
}

export interface EmailDeliveryService {
  isConfigured(): boolean;
  sendPasswordResetEmail(payload: PasswordResetEmailPayload): Promise<void>;
}

/**
 * Default fail-closed email delivery service when no SMTP / transactional email
 * provider is configured. Prevents creating undeliverable password-reset flows
 * or leaking reset tokens in HTTP responses or logs.
 */
export class UnconfiguredEmailDeliveryService implements EmailDeliveryService {
  isConfigured(): boolean {
    return false;
  }

  async sendPasswordResetEmail(_payload: PasswordResetEmailPayload): Promise<void> {
    throw new ServiceUnavailableError(
      'Password reset email delivery is unavailable: no email provider is configured',
    );
  }
}
