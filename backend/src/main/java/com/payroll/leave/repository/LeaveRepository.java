package com.payroll.leave.repository;

import com.payroll.leave.dto.LeaveRequest;
import com.payroll.leave.enums.Decision;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class LeaveRepository {
    private final JdbcClient db;

    public LeaveRepository(JdbcClient db) {
        this.db = db;
    }

    public List<LeaveRequest> list(Long owner) {
        return db.sql("""
            SELECT l.*, e.name FROM leave_request l JOIN employee e ON e.id=l.employee_id WHERE e.id=COALESCE(?, e.id) ORDER BY l.id DESC
            """).param(owner).query(LeaveRequest.class).list();
    }

    public boolean isApproved(long employeeId, LocalDate date) {
        return db.sql("""
            SELECT EXISTS (SELECT 1 FROM leave_request
                WHERE employee_id=? AND leave_date=? AND status='APPROVED')
            """).params(employeeId, date).query(Boolean.class).single();
    }

    public void insert(long employeeId, LocalDate date) {
        db.sql("INSERT INTO leave_request(employee_id, leave_date) VALUES (?,?)")
            .params(employeeId, date).update();
    }

    public record Review(long employeeId, LocalDate leaveDate, String status) {}

    public Optional<Review> lockForReview(long id) {
        return db.sql("SELECT employee_id, leave_date, status FROM leave_request WHERE id=? FOR UPDATE")
            .param(id).query(Review.class).optional();
    }

    public void decide(long id, Decision decision) {
        db.sql("UPDATE leave_request SET status=? WHERE id=?").params(decision.name(), id).update();
    }
}
