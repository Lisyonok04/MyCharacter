package ru.mycharacter.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mycharacter.exception.ApiError;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

@Slf4j
public final class SecurityAuditFilter extends OncePerRequestFilter {
    private static final Set<Integer> FAILURES = Set.of(401, 403, 429, 500, 503);
    private final MeterRegistry meters;
    private final ObjectMapper json;

    public SecurityAuditFilter(MeterRegistry meters, ObjectMapper json) {
        this.meters = meters;
        this.json = json;
        FAILURES.forEach(status -> meters.counter("mc.security.responses", "status", status.toString()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String id = UUID.randomUUID().toString();
        response.setHeader("X-Request-ID", id);
        try (var ignored = MDC.putCloseable("requestId", id)) {
            chain.doFilter(request, response);
        } catch (AuthenticationServiceException unavailable) {
            if (response.isCommitted()) {
                throw unavailable;
            }
            response.setStatus(503);
            response.setContentType("application/json");
            json.writeValue(response.getOutputStream(), new ApiError(503, "Сервис авторизации недоступен"));
        } finally {
            int status = response.getStatus();
            boolean reset = "POST".equals(request.getMethod()) && "/api/v1/dev/reset".equals(request.getRequestURI());
            if (FAILURES.contains(status) || reset) {
                String action = reset ? "demo_reset" : "request";
                var auth = SecurityContextHolder.getContext().getAuthentication();
                String actor = auth != null && auth.getPrincipal() instanceof Jwt jwt
                        && jwt.getSubject() != null && jwt.getSubject().matches("[a-zA-Z0-9_-]{1,80}")
                        ? jwt.getSubject() : "anonymous";
                log.info("audit action={} status={} actor={} requestId={}", action, status, actor, id);
                if (FAILURES.contains(status)) {
                    meters.counter("mc.security.responses", "status", Integer.toString(status)).increment();
                }
            }
        }
    }
}
