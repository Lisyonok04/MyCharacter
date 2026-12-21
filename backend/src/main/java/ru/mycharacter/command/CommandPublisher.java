package ru.mycharacter.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "command.role", havingValue = "gateway", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class CommandPublisher {
    private final JdbcTemplate db;
    private final RabbitTemplate rabbit;
    private long retryAfter;

    @Scheduled(fixedDelay = 200)
    public void publish() {
        if (System.currentTimeMillis() < retryAfter) return;
        var ids = db.queryForList("""
                select id from mc.commands where published_at is null and status is null
                order by created_at limit 32 for update skip locked
                """, UUID.class);
        for (UUID id : ids) {
            try {
                var confirm = new CorrelationData();
                var message = MessageBuilder.withBody(id.toString().getBytes(StandardCharsets.US_ASCII))
                        .setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
                rabbit.send("game.commands", "execute", message, confirm);
                if (!confirm.getFuture().get(3, TimeUnit.SECONDS).isAck() || confirm.getReturned() != null) {
                    throw new IllegalStateException("Broker rejected or returned command");
                }
                // A fast consumer can already hold the row. A duplicate after rollback is safe.
                db.update("""
                        update mc.commands set published_at=now()
                        where id in (select id from mc.commands where id=? and status is null for update skip locked)
                        """, id);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception unavailable) {
                log.warn("Command {} awaiting publication: {}", id, unavailable.getMessage());
                retryAfter = System.currentTimeMillis() + 5000;
                return;
            }
        }
    }

    @Scheduled(fixedDelay = 30000)
    public void expire() {
        db.update("""
                update mc.commands set status=408, finished_at=now(),
                result='{"status":408,"message":"Истекло время ожидания команды"}'
                where status is null and (created_at < now() - interval '10 minutes' or created_at::date <> current_date)
                """);
        db.update("delete from mc.commands where finished_at < now() - interval '24 hours'");
    }
}
