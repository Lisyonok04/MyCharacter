package ru.mycharacter;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.RabbitMQContainer;
import ru.mycharacter.command.CommandListener;
import ru.mycharacter.command.CommandProcessor;

import java.time.Duration;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "command.role=gateway")
@AutoConfigureMockMvc
@Import(GameIntegrationTest.Database.class)
class BrokerDeliveryIntegrationTest {
    @Autowired MockMvc mvc;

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
    void registrationTravelsThroughBrokerAndCommitsProfile() throws Exception {
        var user = jwt().jwt(token -> token.issuer("https://test.local/realm")
                        .subject("broker-user").claim("character_name", "Рагнар"))
                .authorities(new SimpleGrantedAuthority("SCOPE_character.play"));
        String location = mvc.perform(post("/api/v1/character/me").with(user))
                .andExpect(status().isAccepted()).andExpect(header().exists("Location"))
                .andReturn().getResponse().getHeader("Location");
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                mvc.perform(get(location).with(user)).andExpect(status().isOk())
                        .andExpect(jsonPath("$.characterName").value("Рагнар")));
        mvc.perform(get("/api/v1/character/me").with(user)).andExpect(status().isOk())
                .andExpect(jsonPath("$.stats.length()").value(3));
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
