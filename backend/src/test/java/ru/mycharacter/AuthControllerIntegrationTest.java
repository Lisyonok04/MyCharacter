package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@GameIntegrationTest
class AuthControllerIntegrationTest extends QueuedRequests {
    @Autowired MockMvc mvc;

    @Test
    void gameRequiresAnAccessToken() throws Exception {
        mvc.perform(get("/api/v1/character/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/tasks/2/complete")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/character/me").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void newAccountCreatesOneProfileAndCanOnlyUseItsOwnProgress() throws Exception {
        var user = PlayerTokens.forSubject("first");
        mvc.perform(get("/api/v1/character/me").with(user))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("PLAYER_NOT_CREATED"));
        var registration = jwt().jwt(token -> token.issuer("https://test.local/realm")
                        .subject("first").claim("character_name", "Рагнар"))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"));
        complete(post("/api/v1/character/me").with(registration), "first")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characterName").value("Рагнар"))
                .andExpect(jsonPath("$.stats.length()").value(3))
                .andExpect(jsonPath("$.selectedBranches").isEmpty());
        complete(post("/api/v1/character/me").with(user), "first")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characterName").value("Рагнар"))
                .andExpect(jsonPath("$.stats.length()").value(3));
        complete(post("/api/v1/character/me").with(PlayerTokens.forSubject("second"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nickname":"test-player","characterName":"Подмена"}
                                """), "second")
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/character/me").with(PlayerTokens.forSubject("second")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/character/1").with(user)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/quests/2/complete").with(user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/dev/reset").with(user)).andExpect(status().isForbidden());
    }

    @Test
    void demoRoleAloneDoesNotGrantGameAccess() throws Exception {
        var roleOnly = jwt().authorities(new SimpleGrantedAuthority("ROLE_demo-admin"));
        mvc.perform(post("/api/v1/dev/reset").with(roleOnly)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/character/me").with(roleOnly)).andExpect(status().isForbidden());
    }

    @Test
    void errorsHaveSafeJsonAndACorrelationId() throws Exception {
        mvc.perform(get("/api/v1/character/me").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(header().exists("X-Request-ID"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.trace").doesNotExist());
        var owner = PlayerTokens.forSubject("owner");
        mvc.perform(get("/api/v1/not-found").with(owner))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(get("/api/v1/tasks?branchId=invalid").with(owner))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mvc.perform(post("/api/v1/dev/reset").with(owner))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/actuator/prometheus").with(owner)).andExpect(status().isForbidden());
    }

    @Test
    void sameSubjectFromDifferentIssuerCannotReadProfileOrOperation() throws Exception {
        var owner = jwt().jwt(token -> token.issuer("https://test.local/realm")
                        .subject("shared").claim("character_name", "Рагнар"))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"));
        var other = jwt().jwt(token -> token.issuer("https://other.local/realm").subject("shared"))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"));
        var location = mvc.perform(post("/api/v1/character/me").with(owner))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        processor.process(UUID.fromString(location.substring(location.lastIndexOf('/') + 1)));
        mvc.perform(get(location).with(owner)).andExpect(status().isOk());
        mvc.perform(get(location).with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/character/me").with(other)).andExpect(status().isNotFound());
    }
}
