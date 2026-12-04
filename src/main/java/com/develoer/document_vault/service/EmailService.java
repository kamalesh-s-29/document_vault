package com.develoer.document_vault.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final String frontendUrl;
    private final boolean enabled;
    private final String from;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    public EmailService(@Value("${app.frontend-url}") String frontendUrl,
                        @Value("${app.mail.enabled}") boolean enabled,
                        @Value("${app.mail.from}") String from,
                        ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.frontendUrl = frontendUrl;
        this.enabled = enabled;
        this.from = from;
        this.mailSenderProvider = mailSenderProvider;
    }

    public void sendVerificationEmail(String toEmail, String rawToken) {
        String link = frontendUrl + "/verify-email?token=" + rawToken;

        JavaMailSender sender = enabled ? mailSenderProvider.getIfAvailable() : null;
        if (sender == null) {
            // Development mode only. Never print links like this on a real server.
            log.info("VERIFICATION LINK (email sending is off) for {}: {}", toEmail, link);
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(toEmail);
            message.setSubject("Verify your Document Vault account");
            message.setText("Hello,\n\n"
                    + "Thanks for registering. Open this link to verify your email address:\n\n"
                    + link + "\n\n"
                    + "The link works once and expires in 24 hours.\n"
                    + "If you did not create this account, you can ignore this email.\n");
            sender.send(message);
            log.info("Verification email sent to {}", toEmail);
        } catch (MailException e) {
            // Do not fail registration because the mail server is down. The user can ask for a new link.
            log.error("Could not send verification email to {}", toEmail, e);
        }
    }
}
