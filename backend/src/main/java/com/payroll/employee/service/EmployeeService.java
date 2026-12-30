package com.payroll.employee.service;

import com.payroll.employee.dto.CreateEmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.Employee;
import com.payroll.employee.repository.DirectoryRevision;
import com.payroll.employee.repository.EmployeeRepository;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {
    private final EmployeeRepository employees;
    private final EmployeeDirectory directory;
    private final DirectoryRevision revision;
    private final ApplicationEventPublisher events;
    private final JdbcClient db;

    EmployeeService(EmployeeRepository employees, EmployeeDirectory directory,
                    DirectoryRevision revision, ApplicationEventPublisher events,
                    JdbcClient db) {
        this.employees = employees;
        this.directory = directory;
        this.revision = revision;
        this.events = events;
        this.db = db;
    }

    public List<EmployeeResponse> list() {
        return directory.load(revision.current());
    }

    @Transactional
    public void create(CreateEmployeeRequest request) {
        var saved = employees.save(new Employee(request.name(), request.workMode(), request.salaryType(), request.amount()));
        db.sql("""
            INSERT INTO employee_salary_history(employee_id, salary_type, amount, effective_from)
            VALUES (?, ?, ?, CURRENT_DATE)
            """).params(saved.getId(), request.salaryType().name(), request.amount()).update();
        events.publishEvent(new EmployeeDirectory.Changed(revision.advance()));
    }
}
