package com.develoer.document_vault.controller;

import com.develoer.document_vault.exception.ApiException;
import com.develoer.document_vault.repository.AuditRepository;
import com.develoer.document_vault.repository.AuditRepository.AuditEntry;
import com.develoer.document_vault.repository.AuditRepository.AuditPage;
import com.develoer.document_vault.repository.UserRepository;
import com.develoer.document_vault.repository.UserRepository.UserAccount;
import com.develoer.document_vault.security.AuthUser;
import com.develoer.document_vault.service.AuditService;
import com.develoer.document_vault.util.TimeUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record AdminUserView(long id, String name, String email, String role,
                                boolean emailVerified, boolean locked, int failedAttempts) {}

    public record AuditEntryView(long id, Long userId, String action, String targetType, Long targetId,
                                 String ipAddress, String userAgent, Instant createdAt) {}

    public record AuditPageView(List<AuditEntryView> items, long total, int page, int size) {}

    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final AuditService auditService;

    public AdminController(UserRepository userRepository, AuditRepository auditRepository,
                           AuditService auditService) {
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.auditService = auditService;
    }

    // The view has no password hash on purpose.
    @GetMapping("/users")
    public List<AdminUserView> users() {
        return userRepository.listAll().stream().map(AdminController::toUserView).toList();
    }

    @PostMapping("/users/{id}/unlock")
    public Map<String, String> unlock(@AuthenticationPrincipal AuthUser admin, @PathVariable("id") long id) {
        UserAccount user = userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        userRepository.resetFailedLogins(user.id());
        auditService.log(admin.id(), "ADMIN_UNLOCK_USER", "USER", user.id());
        return Map.of("message", "User unlocked");
    }

    @GetMapping("/audit-logs")
    public AuditPageView auditLogs(@RequestParam(name = "userId", required = false) Long userId,
                                   @RequestParam(name = "action", required = false) String action,
                                   @RequestParam(name = "page", defaultValue = "0") int page,
                                   @RequestParam(name = "size", defaultValue = "25") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "page must be 0 or more and size must be 1 to 100");
        }
        AuditPage result = auditRepository.search(userId, action, page, size);
        List<AuditEntryView> items = result.items().stream().map(AdminController::toAuditView).toList();
        return new AuditPageView(items, result.total(), page, size);
    }

    private static AdminUserView toUserView(UserAccount u) {
        boolean locked = u.lockedUntil() != null && u.lockedUntil().isAfter(TimeUtil.nowUtc());
        return new AdminUserView(u.id(), u.name(), u.email(), u.role(), u.emailVerified(),
                locked, u.failedAttempts());
    }

    private static AuditEntryView toAuditView(AuditEntry e) {
        return new AuditEntryView(e.id(), e.userId(), e.action(), e.targetType(), e.targetId(),
                e.ipAddress(), e.userAgent(), TimeUtil.toInstant(e.createdAt()));
    }
}
