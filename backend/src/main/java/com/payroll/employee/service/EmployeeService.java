package com.payroll.employee.service;

import com.payroll.employee.dto.CreateEmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.Employee;
import com.payroll.employee.repository.DirectoryRevision;
import com.payroll.employee.repository.EmployeeRepository;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {
    private final EmployeeRepository employees;
    private final EmployeeDirectory directory;
    private final DirectoryRevision revision;
    private final ApplicationEventPublisher events;

    EmployeeService(EmployeeRepository employees, EmployeeDirectory directory,
                    DirectoryRevision revision, ApplicationEventPublisher events) {
        this.employees = employees;
        this.directory = directory;
        this.revision = revision;
        this.events = events;
    }

    public List<EmployeeResponse> list() {
        return directory.load(revision.current());
    }

    @Transactional
    public void create(CreateEmployeeRequest request) {
        employees.save(new Employee(request.name(), request.workMode(), request.salaryType(), request.amount()));
        events.publishEvent(new EmployeeDirectory.Changed(revision.advance()));
    }
}
