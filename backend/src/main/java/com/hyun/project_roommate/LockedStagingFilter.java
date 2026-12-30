package com.hyun.project_roommate;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("locked")
@Order(Ordered.HIGHEST_PRECEDENCE)
public final class LockedStagingFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        res.setHeader("Cache-Control", "no-store");
        if ("GET".equals(req.getMethod()) && "/healthz".equals(req.getRequestURI())) {
            res.setContentType("application/json");
            res.getWriter().write("{\"loginEnabled\":false}");
        } else {
            res.setStatus(403);
        }
    }
}
