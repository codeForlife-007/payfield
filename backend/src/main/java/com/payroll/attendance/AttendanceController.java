package com.payroll.attendance;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {
    private final JdbcClient db;

    public AttendanceController(JdbcClient db) {
        this.db = db;
    }

    enum Status { PRESENT, ABSENT }
    record Entry(long employeeId, String name, LocalDate workDate, String status) {}

    @GetMapping
    List<Entry> list(@RequestParam LocalDate date) {
        return db.sql("""
            SELECT e.id AS employee_id, e.name, a.work_date, a.status FROM employee e
            LEFT JOIN attendance a ON a.employee_id=e.id AND a.work_date=? ORDER BY e.id
            """).param(date).query(Entry.class).list();
    }

    @PutMapping("/{id}")
    @Transactional
    public void mark(@PathVariable long id, @RequestParam LocalDate date, @RequestParam Status status) {
        db.sql("SELECT id FROM employee WHERE id=? FOR UPDATE").param(id).query(Long.class)
            .optional().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (status == Status.PRESENT && db.sql("""
            SELECT COUNT(*) FROM leave_request WHERE employee_id=? AND leave_date=? AND status='APPROVED'
            """).params(id, date).query(Integer.class).single() > 0) {
            throw new ResponseStatusException(CONFLICT, "Leave already approved for this date");
        }
        int changed = db.sql("UPDATE attendance SET status=? WHERE employee_id=? AND work_date=?")
            .params(status.name(), id, date).update();
        if (changed == 0) {
            db.sql("INSERT INTO attendance(employee_id, work_date, status) VALUES (?,?,?)")
                .params(id, date, status.name()).update();
        }
    }
}
