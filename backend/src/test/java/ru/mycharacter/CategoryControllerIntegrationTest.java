package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql(statements =
        "update mc.players set oidc_issuer='https://test.local/realm', oidc_subject='owner' where id=1")
class CategoryControllerIntegrationTest extends QueuedRequests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRejectMoreThanThreeCategories() throws Exception {
        mockMvc.perform(post("/api/v1/character/categories").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1, "branchIds": [1, 2, 3, 4]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectDuplicateCategories() throws Exception {
        complete(post("/api/v1/character/categories").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1, "branchIds": [1, 1, 2]}
                                """), "owner")
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldSelectThreeCategories() throws Exception {
        complete(post("/api/v1/character/categories").with(PlayerTokens.forSubject("owner"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"playerId": 1, "branchIds": [1, 2, 3]}
                                """), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value(1))
                .andExpect(jsonPath("$.selectedBranches.length()").value(3));
    }

    @Test
    void reselectingBranchRestoresItsLevelAndXp() throws Exception {
        var user = PlayerTokens.forSubject("owner");
        complete(post("/api/v1/character/categories").with(user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"branchIds\":[2]}"), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedBranches.length()").value(1))
                .andExpect(jsonPath("$.selectedBranches[0].branchId").value(2));

        complete(post("/api/v1/character/categories").with(user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"branchIds\":[1]}"), "owner")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedBranches[0].branchXp").value(120))
                .andExpect(jsonPath("$.selectedBranches[0].branchLevel").value(2));
    }
}
