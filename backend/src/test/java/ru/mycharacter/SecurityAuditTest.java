package ru.mycharacter;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationServiceException;
import ru.mycharacter.exception.ApiExceptionHandler;
import ru.mycharacter.security.SecurityAuditFilter;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityAuditTest {
    @Test
    void authenticationOutageIsCountedWithoutLeakingDetails() throws Exception {
        var registry = new SimpleMeterRegistry();
        var filter = new SecurityAuditFilter(registry, new ObjectMapper());
        var response = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/character/me"), response, (req, res) -> {
            assertThat(MDC.get("requestId")).isNotBlank().isEqualTo(response.getHeader("X-Request-ID"));
            throw new AuthenticationServiceException("sensitive exception text");
        });
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).doesNotContain("sensitive");
        assertThat(MDC.get("requestId")).isNull();
        assertThat(registry.get("mc.security.responses").tag("status", "503").counter().count()).isEqualTo(1);
    }

    @Test
    void unhandledErrorsHideExceptionDetails() {
        var response = new ApiExceptionHandler().handleUnexpected(
                new IllegalStateException("sensitive exception text"), new MockHttpServletResponse());
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().message()).doesNotContain("sensitive");
    }
}
