package com.orchestrix.notification.notifier;

/**
 * Abstraction over "how a notification actually gets delivered". Ships with
 * a log-based stub ({@link LogNotificationSender}); swap in a real email/SMS/
 * push provider later without touching the listener that calls this.
 */
public interface NotificationSender {
    void send(String recipientHint, String subject, String body);
}
