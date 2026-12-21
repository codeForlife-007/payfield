package com.payroll.payroll.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import java.util.List;
import java.time.LocalDate;
import java.math.BigDecimal;
import org.springframework.stereotype.Repository;

@Repository
public class PayrollRepository {
    private final JdbcClient db;

    public PayrollRepository(JdbcClient db) {
        this.db = db;
    }

    public record PayInput(long id, String name, String salaryType, BigDecimal amount, int days) {}

    public List<PayInput> loadInputs(LocalDate start, LocalDate end, Long owner) {
        return db.sql("""
            SELECT e.id, e.name, e.salary_type, e.amount, COUNT(a.work_date) AS days
            FROM employee e LEFT JOIN attendance a ON a.employee_id = e.id
                AND a.status = 'PRESENT' AND a.work_date BETWEEN ? AND ?
            WHERE e.id=COALESCE(?, e.id)
            GROUP BY e.id, e.name, e.salary_type, e.amount ORDER BY e.id
            """).param(start).param(end).param(owner).query(PayInput.class).list();
    }
}
