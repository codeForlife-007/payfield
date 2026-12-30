package com.payroll.payroll.job;

import com.payroll.payroll.dto.Breakdown;
import java.math.BigDecimal;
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
        long periodId = ensurePeriod(month.toString());
        db.sql("INSERT INTO payroll_job(id,period_id,scope_key,status) VALUES (?,?,?,'PENDING')")
            .param(id).param(periodId).param(scope).update();
        db.sql("INSERT INTO payroll_outbox(job_id) VALUES (?)").param(id).update();
    }

    private long ensurePeriod(String month) {
        var existing = db.sql("SELECT id FROM payroll_period WHERE pay_month=?")
            .param(month).query(Long.class).optional();
        if (existing.isPresent()) return existing.get();
        db.sql("INSERT INTO payroll_period(pay_month) VALUES (?)").param(month).update();
        return db.sql("SELECT id FROM payroll_period WHERE pay_month=?")
            .param(month).query(Long.class).single();
    }

    public Optional<LockedJob> lock(String id) {
        record RawLock(String id, long periodId, String scope, String status) {}
        var locked = db.sql("SELECT id,period_id,scope_key,status FROM payroll_job WHERE id=? FOR UPDATE")
            .param(id).query((rs, n) -> new RawLock(rs.getString(1), rs.getLong(2),
                rs.getString(3), rs.getString(4))).optional();
        if (locked.isEmpty()) return Optional.empty();
        var raw = locked.get();
        String month = db.sql("SELECT pay_month FROM payroll_period WHERE id=?")
            .param(raw.periodId()).query(String.class).single();
        return Optional.of(new LockedJob(raw.id(), month, raw.scope(), raw.status()));
    }

    public Optional<Job> find(String id, String scope) {
        return db.sql("""
            SELECT j.id, p.pay_month, j.status, j.attempts, j.failure_reason
            FROM payroll_job j
            JOIN payroll_period p ON p.id = j.period_id
            WHERE j.id=? AND j.scope_key=?
            """).param(id).param(scope).query((rs, n) -> new Job(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getInt(4), rs.getString(5), results(id))).optional();
    }

    private List<Breakdown> results(String id) {
        return db.sql("""
            SELECT r.employee_id, e.name, h.salary_type, h.amount, r.days, r.gross
            FROM payroll_result r
            JOIN employee e ON e.id = r.employee_id
            JOIN employee_salary_history h ON h.id = r.salary_history_id
            WHERE r.job_id=?
            ORDER BY r.employee_id
            """).param(id).query((rs, n) -> new Breakdown(rs.getLong(1), rs.getString(2),
                rs.getString(3), rs.getBigDecimal(4), rs.getInt(5), rs.getBigDecimal(6))).list();
    }

    public void saveResult(String id, Breakdown result) {
        long historyId = ensureSalaryHistory(result.id(), result.salaryType(), result.amount());
        db.sql("INSERT INTO payroll_result(job_id,employee_id,salary_history_id,days,gross) VALUES (?,?,?,?,?)")
            .param(id).param(result.id()).param(historyId)
            .param(result.days()).param(result.gross()).update();
    }

    private long ensureSalaryHistory(long employeeId, String salaryType, BigDecimal amount) {
        record RateRow(long id, String salaryType, BigDecimal amount) {}
        var latest = db.sql("""
            SELECT id, salary_type, amount
            FROM employee_salary_history
            WHERE employee_id=?
            ORDER BY id DESC
            LIMIT 1
            """).param(employeeId).query((rs, n) -> new RateRow(
                rs.getLong(1), rs.getString(2), rs.getBigDecimal(3)
            )).optional();
        if (latest.isPresent()
                && salaryType.equals(latest.get().salaryType())
                && amount.compareTo(latest.get().amount()) == 0) {
            return latest.get().id();
        }
        db.sql("""
            INSERT INTO employee_salary_history(employee_id, salary_type, amount, effective_from)
            VALUES (?, ?, ?, CURRENT_DATE)
            """).params(employeeId, salaryType, amount).update();
        return db.sql("SELECT MAX(id) FROM employee_salary_history WHERE employee_id=?")
            .param(employeeId).query(Long.class).single();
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
