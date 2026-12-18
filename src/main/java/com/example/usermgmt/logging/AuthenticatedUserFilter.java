package com.example.usermgmt.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.stream.Collectors;

/**
 * Runs inside the Spring Security chain, after authentication, and records who is making the
 * request: as MDC "user" (so every log line of the request carries it) and as request attributes
 * that {@link RequestLoggingFilter} reads when it writes the access line.
 *
 * Not a Spring bean on purpose: it is added to the security chains in SecurityConfig only.
 */
public class AuthenticatedUserFilter extends OncePerRequestFilter {

    static final String USER_ATTR = "audit.user";
    static final String ROLES_ATTR = "audit.roles";

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            String roles = auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(a -> a.startsWith("ROLE_") ? a.substring(5) : a)
                    .collect(Collectors.joining(","));
            req.setAttribute(USER_ATTR, auth.getName());
            req.setAttribute(ROLES_ATTR, roles);
            MDC.put("user", auth.getName());
        }
        chain.doFilter(req, res);
    }
}
