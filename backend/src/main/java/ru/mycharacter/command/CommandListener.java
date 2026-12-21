package ru.mycharacter.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "command.role", havingValue = "worker")
@RequiredArgsConstructor
@Slf4j
public class CommandListener {
    private final CommandProcessor processor;

    @RabbitListener(queues = "commands")
    public void receive(Message message) {
        UUID id = parseId(message);
        try (var ignored = MDC.putCloseable("requestId", id.toString())) {
            processor.process(id);
        }
    }

    private UUID parseId(Message message) {
        return UUID.fromString(new String(message.getBody(), StandardCharsets.US_ASCII));
    }

    @Bean
    MessageRecoverer exhausted() {
        return (message, cause) -> {
            log.error("Command processing failed after retries", cause);
            try {
                processor.fail(parseId(message), 500, "Ошибка обработки команды");
            } catch (RuntimeException unavailable) {
                log.error("Could not save terminal status", unavailable);
            }
            throw new AmqpRejectAndDontRequeueException("Move to commands.dlq", cause);
        };
    }
}
