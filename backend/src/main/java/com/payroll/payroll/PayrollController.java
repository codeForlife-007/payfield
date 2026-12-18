package com.payroll.payroll;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

@RestController
public class PayrollController {
    private final JdbcClient db;

    public PayrollController(JdbcClient db) {
        this.db = db;
    }

    record Breakdown(long id, String name, String salaryType, BigDecimal amount, int days, BigDecimal gross) {}

    @GetMapping("/api/payroll")
    List<Breakdown> preview(@RequestParam YearMonth month) {
        return db.sql("""
            SELECT e.id, e.name, e.salary_type, e.amount, COUNT(a.work_date) AS days
            FROM employee e LEFT JOIN attendance a ON a.employee_id = e.id
                AND a.status = 'PRESENT' AND a.work_date BETWEEN ? AND ?
            GROUP BY e.id, e.name, e.salary_type, e.amount ORDER BY e.id
            """).params(month.atDay(1), month.atEndOfMonth()).query((row, index) -> {
                var rate = row.getBigDecimal("amount");
                var type = row.getString("salary_type");
                int days = row.getInt("days");
                return new Breakdown(row.getLong("id"), row.getString("name"), type, rate, days,
                    PayrollCalculator.gross(type, rate, days));
            }).list();
    }
}
