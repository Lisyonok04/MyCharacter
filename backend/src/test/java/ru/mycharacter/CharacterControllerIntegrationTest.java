package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import ru.mycharacter.service.AnticheatClient;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql(statements =
        "update mc.players set oidc_issuer='https://test.local/realm', oidc_subject='owner' where id=1")
class CharacterControllerIntegrationTest extends QueuedRequests {

    @MockitoBean
    private AnticheatClient anticheat;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openingLegacyProfilePreservesNameAndProgressWithoutCharacterClaim() throws Exception {
        complete(post("/api/v1/character/me").with(PlayerTokens.forSubject("owner")), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nickname").value("HelpMe"))
                .andExpect(jsonPath("$.characterName").value("Авантюрист"))
                .andExpect(jsonPath("$.totalXp").value(300))
                .andExpect(jsonPath("$.selectedBranches.length()").value(3));
    }

    @Test
    void shouldReturnSeededCharacterProfile() throws Exception {
        mockMvc.perform(get("/api/v1/character/1").with(PlayerTokens.forSubject("owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nickname").value("HelpMe"))
                .andExpect(jsonPath("$.characterName").value("Авантюрист"))
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.stats.length()").value(3))
                .andExpect(jsonPath("$.selectedBranches.length()").value(3));
    }

    @Test
    void shouldReturnAvailableBranchesAndQuestsAndCompleteQuest() throws Exception {
        mockMvc.perform(get("/api/v1/character/branches").with(PlayerTokens.forSubject("owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));

        // Реальный контракт: числовые id веток, а не строковые метки фронтенда.
        complete(post("/api/v1/character/categories").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1,\"branchIds\":[1,2,3]}"), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedBranches.length()").value(3));

        mockMvc.perform(post("/api/v1/character/categories").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1,\"branchIds\":[1,2,3,4]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/character/1/quests").with(PlayerTokens.forSubject("owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").isNotEmpty());

        complete(post("/api/v1/quests/4/complete").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1}"), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questId").value(4))
                .andExpect(jsonPath("$.xpEarned").value(65));

        complete(post("/api/v1/quests/4/complete").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1}"), "owner")
                .andExpect(status().isConflict());
    }
}
