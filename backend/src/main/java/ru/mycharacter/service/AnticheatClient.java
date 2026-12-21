package ru.mycharacter.service;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AnticheatClient {
    private final RestClient client;
    private final AnticheatPolicy policy;
    private final OAuth2AuthorizedClientManager tokens;

    public AnticheatClient(AnticheatPolicy policy, OAuth2AuthorizedClientManager tokens, RestClient.Builder builder,
                           @Value("${anticheat.url}") String url) {
        this.tokens = tokens;
        this.policy = policy;
        client = builder.baseUrl(url).build();
    }

    private record Action(Long playerId, Long actionId, String actionType, int minIntervalMs) {}
    private record Decision(String decision) {}

    public boolean healthy() {
        try {
            return client.get().uri("/healthz").retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful();
        } catch (RestClientException unavailable) {
            return false;
        }
    }

    public void validate(Long playerId, Long taskId) {
        try {
            var authorized = tokens.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("anticheat")
                    .principal("backend-service").build());
            if (authorized == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Нет доступа к античиту");
            }
            var decision = client.post().uri("/api/v1/security/validate-action")
                    .headers(headers -> {
                        headers.setBearerAuth(authorized.getAccessToken().getTokenValue());
                        String requestId = MDC.get("requestId");
                        if (requestId != null) {
                            headers.set("X-Request-ID", requestId);
                        }
                    })
                    .body(new Action(playerId, taskId, "COMPLETE_TASK", policy.settings().minClickIntervalMs()))
                    .retrieve().body(Decision.class);
            if (decision == null || !"ALLOW".equals(decision.decision())) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Античит не подтвердил действие");
            }
        } catch (HttpClientErrorException.TooManyRequests blocked) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Слишком часто. Повторите позже");
        } catch (RestClientException | OAuth2AuthorizationException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Античит временно недоступен", unavailable);
        }
    }
}
