package com.develoer.document_vault.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Slows down password guessing and link guessing.
 * Login, register, refresh and resend: 20 requests per minute per IP.
 * Public share endpoints: 30 requests per minute per IP.
 * Behind a reverse proxy, getRemoteAddr() is the proxy; configure forwarded headers when we deploy.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter authLimiter = new RateLimiter(20, 60_000);
    private final RateLimiter publicLimiter = new RateLimiter(30, 60_000);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        RateLimiter limiter = null;
        if (uri.equals("/api/auth/login") || uri.equals("/api/auth/register") || uri.equals("/api/auth/refresh")
                || uri.equals("/api/auth/resend-verification")) {
            limiter = authLimiter;
        } else if (uri.startsWith("/api/public/")) {
            limiter = publicLimiter;
        }

        if (limiter != null && !limiter.allow(request.getRemoteAddr())) {
            response.setStatus(429);
            response.setContentType("application/json");
            response.setHeader("Retry-After", "60");
            response.getWriter().write("{\"error\":\"Too many requests. Please wait a minute and try again.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
