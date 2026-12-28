package com.payroll.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Repository;

@Repository
class AccountRepository {
    record Account(long id, String email, String passwordHash, String role, Long employeeId, boolean enabled) {}
    record UserSummary(long id, String email, String role, Long employeeId, String employeeName, boolean enabled) {}
    record Session(UUID id, long userId, java.time.OffsetDateTime expiresAt) {}

    private final JdbcClient db;

    AccountRepository(JdbcClient db) {
        this.db = db;
    }

    boolean empty() {
        return db.sql("SELECT COUNT(*) FROM app_user").query(Long.class).single() == 0;
    }

    void create(String email, String hash, String role, Long employeeId) {
        db.sql("INSERT INTO app_user(email,password_hash,role,employee_id) VALUES (?,?,?,?)")
            .param(email).param(hash).param(role).param(employeeId).update();
    }

    List<UserSummary> list() {
        return db.sql("""
            SELECT u.id, u.email, u.role, u.employee_id, e.name AS employee_name, u.enabled
            FROM app_user u
            LEFT JOIN employee e ON e.id = u.employee_id
            ORDER BY u.id
            """).query(UserSummary.class).list();
    }

    Optional<Account> find(String email) {
        return db.sql("SELECT * FROM app_user WHERE email=?").param(email).query(Account.class).optional();
    }

    Optional<Account> enabled(long id) {
        return db.sql("SELECT * FROM app_user WHERE id=? AND enabled").param(id).query(Account.class).optional();
    }

    void start(UUID id, long user, String hash, Instant expiry) {
        db.sql("INSERT INTO refresh_session(id,user_id,token_hash,expires_at) VALUES (?,?,?,?)")
            .params(id, user, hash, expiry.atOffset(java.time.ZoneOffset.UTC)).update();
    }

    Optional<Session> lock(String hash) {
        return db.sql("""
            SELECT id,user_id,expires_at FROM refresh_session
            WHERE token_hash=? AND revoked_at IS NULL AND expires_at>CURRENT_TIMESTAMP FOR UPDATE
            """).param(hash).query(Session.class).optional();
    }

    void rotate(UUID id, String hash) {
        db.sql("UPDATE refresh_session SET token_hash=? WHERE id=?").params(hash, id).update();
    }

    void revoke(String hash) {
        db.sql("UPDATE refresh_session SET revoked_at=CURRENT_TIMESTAMP WHERE token_hash=? AND revoked_at IS NULL")
            .param(hash).update();
    }

    boolean active(Jwt jwt) {
        return db.sql("""
            SELECT EXISTS (SELECT 1 FROM refresh_session s JOIN app_user u ON u.id=s.user_id
            WHERE s.id=? AND u.id=? AND u.enabled AND u.role=? AND s.revoked_at IS NULL
              AND s.expires_at>CURRENT_TIMESTAMP AND COALESCE(u.employee_id,0)=?)
            """).params(UUID.fromString(jwt.getClaimAsString("sid")), Long.parseLong(jwt.getSubject()),
                jwt.getClaimAsString("role"), jwt.getClaimAsString("employee") == null ? 0L :
                Long.parseLong(jwt.getClaimAsString("employee"))).query(Boolean.class).single();
    }
}
