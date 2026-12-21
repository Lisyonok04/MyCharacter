package ru.mycharacter.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminAudit {
    private final JdbcTemplate db;

    public void log(String type, String details) {
        var actor = SecurityContextHolder.getContext().getAuthentication().getName();
        db.update("insert into mc.admin_audit(actor, details, type) values (?,?,?)", actor, details, type);
    }
}
