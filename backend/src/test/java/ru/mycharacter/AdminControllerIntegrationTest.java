package ru.mycharacter;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.service.AnticheatClient;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@GameIntegrationTest
@Sql(statements = "update mc.players set oidc_issuer='https://test.local/realm', oidc_subject='owner' where id=1")
class AdminControllerIntegrationTest extends QueuedRequests {
    @Autowired MockMvc mvc;
    @Autowired EntityManager entities;
    @Autowired JdbcTemplate db;
    @MockitoBean AnticheatClient anticheat;

    private final RequestPostProcessor owner = PlayerTokens.forSubject("owner");
    private final RequestPostProcessor admin = jwt().authorities(
            new SimpleGrantedAuthority("SCOPE_character.play"), new SimpleGrantedAuthority("ROLE_game-admin"));
    private static final String API = "/api/v1/admin";
    private static final String QUEST = """
            {"title":"Test","branch_id":1,"parent_quest_id":1,"base_xp":50,"difficulty":2,
             "is_daily":false,"stats":{"STR":2,"WIL":0,"INT":1}}
            """;

    @Test
    void requiresBothGameScopeAndAdminRole() throws Exception {
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(get(API).with(owner)).andExpect(status().isForbidden());
        mvc.perform(delete(API + "/quests/1").with(owner)).andExpect(status().isForbidden());
        mvc.perform(get(API).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_game-admin"))))
                .andExpect(status().isForbidden());
        mvc.perform(get(API).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.activity.length()").value(7))
                .andExpect(jsonPath("$.players[0].oidc_subject").doesNotExist());
    }

    @Test
    void adminListSupportsProfilesWithoutNickname() throws Exception {
        db.update("update mc.players set nickname=null, character_name='Рагнар' where id=1");
        mvc.perform(get(API).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.players[0].nickname").value("Рагнар"));
    }

    @Test
    void catalogPreservesHistoryAndRejectsCycles() throws Exception {
        mvc.perform(put(API + "/quests/1").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content(QUEST.replace("parent_quest_id\":1", "parent_quest_id\":2"))).andExpect(status().isBadRequest());
        mvc.perform(post(API + "/quests").with(admin).contentType(MediaType.APPLICATION_JSON).content(QUEST))
                .andExpect(status().isNoContent());
        long id = db.queryForObject("select max(id) from mc.quests", Long.class);
        assertEquals(2, db.queryForObject("select count(*) from mc.quest_stats where quest_id=?", Integer.class, id));
        mvc.perform(delete(API + "/quests/1").with(admin)).andExpect(status().isNoContent());
        assertEquals(0, db.queryForObject("select count(*) from mc.quests where parent_quest_id=1", Integer.class));
        assertEquals(1, db.queryForObject("select count(*) from mc.quest_completions where quest_id=1 and player_id=1", Integer.class));
        complete(post("/api/v1/quests/1/complete").with(owner), "owner").andExpect(status().isNotFound());
        complete(post("/api/v1/quests/{id}/complete", id).with(owner), "owner").andExpect(status().isOk());
        db.update("update mc.quest_completions set completion_date=CURRENT_DATE-1 where quest_id=?", id);
        complete(post("/api/v1/tasks/{id}/complete", id).with(owner), "owner").andExpect(status().isConflict());
    }

    @Test
    void sanctionsApplyToExistingTokensAndExpire() throws Exception {
        String path = API + "/players/1/sanction";
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"DAY\",\"reason\":\"test\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/character/me").with(owner)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/tasks/2/complete").with(owner)).andExpect(status().isForbidden());
        db.update("update mc.sanctions set expires_at=now()-interval '1 second' where player_id=1");
        mvc.perform(get("/api/v1/character/me").with(owner)).andExpect(status().isOk());
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"SHADOW\",\"reason\":\"test\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/character/me").with(owner)).andExpect(status().isOk());
        mvc.perform(delete(path).with(admin)).andExpect(status().isNoContent());
    }

    @Test
    void incidentCanOnlyReverseXpOnce() throws Exception {
        mvc.perform(put(API + "/config").with(admin).contentType(MediaType.APPLICATION_JSON).content("""
                {"dailyXpHardCap":100,"minClickIntervalMs":500,"autoFlagRiskScore":80}
                """)).andExpect(status().isNoContent());
        complete(post("/api/v1/tasks/2/complete").with(owner), "owner").andExpect(status().isOk());
        long id = db.queryForObject("select max(id) from mc.anticheat_logs", Long.class);
        var reject = put(API + "/incidents/{id}?verdict=REJECTED", id).with(admin);
        mvc.perform(reject).andExpect(status().isNoContent());
        mvc.perform(reject).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/character/me").with(owner)).andExpect(jsonPath("$.totalXp").value(300));
        assertEquals(4, db.queryForObject("select current_value from mc.player_stats where player_id=1 and stat_code='STR'", Integer.class));
        assertEquals(120, db.queryForObject("select branch_xp from mc.player_branches where player_id=1 and branch_id=1", Integer.class));
    }

    @Test
    void editingProfilePreservesBranchProgressAndDetectsStaleExperience() throws Exception {
        String body = """
                {"originalXp":300,"level":3,"total_xp":340,"current_streak":8,
                 "stats":{"STR":2,"WIL":3,"INT":1},"selected_branches":[1],"excluded_from_leaderboard":true}
                """;
        var update = put(API + "/players/1").with(admin).contentType(MediaType.APPLICATION_JSON).content(body);
        mvc.perform(update).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/character/me").with(owner))
                .andExpect(jsonPath("$.selectedBranches.length()").value(1))
                .andExpect(jsonPath("$.selectedBranches[0].branchXp").value(120))
                .andExpect(jsonPath("$.totalXp").value(340));
        mvc.perform(update).andExpect(status().isConflict());
    }

    @Test
    void blockedAttemptDoesNotAwardXp() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS)).when(anticheat).validate(1L, 2L);
        complete(post("/api/v1/tasks/2/complete").with(owner), "owner").andExpect(status().isTooManyRequests());
        mvc.perform(get(API).with(admin)).andExpect(jsonPath("$.anticheatLogs[0].xp_awarded").value(0));
    }

    @Test
    void adminCanCreateRenameAndHideBranchFromPlayers() throws Exception {
        String path = API + "/branches";
        String branch = """
                {"code":"TEST_ART","name":"Art"}
                """;
        mvc.perform(post(path).with(owner).contentType(MediaType.APPLICATION_JSON).content(branch))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).with(admin).contentType(MediaType.APPLICATION_JSON).content(branch))
                .andExpect(status().isNoContent());
        long id = db.queryForObject("select id from mc.development_branches where code='TEST_ART'", Long.class);
        mvc.perform(put(path + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(branch.replace("Art", "Painting")))
                .andExpect(status().isNoContent());
        String catalog = "/api/v1/character/branches";
        String item = "$[?(@.code == 'TEST_ART')]";
        mvc.perform(get(catalog).with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath(item + ".name").value(contains("Painting")));
        mvc.perform(put(path + "/" + id + "/active").param("active", "false").with(admin))
                .andExpect(status().isNoContent());
        // JDBC updated the row outside Hibernate. Simulate a fresh request within the rollback transaction.
        entities.clear();
        mvc.perform(get(catalog).with(owner)).andExpect(status().isOk()).andExpect(jsonPath(item).isEmpty());
    }
}
