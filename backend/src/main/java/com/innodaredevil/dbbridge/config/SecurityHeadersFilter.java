package com.innodaredevil.dbbridge.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies baseline production security headers to every HTTP response.
 */
@Component
public class SecurityHeadersFilter extends OncePerRequestFilter {
    private final boolean trustForwardedProto;

    public SecurityHeadersFilter() {
        this(false);
    }

    public SecurityHeadersFilter(
        @Value("${dbbridge.trust-forwarded-proto:false}") boolean trustForwardedProto
    ) {
        this.trustForwardedProto = trustForwardedProto;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
        response.setHeader("Cache-Control", "no-store");
        boolean forwardedHttps = trustForwardedProto
            && "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"));
        if (request.isSecure() || forwardedHttps) {
            response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
        filterChain.doFilter(request, response);
    }
}
