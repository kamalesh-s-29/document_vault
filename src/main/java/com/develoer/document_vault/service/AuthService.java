package com.develoer.document_vault.service;

import com.develoer.document_vault.dto.AuthResponse;
import com.develoer.document_vault.dto.LoginRequest;
import com.develoer.document_vault.dto.RegisterRequest;
import com.develoer.document_vault.exception.ApiException;
import com.develoer.document_vault.repository.RefreshTokenRepository;
import com.develoer.document_vault.repository.RefreshTokenRepository.RefreshToken;
import com.develoer.document_vault.repository.UserRepository;
import com.develoer.document_vault.repository.UserRepository.UserAccount;
import com.develoer.document_vault.repository.VerificationTokenRepository;
import com.develoer.document_vault.repository.VerificationTokenRepository.VerificationToken;
import com.develoer.document_vault.security.JwtService;
import com.develoer.document_vault.util.TokenUtil;
import org.springframework.beans.factory.annotation.Value;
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
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_MINUTES = 15;

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final long refreshDays;
    private final String dummyHash;

    public AuthService(UserRepository userRepository,
                       VerificationTokenRepository tokenRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       EmailService emailService,
                       JwtService jwtService,
                       AuditService auditService,
                       @Value("${app.jwt.refresh-days}") long refreshDays) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.refreshDays = refreshDays;
        // Used so a login for an unknown email takes as long as a real one.
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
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

        issueVerificationToken(userId, email);
        auditService.log(userId, "REGISTER", "USER", userId);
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
        auditService.log(token.userId(), "EMAIL_VERIFIED", "USER", token.userId());
    }

    // Always looks the same from outside, so nobody can use it to find out which emails are registered.
    @Transactional
    public void resendVerification(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        userRepository.findByEmail(email).ifPresent(user -> {
            if (!user.emailVerified()) {
                issueVerificationToken(user.id(), email);
            }
        });
    }

    private void issueVerificationToken(long userId, String email) {
        String rawToken = TokenUtil.generateToken();
        LocalDateTime expiresAt = LocalDateTime.now(ZoneOffset.UTC).plusHours(VERIFICATION_HOURS);
        tokenRepository.save(userId, TokenUtil.sha256(rawToken), expiresAt);
        emailService.sendVerificationEmail(email, rawToken);
    }

    // NOT @Transactional on purpose: if it were, the exception we throw after a wrong
    // password would roll back the failed-attempt counter and lockout would never work.
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        UserAccount user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            auditService.log(null, "LOGIN_FAILED", null, null);
            throw invalidCredentials();
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (user.lockedUntil() != null && user.lockedUntil().isAfter(now)) {
            auditService.log(user.id(), "LOGIN_LOCKED", "USER", user.id());
            throw new ApiException(HttpStatus.LOCKED, "Account is temporarily locked. Try again later.");
        }

        if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
            userRepository.recordFailedLogin(user.id(), MAX_FAILED_ATTEMPTS, now.plusMinutes(LOCK_MINUTES));
            auditService.log(user.id(), "LOGIN_FAILED", "USER", user.id());
            throw invalidCredentials();
        }

        if (!user.emailVerified()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Please verify your email before logging in");
        }

        if (user.failedAttempts() > 0 || user.lockedUntil() != null) {
            userRepository.resetFailedLogins(user.id());
        }
        auditService.log(user.id(), "LOGIN_SUCCESS", "USER", user.id());
        return issueTokens(user);
    }

    // Also not @Transactional: revoking all sessions on reuse must survive the exception.
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokenRepository.findByHash(TokenUtil.sha256(rawRefreshToken))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        if (stored.revoked()) {
            throw reuseDetected(stored.userId());
        }
        if (stored.expiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token has expired");
        }
        // Single use: only one request can flip revoked from false to true.
        if (!refreshTokenRepository.revokeIfActive(stored.id())) {
            throw reuseDetected(stored.userId());
        }

        UserAccount user = userRepository.findById(stored.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        return issueTokens(user);
    }

    public void logout(String rawRefreshToken) {
        refreshTokenRepository.revokeByHash(TokenUtil.sha256(rawRefreshToken));
    }

    private AuthResponse issueTokens(UserAccount user) {
        String accessToken = jwtService.generateAccessToken(user.id(), user.email(), user.role());
        String rawRefresh = TokenUtil.generateToken();
        LocalDateTime expiresAt = LocalDateTime.now(ZoneOffset.UTC).plusDays(refreshDays);
        refreshTokenRepository.save(user.id(), TokenUtil.sha256(rawRefresh), expiresAt);
        return new AuthResponse(accessToken, rawRefresh, "Bearer", jwtService.getAccessTtlSeconds());
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }

    // A used token came back: it may have been stolen, so end every session for that user.
    private ApiException reuseDetected(long userId) {
        refreshTokenRepository.revokeAllForUser(userId);
        auditService.log(userId, "TOKEN_REUSE_DETECTED", "USER", userId);
        return new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token was already used. Please log in again.");
    }
}
