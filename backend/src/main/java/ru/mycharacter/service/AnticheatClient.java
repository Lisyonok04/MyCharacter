package ru.mycharacter.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

@Component
public class AnticheatClient {
    private final RestClient client;

    public AnticheatClient(RestClient.Builder builder, @Value("${anticheat.url}") String url) {
        var settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(2)).withReadTimeout(Duration.ofSeconds(3));
        client = builder.baseUrl(url)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings)).build();
    }

    private record Action(Long playerId, Long actionId, String actionType) {}
    private record Decision(String decision) {}

    public void validate(Long playerId, Long taskId) {
        try {
            var decision = client.post().uri("/api/v1/security/validate-action")
                    .body(new Action(playerId, taskId, "COMPLETE_TASK"))
                    .retrieve().body(Decision.class);
            if (decision == null || !"ALLOW".equals(decision.decision())) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Античит не подтвердил действие");
            }
        } catch (HttpClientErrorException.TooManyRequests blocked) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Слишком часто. Повторите позже");
        } catch (RestClientException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Античит временно недоступен", unavailable);
        }
    }
}
