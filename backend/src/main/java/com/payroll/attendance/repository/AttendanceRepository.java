package com.payroll.attendance.repository;

import com.payroll.attendance.dto.AttendanceEntry;
import com.payroll.attendance.enums.AttendanceStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AttendanceRepository {
    private final JdbcClient db;

    public AttendanceRepository(JdbcClient db) {
        this.db = db;
    }

    public List<AttendanceEntry> list(LocalDate date, Long owner) {
        return db.sql("""
            SELECT e.id AS employee_id, e.name, a.work_date, a.status FROM employee e
            LEFT JOIN attendance a ON a.employee_id=e.id AND a.work_date=? WHERE e.id=COALESCE(?, e.id) ORDER BY e.id
            """).param(date).param(owner).query(AttendanceEntry.class).list();
    }

    public boolean isPresent(long employeeId, LocalDate date) {
        return db.sql("""
            SELECT EXISTS (SELECT 1 FROM attendance
                WHERE employee_id=? AND work_date=? AND status='PRESENT')
            """).params(employeeId, date).query(Boolean.class).single();
    }

    public void save(long id, LocalDate date, AttendanceStatus status) {
        int changed = db.sql("UPDATE attendance SET status=? WHERE employee_id=? AND work_date=?")
            .params(status.name(), id, date).update();
        if (changed == 0) {
            db.sql("INSERT INTO attendance(employee_id, work_date, status) VALUES (?,?,?)")
                .params(id, date, status.name()).update();
        }
    }
}
