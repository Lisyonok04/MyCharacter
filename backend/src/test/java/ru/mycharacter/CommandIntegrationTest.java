package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import ru.mycharacter.service.AnticheatClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@GameIntegrationTest
@ActiveProfiles("demo-tools")
@Sql(statements = "update mc.players set oidc_issuer='https://test.local/realm', oidc_subject='owner' where id=1")
class CommandIntegrationTest extends QueuedRequests {
    @MockitoBean AnticheatClient anticheat;
    @Autowired JdbcTemplate db;

    @Test
    void pendingIsPrivateAndRedeliveryCannotAwardTwice() throws Exception {
        var owner = PlayerTokens.forSubject("owner");
        var key = UUID.randomUUID().toString();
        String path = "/api/v1/quests/2/complete";
        var location = client.perform(post(path).with(owner).header("Idempotency-Key", key))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getHeader("Location");
        client.perform(get(location)).andExpect(status().isUnauthorized());
        client.perform(get(location).with(PlayerTokens.forSubject("other"))).andExpect(status().isNotFound());
        client.perform(get(location).with(owner)).andExpect(status().isAccepted());
        client.perform(post(path).with(owner)).andExpect(status().isTooManyRequests());
        client.perform(post("/api/v1/quests/3/complete").with(owner).header("Idempotency-Key", key))
                .andExpect(status().isConflict());
        client.perform(get("/api/v1/character/me").with(owner)).andExpect(jsonPath("$.totalXp").value(300));
        verifyNoInteractions(anticheat);

        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        processor.process(id);
        processor.process(id);
        client.perform(post(path).with(owner).header("Idempotency-Key", key))
                .andExpect(status().isAccepted()).andExpect(header().string("Location", location));
        client.perform(get(location).with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalXp").value(450));
        verify(anticheat).validate(1L, 2L);
    }

    @Test
    void resetNeedsAdminAndWaitsForDelivery() throws Exception {
        var path = "/api/v1/dev/reset";
        client.perform(post(path).with(PlayerTokens.forSubject("owner"))).andExpect(status().isForbidden());
        var admin = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(token -> token.issuer("https://test.local/realm").subject("admin"))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"), new SimpleGrantedAuthority("ROLE_demo-admin"));
        var location = client.perform(post(path).with(admin)).andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        client.perform(get(location).with(admin)).andExpect(status().isAccepted());
        processor.process(UUID.fromString(location.substring(location.lastIndexOf('/') + 1)));
        client.perform(get(location).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.playersReset").isNumber());
    }

    @Test
    void staleActionDoesNotAwardXp() throws Exception {
        var owner = PlayerTokens.forSubject("owner");
        var location = client.perform(post("/api/v1/tasks/2/complete").with(owner))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        var id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        db.update("update mc.commands set created_at=now()-interval '11 minutes' where id=?", id);
        processor.process(id);
        client.perform(get(location).with(owner)).andExpect(status().isRequestTimeout());
        verifyNoInteractions(anticheat);
    }

    @Test
    void fullBufferRejectsNewActions() throws Exception {
        db.update("""
                insert into mc.commands(id,issuer,subject,request_key,payload)
                select gen_random_uuid(), 'test', i::text, gen_random_uuid(), '{}'
                from generate_series(1,500) i
                """);
        client.perform(post("/api/v1/tasks/2/complete").with(PlayerTokens.forSubject("owner")))
                .andExpect(status().isServiceUnavailable());
        verifyNoInteractions(anticheat);
    }

    @Test
    void banBetweenAdmissionAndDeliveryPreventsReward() throws Exception {
        var owner = PlayerTokens.forSubject("owner");
        var location = client.perform(post("/api/v1/tasks/2/complete").with(owner))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        db.update("insert into mc.sanctions(player_id,type,reason) values (1,'DAY','blocked')");
        processor.process(UUID.fromString(location.substring(location.lastIndexOf('/') + 1)));
        client.perform(get(location).with(owner)).andExpect(status().isForbidden());
        verifyNoInteractions(anticheat);
    }

    @Test
    void checksOwnershipAgainBeforeExecution() throws Exception {
        var owner = PlayerTokens.forSubject("owner");
        var location = client.perform(post("/api/v1/tasks/2/complete").with(owner))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        db.update("update mc.players set oidc_subject='new-owner' where id=1");
        processor.process(UUID.fromString(location.substring(location.lastIndexOf('/') + 1)));
        client.perform(get(location).with(owner)).andExpect(status().isForbidden());
        verifyNoInteractions(anticheat);
    }

    @Test
    void invalidIdempotencyKeyDoesNotEnqueueAnything() throws Exception {
        client.perform(post("/api/v1/tasks/2/complete").with(PlayerTokens.forSubject("owner"))
                        .header("Idempotency-Key", "invalid"))
                .andExpect(status().isBadRequest());
        assertEquals(0, db.queryForObject("select count(*) from mc.commands", Integer.class));
    }
}
