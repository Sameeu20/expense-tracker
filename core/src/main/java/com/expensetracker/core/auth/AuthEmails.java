package com.expensetracker.core.auth;

import com.expensetracker.core.notifications.Mailer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends verification and reset emails once the transaction that created the token has committed. */
@Component
class AuthEmails {

    private static final Logger log = LoggerFactory.getLogger(AuthEmails.class);

    private final Mailer mailer;
    private final AuthProperties properties;

    AuthEmails(Mailer mailer, AuthProperties properties) {
        this.mailer = mailer;
        this.properties = properties;
    }

    @TransactionalEventListener
    void on(AuthEvents.VerificationRequested event) {
        String link = properties.webBaseUrl() + "/verify-email?token=" + event.token();
        send(event.email(), "Verify your email for Expense Tracker",
                "Hi " + event.displayName() + ",\n\n"
                        + "Confirm your email address by opening this link:\n" + link + "\n\n"
                        + "The link expires in " + properties.verifyEmailTtl().toHours() + " hours. "
                        + "If you did not sign up, you can ignore this email.\n");
    }

    @TransactionalEventListener
    void on(AuthEvents.PasswordResetRequested event) {
        String link = properties.webBaseUrl() + "/reset-password?token=" + event.token();
        send(event.email(), "Reset your Expense Tracker password",
                "Hi " + event.displayName() + ",\n\n"
                        + "Someone asked to reset your password. To choose a new one, open:\n" + link + "\n\n"
                        + "The link expires in " + properties.resetPasswordTtl().toMinutes() + " minutes. "
                        + "If this was not you, ignore this email; your password stays the same.\n");
    }

    private void send(String to, String subject, String body) {
        try {
            mailer.send(to, subject, body);
        } catch (RuntimeException e) {
            // The account change has committed; a failed email must not turn into a 500 for the user.
            log.error("Could not send '{}' email: {}", subject, e.getMessage());
        }
    }
}
