package com.innodaredevil.dbbridge.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ApiRateLimitFilterTest {
    @Test
    void enforcesWindowLimitAndSetsRetryAfter() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(true, 2, 60);
        FilterChain chain = (req, res) -> {};

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/catalog");
            req.setRemoteAddr("10.0.0.5");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, chain);
            assertEquals(200, res.getStatus());
        }

        MockHttpServletRequest blocked = new MockHttpServletRequest("GET", "/api/v1/catalog");
        blocked.setRemoteAddr("10.0.0.5");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blocked, blockedRes, chain);

        assertEquals(429, blockedRes.getStatus());
        assertNotNull(blockedRes.getHeader("Retry-After"));
        assertEquals("0", blockedRes.getHeader("X-RateLimit-Remaining"));
    }

    @Test
    void skipsActuatorHealthProbe() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(true, 1, 60);
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (r, s) -> {});

        assertEquals(200, res.getStatus());
    }
}
