package com.develoer.document_vault.service;

import com.develoer.document_vault.repository.AuditRepository;
import com.develoer.document_vault.util.TimeUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditRepository auditRepository;

    public AuditService(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    /** Records who did what. A failure here must never break the real request. */
    public void log(Long userId, String action, String targetType, Long targetId) {
        try {
            String ip = null;
            String userAgent = null;
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest request = attrs.getRequest();
                ip = request.getRemoteAddr();
                userAgent = request.getHeader("User-Agent");
            }
            auditRepository.insert(userId, action, targetType, targetId,
                    truncate(ip, 45), truncate(userAgent, 255), TimeUtil.nowUtc());
        } catch (RuntimeException e) {
            log.error("Could not write audit log for action {}", action, e);
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
