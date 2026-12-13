package com.expensetracker.core.notifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Uses SMTP when {@code spring.mail.host} is set (Mailpit locally, a provider in production);
 * otherwise logs emails so local development works with no mail server.
 */
@Configuration
class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    @Bean
    Mailer mailer(ObjectProvider<JavaMailSender> senders, @Value("${app.mail.from}") String from) {
        JavaMailSender sender = senders.getIfAvailable();
        if (sender == null) {
            log.info("spring.mail.host is not set: emails will be written to the log");
            return (to, subject, body) -> log.info("Email to {}: {}\n{}", to, subject, body);
        }
        return (to, subject, body) -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
        };
    }
}
