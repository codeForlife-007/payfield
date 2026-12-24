package com.payroll.payroll.job;

import com.payroll.payroll.dto.Breakdown;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PayrollJobRepository {
    private final JdbcClient db;

    public PayrollJobRepository(JdbcClient db) { this.db = db; }

    public record Job(String id, String month, String status, int attempts, String failureReason, List<Breakdown> results) {}
    public record LockedJob(String id, String month, String scope, String status) {}

    public void insert(String id, YearMonth month, String scope) {
        db.sql("INSERT INTO payroll_job(id,pay_month,scope_key,status) VALUES (?,?,?,'PENDING')")
            .param(id).param(month.toString()).param(scope).update();
        db.sql("INSERT INTO payroll_outbox(job_id) VALUES (?)").param(id).update();
    }

    public Optional<LockedJob> lock(String id) {
        return db.sql("SELECT id,pay_month,scope_key,status FROM payroll_job WHERE id=? FOR UPDATE")
            .param(id).query((rs, n) -> new LockedJob(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getString(4))).optional();
    }

    public Optional<Job> find(String id, String scope) {
        return db.sql("SELECT id,pay_month,status,attempts,failure_reason FROM payroll_job WHERE id=? AND scope_key=?")
            .param(id).param(scope).query((rs, n) -> new Job(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getInt(4), rs.getString(5), results(id))).optional();
    }

    private List<Breakdown> results(String id) {
        return db.sql("SELECT employee_id,name,salary_type,amount,days,gross FROM payroll_result WHERE job_id=? ORDER BY employee_id")
            .param(id).query((rs, n) -> new Breakdown(rs.getLong(1), rs.getString(2),
                rs.getString(3), rs.getBigDecimal(4), rs.getInt(5), rs.getBigDecimal(6))).list();
    }

    public void saveResult(String id, Breakdown result) {
        db.sql("INSERT INTO payroll_result(job_id,employee_id,name,salary_type,amount,days,gross) VALUES (?,?,?,?,?,?,?)")
            .param(id).param(result.id()).param(result.name()).param(result.salaryType())
            .param(result.amount()).param(result.days()).param(result.gross()).update();
    }

    public void status(String id, String status) {
        db.sql("UPDATE payroll_job SET status=?, completed_at=CASE WHEN ? IN ('COMPLETED','FAILED') THEN CURRENT_TIMESTAMP ELSE NULL END WHERE id=?")
            .param(status).param(status).param(id).update();
    }

    public Optional<String> nextOutbox() {
        return db.sql("SELECT job_id FROM payroll_outbox WHERE published=FALSE ORDER BY created_at,job_id LIMIT 1 FOR UPDATE")
            .query(String.class).optional();
    }

    public boolean startAttempt(String id) {
        return db.sql("UPDATE payroll_job SET status='PROCESSING', attempts=attempts+1, cycle_attempts=cycle_attempts+1 WHERE id=? AND status IN ('PENDING','PROCESSING') AND cycle_attempts < 3")
            .param(id).update() == 1;
    }

    public void failed(String id, String reason) {
        db.sql("UPDATE payroll_job SET status='FAILED', failure_reason=?, completed_at=CURRENT_TIMESTAMP WHERE id=? AND status IN ('PENDING','PROCESSING')")
            .param(reason).param(id).update();
    }

    public void reset(String id) {
        db.sql("UPDATE payroll_job SET status='PENDING', failure_reason=NULL, completed_at=NULL, cycle_attempts=0 WHERE id=?")
            .param(id).update();
        db.sql("UPDATE payroll_outbox SET published=FALSE WHERE job_id=?").param(id).update();
    }
    public double pendingCount() {
        return db.sql("SELECT COUNT(*) FROM payroll_outbox WHERE published=FALSE")
            .query(Long.class).single().doubleValue();
    }
    public void published(String id) {
        db.sql("UPDATE payroll_outbox SET published=TRUE WHERE job_id=?").param(id).update();
    }
}