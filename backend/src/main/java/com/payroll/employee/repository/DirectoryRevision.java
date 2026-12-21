package com.payroll.employee.repository;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class DirectoryRevision {
    private final JdbcClient db;

    public DirectoryRevision(JdbcClient db) {
        this.db = db;
    }

    public UUID current() {
        return db.sql("SELECT revision FROM directory_revision WHERE id=1").query(UUID.class).single();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID advance() {
        UUID previous = db.sql("SELECT revision FROM directory_revision WHERE id=1 FOR UPDATE")
            .query(UUID.class).single();
        db.sql("UPDATE directory_revision SET revision=? WHERE id=1").param(UUID.randomUUID()).update();
        return previous;
    }
}
