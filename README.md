# Document Vault

A secure document vault: files are encrypted before they are stored and shared through
expiring, optionally password-protected links. Every important action is written to an audit log.

**Stack:** Java 21, Spring Boot, Spring Security (JWT), JDBC, MySQL, React (Vite).

## Security features
- Passwords hashed with BCrypt; email verification before login
- Short-lived JWT access tokens, rotating single-use refresh tokens, reuse detection
- Account lockout after 5 failed logins; rate limiting on login and public share endpoints
- Per-file AES-256-GCM encryption; each file key is wrapped with a master key
- Expiring share links with download limits, optional password and instant revoke; only token hashes are stored
- Ownership checked on the server for every file; audit log; admin area limited to the ADMIN role

## Test
- Unit tests (encryption, rate limiter): `./mvnw test -Dtest="CryptoServiceTest,RateLimiterTest"`
- Backend end-to-end check with the app running: `powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1`

## Project layout
```
src/main/java/com/develoer/document_vault
  config/       security rules
  controller/   REST endpoints (auth, files, shares, admin)
  service/      business logic (AuthService, FileService, ShareService, AuditService)
  repository/   JDBC queries
  security/     JWT, rate limiting
  crypto/       envelope encryption
  storage/      FileStorage interface + local folder implementation (S3 comes later)
frontend/       React app
```

