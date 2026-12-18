package com.example.usermgmt.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * Writes one "http.access" log line per request, with: who (MDC user + roles), what
 * (method, path, query string = search terms, submitted form fields or JSON body),
 * the kind of activity (view / search / create / update / delete / login / logout),
 * result (status) and duration. Passwords and CSRF tokens are masked.
 *
 * The user is filled in by {@link AuthenticatedUserFilter}, which runs inside Spring Security.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("http.access");

    private static final int MAX_LOGGED_CHARS = 2000;
    private static final Set<String> SECRET_PARAMS = Set.of("password", "_csrf", "currentpassword", "newpassword");
    private static final Pattern JSON_SECRET =
            Pattern.compile("(\"(?i:password|currentPassword|newPassword)\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String requestId = req.getHeader("X-Request-Id");
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        MDC.put("requestId", requestId);
        res.setHeader("X-Request-Id", requestId);

        ContentCachingRequestWrapper wrapped = new ContentCachingRequestWrapper(req, MAX_LOGGED_CHARS);
        long start = System.currentTimeMillis();
        try {
            chain.doFilter(wrapped, res);
        } finally {
            try {
                logRequest(wrapped, res.getStatus(), System.currentTimeMillis() - start);
            } finally {
                MDC.clear();
            }
        }
    }

    private void logRequest(ContentCachingRequestWrapper req, int status, long durationMs) {
        String user = (String) req.getAttribute(AuthenticatedUserFilter.USER_ATTR);
        String roles = (String) req.getAttribute(AuthenticatedUserFilter.ROLES_ATTR);
        boolean authenticated = user != null;
        MDC.put("user", authenticated ? user : "anonymous");

        String method = req.getMethod();
        String path = req.getRequestURI();
        String query = req.getQueryString();
        String activity = activity(method, path, query);
        String params = "GET".equals(method) ? null : formParams(req);
        String body = "GET".equals(method) ? null : jsonBody(req);

        log.info("{} {}{} -> {} ({} ms) {} {} {} {} {} {} {}",
                method, path, query != null ? "?" + query : "", status, durationMs,
                kv("activity", activity),
                kv("authenticated", authenticated),
                kv("roles", roles != null ? roles : ""),
                kv("http_method", method),
                kv("path", path),
                kv("status", status),
                kv("duration_ms", durationMs),
                // fields below only appear in Kibana (not in the message) when present
                kv("query", query),
                kv("params", params),
                kv("body", body),
                kv("client_ip", clientIp(req)));
    }

    /** A rough description of what the user did, for easy filtering in Kibana. */
    private static String activity(String method, String path, String query) {
        if (path.equals("/login")) return "GET".equals(method) ? "view" : "login";
        if (path.equals("/logout")) return "logout";
        return switch (method) {
            case "GET" -> query != null && !query.isBlank() ? "search" : "view";
            case "DELETE" -> "delete";
            case "PUT", "PATCH" -> "update";
            case "POST" -> path.endsWith("/delete") ? "delete"
                    : path.matches(".*/\\d+(/(role|enable|disable))?$") ? "update"
                    : "create";
            default -> method.toLowerCase();
        };
    }

    /** Submitted form fields (x-www-form-urlencoded), with secrets masked. Query-string params are excluded. */
    private static String formParams(HttpServletRequest req) {
        String type = req.getContentType();
        if (type == null || !type.startsWith("application/x-www-form-urlencoded")) {
            return null;
        }
        Map<String, String> out = new TreeMap<>();
        for (Map.Entry<String, String[]> e : req.getParameterMap().entrySet()) {
            String name = e.getKey();
            String value = String.join(",", e.getValue());
            out.put(name, SECRET_PARAMS.contains(name.toLowerCase()) ? "***" : value);
        }
        return out.isEmpty() ? null : truncate(out.toString());
    }

    /** JSON request body as read by the controller, with password fields masked. */
    private static String jsonBody(ContentCachingRequestWrapper req) {
        String type = req.getContentType();
        if (type == null || !type.startsWith("application/json")) {
            return null;
        }
        byte[] content = req.getContentAsByteArray();
        if (content.length == 0) {
            return null;
        }
        String json = new String(content, StandardCharsets.UTF_8);
        return truncate(JSON_SECRET.matcher(json).replaceAll("$1\"***\""));
    }

    private static String clientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        return forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim() : req.getRemoteAddr();
    }

    private static String truncate(String s) {
        return s.length() > MAX_LOGGED_CHARS ? s.substring(0, MAX_LOGGED_CHARS) + "…" : s;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/actuator") || uri.startsWith("/css/") || uri.equals("/favicon.ico")
                || uri.equals("/error");
    }
}
