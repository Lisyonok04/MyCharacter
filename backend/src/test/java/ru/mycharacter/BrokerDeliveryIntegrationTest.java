package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.RabbitMQContainer;

import ru.mycharacter.command.CommandListener;
import ru.mycharacter.command.CommandProcessor;
import ru.mycharacter.service.AnticheatClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "command.role=gateway")
@AutoConfigureMockMvc
@Import(GameIntegrationTest.Database.class)
class BrokerDeliveryIntegrationTest {
    @Autowired MockMvc mvc;
    @MockitoBean AnticheatClient anticheat;

    // Run the real listener alongside the gateway. The consumer must see committed writes.
    @TestConfiguration(proxyBeanMethods = false)
    static class Broker {
        @Bean
        @ServiceConnection
        RabbitMQContainer rabbit() {
            return new RabbitMQContainer("rabbitmq:4.2-alpine");
        }

        @Bean
        Declarables topology() {
            var exchange = new DirectExchange("game.commands");
            var deadLetters = QueueBuilder.durable("commands.dlq").quorum().build();
            var queue = QueueBuilder.durable("commands").quorum()
                    .deadLetterExchange("").deadLetterRoutingKey(deadLetters.getName()).build();
            return new Declarables(exchange, queue, deadLetters, BindingBuilder.bind(queue).to(exchange).with("execute"));
        }
    }

    // Register the listener as configuration so Spring discovers its retry recoverer too.
    @TestConfiguration(proxyBeanMethods = false)
    static class Worker extends CommandListener {
        Worker(CommandProcessor processor) {
            super(processor);
        }
    }

    @Test
    void newPlayerCanRegisterSelectBranchesAndEarnXpThroughBroker() throws Exception {
        var user = jwt().jwt(token -> token.issuer("https://test.local/realm")
                        .subject("broker-user").claim("character_name", "Рагнар"))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"));
        submit(post("/api/v1/character/me"), user, jsonPath("$.characterName").value("Рагнар"));
        submit(post("/api/v1/character/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchIds\":[1,2,3]}"), user,
                jsonPath("$.selectedBranches.length()").value(3));
        submit(post("/api/v1/quests/4/complete"), user, jsonPath("$.xpEarned").value(65));

        mvc.perform(get("/api/v1/character/me").with(user)).andExpect(status().isOk())
                .andExpect(jsonPath("$.stats.length()").value(3))
                .andExpect(jsonPath("$.totalXp").value(65));
    }

    private void submit(MockHttpServletRequestBuilder request, RequestPostProcessor user,
                        ResultMatcher expected) throws Exception {
        String location = mvc.perform(request.with(user))
                .andExpect(status().isAccepted()).andExpect(header().exists("Location"))
                .andReturn().getResponse().getHeader("Location");
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                mvc.perform(get(location).with(user)).andExpect(status().isOk()).andExpect(expected));
    }

    @Test
    void unreadableCommandEndsInDeadLetterQueueWithTerminalStatus(
            @Autowired JdbcTemplate db, @Autowired RabbitTemplate rabbit) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into mc.commands(id,issuer,subject,request_key,payload)
                values (?, 'test', 'bad-command', gen_random_uuid(), 'malformed')
                """, id);
        var rejected = rabbit.receive("commands.dlq", 20000);
        assertNotNull(rejected);
        assertEquals(id.toString(), new String(rejected.getBody(), StandardCharsets.US_ASCII));
        assertEquals(500, db.queryForObject(
                "select status from mc.commands where id=? and finished_at is not null", Integer.class, id));
    }
}
