package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import ru.mycharacter.service.AnticheatClient;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql(statements =
        "update mc.players set last_active_date=CURRENT_DATE - 1, oidc_issuer='https://test.local/realm', oidc_subject='owner' where id=1")
class TaskControllerIntegrationTest extends QueuedRequests {

    @MockitoBean
    private AnticheatClient anticheat;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldCompleteTaskAndAwardXp() throws Exception {
        complete(post("/api/v1/tasks/2/complete").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1}
                                """), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(2))
                .andExpect(jsonPath("$.xpAwarded").value(150))
                .andExpect(jsonPath("$.totalXp").value(450))
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.levelUp").value(false))
                .andExpect(jsonPath("$.currentStreak").value(6))
                .andExpect(jsonPath("$.statChanges.length()").value(1));
    }

    @Test
    void shouldRejectSecondCompletionSameDay() throws Exception {
        complete(post("/api/v1/tasks/2/complete").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1}
                                """), "owner")
                .andExpect(status().isOk());

        complete(post("/api/v1/tasks/2/complete").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1}
                                """), "owner")
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectTaskFromUnselectedCategory() throws Exception {
        complete(post("/api/v1/character/categories").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1, "branchIds": [1]}
                                """), "owner")
                .andExpect(status().isOk());

        complete(post("/api/v1/tasks/3/complete").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1}
                                """), "owner")
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"quests,429", "tasks,429", "quests,503", "tasks,503"})
    void anticheatFailureLeavesProgressUnchanged(String route, int statusCode) throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.valueOf(statusCode)))
                .when(anticheat).validate(1L, 2L);
        var owner = PlayerTokens.forSubject("owner");
        complete(post("/api/v1/{route}/2/complete", route).with(owner), "owner")
                .andExpect(status().is(statusCode));
        mockMvc.perform(get("/api/v1/character/me").with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalXp").value(300));
    }

    @Test
    void cannotCompleteQuestForAnotherPlayerOrAnInactiveBranch() throws Exception {
        var owner = PlayerTokens.forSubject("owner");
        mockMvc.perform(post("/api/v1/quests/2/complete?playerId=2").with(owner))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/tasks/2/complete").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\":2}"))
                .andExpect(status().isForbidden());
        complete(post("/api/v1/character/categories").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"branchIds\":[2]}"), "owner")
                .andExpect(status().isOk());
        complete(post("/api/v1/quests/2/complete").with(owner), "owner").andExpect(status().isBadRequest());
        verifyNoInteractions(anticheat);
    }
}
