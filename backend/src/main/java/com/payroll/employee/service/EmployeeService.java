package com.payroll.employee.service;

import com.payroll.employee.dto.CreateEmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.Employee;
import com.payroll.employee.repository.EmployeeRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {
    private final EmployeeRepository employees;

    EmployeeService(EmployeeRepository employees) {
        this.employees = employees;
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> list() {
        return employees.findAllByOrderByIdAsc().stream()
            .map(Employee::toResponse)
            .toList();
    }

    @Transactional
    public void create(CreateEmployeeRequest request) {
        employees.save(new Employee(request.name(), request.workMode(), request.salaryType(), request.amount()));
    }
}
