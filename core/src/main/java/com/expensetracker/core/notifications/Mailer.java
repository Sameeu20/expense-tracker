package com.expensetracker.core.notifications;

/** Sends a plain-text email. Other modules use this instead of talking to SMTP themselves. */
public interface Mailer {

    void send(String to, String subject, String body);
}
