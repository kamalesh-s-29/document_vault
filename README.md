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

## First-time setup
1. MySQL: run `src/main/resources/db/schema.sql` (creates the 6 tables).
2. Double-click `scripts/setup-jwt-secret.bat` once. It creates `JWT_SECRET` and `VAULT_MASTER_KEY`.
   **Back up `VAULT_MASTER_KEY`.** Without it, stored files cannot be decrypted.
3. Make sure `DB_USERNAME` and `DB_PASSWORD` environment variables exist.
4. Close and reopen VS Code so it sees the variables.

## Run
Backend (port 8081): press F5 on `DocumentVaultApplication`, or `./mvnw spring-boot:run`.

Frontend (port 5173), in a second terminal:
```
cd frontend
npm install
npm run dev
```
Open http://localhost:5173. The verification link after registering is printed in the backend terminal.

## Make yourself an admin
Run in MySQL, then log in again:
```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
```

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

## Put it online
See [DEPLOY.md](DEPLOY.md): one AWS server with Docker Compose, free HTTPS through a DuckDNS domain.

## Email
Off by default, so the verification link is printed in the backend terminal. To send real emails set
`MAIL_ENABLED=true`, `MAIL_FROM`, `SMTP_USERNAME` and `SMTP_PASSWORD` (see DEPLOY.md). The login page has a
"Resend verification email" button.

## Not done yet
- S3 storage (files currently live in a local folder or Docker volume; the `FileStorage` interface is ready for it)
