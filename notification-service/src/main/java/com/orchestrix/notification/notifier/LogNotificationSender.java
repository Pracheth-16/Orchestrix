package com.orchestrix.notification.notifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Stub notification provider: logs at WARN/INFO instead of actually
 * emailing/texting anyone. Sufficient for this build; swap for a real
 * provider (SES, SendGrid, Twilio, ...) behind the same interface later.
 */
@Component
public class LogNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LogNotificationSender.class);

    @Override
    public void send(String recipientHint, String subject, String body) {
        log.info("=== NOTIFICATION (to user {}) === \nSubject: {}\n{}", recipientHint, subject, body);
    }
}
