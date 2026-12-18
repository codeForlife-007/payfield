package com.payroll.leave;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/leaves")
public class LeaveController {
    private final JdbcClient db;

    public LeaveController(JdbcClient db) {
        this.db = db;
    }

    enum Decision { APPROVED, REJECTED }
    record Request(long id, long employeeId, String name, LocalDate leaveDate, String status) {}

    @GetMapping
    List<Request> list() {
        return db.sql("""
            SELECT l.*, e.name FROM leave_request l JOIN employee e ON e.id=l.employee_id ORDER BY l.id DESC
            """).query(Request.class).list();
    }

    @PostMapping
    @ResponseStatus(CREATED)
    void apply(@RequestParam long employeeId, @RequestParam LocalDate date) {
        db.sql("INSERT INTO leave_request(employee_id, leave_date) VALUES (?,?)").params(employeeId, date).update();
    }

    @PatchMapping("/{id}")
    @Transactional
    public void decide(@PathVariable long id, @RequestParam Decision decision) {
        Request request = db.sql("""
            SELECT l.*, e.name FROM employee e JOIN leave_request l ON e.id=l.employee_id WHERE l.id=? FOR UPDATE
            """).param(id).query(Request.class).optional().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (!request.status().equals("PENDING")) {
            throw new ResponseStatusException(CONFLICT, "Request already reviewed");
        }
        if (decision == Decision.APPROVED && db.sql("""
            SELECT COUNT(*) FROM attendance WHERE employee_id=? AND work_date=? AND status='PRESENT'
            """).params(request.employeeId(), request.leaveDate()).query(Integer.class).single() > 0) {
            throw new ResponseStatusException(CONFLICT, "Employee already marked present");
        }
        db.sql("UPDATE leave_request SET status=? WHERE id=?").params(decision.name(), id).update();
    }
}
