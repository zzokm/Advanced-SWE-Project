/**
 * Notifications module (owner: Member D).
 *
 * <p>Sends SMS, email and push messages for payment events (FR-22) and retries failed deliveries
 * (FR-23). Public interface: {@code NotificationPort}. Consumes {@code payment.completed} and
 * {@code payment.failed} (see event-contract.md). Owns the tables {@code notification_messages}
 * and {@code notification_attempts} (ADR-003).
 */
package com.paylink.notifications;
