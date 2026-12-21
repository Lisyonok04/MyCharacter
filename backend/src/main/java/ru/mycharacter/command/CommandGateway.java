package ru.mycharacter.command;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.security.CurrentPlayer;

import java.net.URI;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommandGateway {
    private final JdbcTemplate db;
    private final CurrentPlayer current;
    private final ObjectMapper json;
    private final HttpServletRequest request;

    public record Pending(UUID operationId, String status) {}

    private static ResponseEntity<Pending> pending(UUID id) {
        return ResponseEntity.accepted().location(URI.create("/api/v1/operations/" + id))
                .body(new Pending(id, "PENDING"));
    }

    @Transactional
    public ResponseEntity<Pending> submit(Command command) {
        var jwt = current.identity();
        String issuer = jwt.getClaimAsString("iss");
        String subject = jwt.getSubject();
        String header = request.getHeader("Idempotency-Key");
        UUID key;
        try {
            key = header == null ? UUID.randomUUID() : UUID.fromString(header);
        } catch (IllegalArgumentException malformed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key должен быть UUID");
        }
        String payload;
        try {
            payload = json.writeValueAsString(command);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }

        // Serialize only short admissions, never network calls or game transactions.
        db.execute("select pg_advisory_xact_lock(7830041)");
        var previous = db.query("""
                select id, payload from mc.commands where issuer=? and subject=? and request_key=?
                """, (rs, i) -> {
            if (!payload.equals(rs.getString("payload"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ключ уже использован для другой команды");
            }
            return rs.getObject("id", UUID.class);
        }, issuer, subject, key);
        if (!previous.isEmpty()) return pending(previous.getFirst());

        if (db.queryForObject("select count(*) from mc.commands where status is null", Long.class) >= 500) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Очередь заполнена");
        }
        // SecurityAuditFilter generates this UUID locally. Reuse it across the broker.
        UUID id = UUID.fromString(MDC.get("requestId"));
        int inserted = db.update("""
                insert into mc.commands(id,issuer,subject,request_key,payload) values (?,?,?,?,?)
                on conflict do nothing
                """, id, issuer, subject, key, payload);
        if (inserted == 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Дождитесь завершения предыдущего действия");
        }
        return pending(id);
    }

    public ResponseEntity<?> result(UUID id) {
        var jwt = current.identity();
        var rows = db.query("""
                select status, result from mc.commands where id=? and issuer=? and subject=?
                """, (rs, i) -> {
            Integer status = rs.getObject("status", Integer.class);
            if (status == null) return pending(id);
            return ResponseEntity.status(status).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(rs.getString("result"));
        }, id, jwt.getClaimAsString("iss"), jwt.getSubject());
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Операция не найдена");
        return rows.getFirst();
    }
}
