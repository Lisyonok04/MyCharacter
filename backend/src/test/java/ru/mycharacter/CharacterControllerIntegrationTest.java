package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CharacterControllerIntegrationTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private ru.mycharacter.service.AnticheatClient anticheat;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnSeededCharacterProfile() throws Exception {
        mockMvc.perform(get("/api/v1/character/1"))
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
        mockMvc.perform(get("/api/v1/character/branches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));

        // Реальный контракт: числовые id веток, а не строковые метки фронтенда.
        mockMvc.perform(post("/api/v1/character/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1,\"branchIds\":[1,2,3]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedBranches.length()").value(3));

        mockMvc.perform(post("/api/v1/character/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1,\"branchIds\":[1,2,3,4]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/character/1/quests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").isNotEmpty());

        mockMvc.perform(post("/api/v1/quests/4/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questId").value(4))
                .andExpect(jsonPath("$.xpEarned").value(65));

        mockMvc.perform(post("/api/v1/quests/4/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1}"))
                .andExpect(status().isConflict());
    }
}