package com.hyun.project_roommate.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.GenericFilterBean;

import java.io.IOException;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends GenericFilterBean {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {

        // Preserve the original HTTP error (e.g. 400/409/429 during enrollment).
        // Only the container's internal error dispatch may skip the account check.
        if (request.getDispatcherType() == jakarta.servlet.DispatcherType.ERROR
                && "/error".equals(((HttpServletRequest) request).getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }
        String token = resolveToken((HttpServletRequest) request);

        if (token != null && jwtTokenProvider.validateToken(token)) {
            Authentication authentication = jwtTokenProvider.getAuthentication(token);


            var http = (HttpServletRequest) request;
            boolean accountOnly = ("/api/members/me".equals(http.getRequestURI())
                    && ("GET".equals(http.getMethod()) || "DELETE".equals(http.getMethod())))
                    || ("/api/staging/app".equals(http.getRequestURI()) && "GET".equals(http.getMethod()));
            boolean onboarding = accountOnly || http.getRequestURI().matches(
                    "/api/members/(profile|campus/(schools|suggest|select|domains|request|confirm))");
            if (jwtTokenProvider.current(authentication, accountOnly, onboarding))
                SecurityContextHolder.getContext().setAuthentication(authentication);
            else if (!onboarding && jwtTokenProvider.current(authentication, false, true)) {
                ((jakarta.servlet.http.HttpServletResponse)response).setStatus(403);
                response.setContentType("application/json");
                response.getWriter().write("{\"code\":\"CAMPUS_REQUIRED\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");

        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
