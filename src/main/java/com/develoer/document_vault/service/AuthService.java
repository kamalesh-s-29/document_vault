package com.develoer.document_vault.service;

import com.develoer.document_vault.dto.RegisterRequest;
import com.develoer.document_vault.exception.ApiException;
import com.develoer.document_vault.repository.UserRepository;
import com.develoer.document_vault.repository.VerificationTokenRepository;
import com.develoer.document_vault.repository.VerificationTokenRepository.VerificationToken;
import com.develoer.document_vault.util.TokenUtil;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class AuthService {

    private static final long VERIFICATION_HOURS = 24;

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public AuthService(UserRepository userRepository,
                       VerificationTokenRepository tokenRepository,
                       PasswordEncoder passwordEncoder,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public void register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        String name = request.name().trim();

        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }

        long userId;
        try {
            userId = userRepository.create(name, email, passwordEncoder.encode(request.password()));
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }

        String rawToken = TokenUtil.generateToken();
        LocalDateTime expiresAt = LocalDateTime.now(ZoneOffset.UTC).plusHours(VERIFICATION_HOURS);
        tokenRepository.save(userId, TokenUtil.sha256(rawToken), expiresAt);

        emailService.sendVerificationEmail(email, rawToken);
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        VerificationToken token = tokenRepository.findByHash(TokenUtil.sha256(rawToken))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid verification link"));

        if (token.used()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This link was already used");
        }
        if (token.expiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This link has expired");
        }

        userRepository.markEmailVerified(token.userId());
        tokenRepository.markUsed(token.id());
    }
}