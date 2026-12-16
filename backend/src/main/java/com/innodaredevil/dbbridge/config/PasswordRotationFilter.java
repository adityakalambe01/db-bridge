package com.innodaredevil.dbbridge.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class PasswordRotationFilter extends OncePerRequestFilter {
    private final JdbcTemplate jdbcTemplate;

    public PasswordRotationFilter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {
        Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || "anonymousUser".equals(authentication.getName())) {
            chain.doFilter(request, response);
            return;
        }
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts "
                + "WHERE username = ? AND password_change_required = TRUE",
            Integer.class, authentication.getName());
        if (count != null && count > 0 && !rotationAllowed(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"code\":\"PASSWORD_CHANGE_REQUIRED\","
                    + "\"message\":\"Password rotation is required\","
                    + "\"timestamp\":\"" + Instant.now() + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean rotationAllowed(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (!"/api/v1/account".equals(path)
            && !"/api/v1/account/sessions".equals(path)) {
            return false;
        }
        return "GET".equals(request.getMethod())
            || "PUT".equals(request.getMethod())
            || "DELETE".equals(request.getMethod());
    }
}
