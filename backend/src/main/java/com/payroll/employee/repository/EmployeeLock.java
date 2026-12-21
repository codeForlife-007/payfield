package com.payroll.employee.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

@Repository
public class EmployeeLock {
    private final JdbcClient db;

    public EmployeeLock(JdbcClient db) {
        this.db = db;
    }

    // Both attendance and leave approval must serialize on the same employee.
    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire(long employeeId) {
        db.sql("SELECT id FROM employee WHERE id=? FOR UPDATE").param(employeeId)
            .query(Long.class).optional().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }
}
