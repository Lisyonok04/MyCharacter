package ru.mycharacter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerThenLoginThenOpenOwnCharacter() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "user-" + suffix + "@example.test";
        String nickname = "hero_" + suffix;

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname": "%s", "email": "%s", "password": "secret123"}
                                """.formatted(nickname, email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.nickname").value(nickname));

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "secret123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        JsonNode body = objectMapper.readTree(login.getResponse().getContentAsString());
        long playerId = body.get("playerId").asLong();
        String token = body.get("token").asText();

        mockMvc.perform(get("/api/v1/character/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(playerId))
                .andExpect(jsonPath("$.nickname").value(nickname))
                // новому аккаунту создаются базовые характеристики
                .andExpect(jsonPath("$.stats").isArray());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "dup-" + suffix + "@example.test";

        String first = """
                {"nickname": "dup_%s", "email": "%s", "password": "secret123"}
                """.formatted(suffix, email);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(first))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(first))
                .andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordForRegisteredUserIsUnauthorized() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "wrong-" + suffix + "@example.test";

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname": "wrong_%s", "email": "%s", "password": "secret123"}
                                """.formatted(suffix, email)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "another-one"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void characterMeRequiresToken() throws Exception {
        mockMvc.perform(get("/api/v1/character/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/character/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer не-токен"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void devResetClearsProgressButKeepsAccounts() throws Exception {
        mockMvc.perform(post("/api/v1/dev/reset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playersReset").isNumber())
                .andExpect(jsonPath("$.questCompletionsDeleted").isNumber());

        // Демо-аккаунт остаётся, но без прогресса.
        mockMvc.perform(get("/api/v1/character/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.totalXp").value(0));
    }
}
