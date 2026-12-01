package com.develoer.document_vault.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final String baseUrl;

    public EmailService(@Value("${app.base-url}") String baseUrl) {
        this.baseUrl = baseUrl;
    }

    // Development version: prints the link. We replace this with real SMTP later.
    public void sendVerificationEmail(String toEmail, String rawToken) {
        String link = baseUrl + "/api/auth/verify-email?token=" + rawToken;
        log.info("VERIFICATION LINK for {}: {}", toEmail, link);
    }
}
