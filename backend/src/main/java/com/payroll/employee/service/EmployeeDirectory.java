package com.payroll.employee.service;

import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.Employee;
import com.payroll.employee.repository.EmployeeRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeDirectory {
    public static final String CACHE = "employees";
    public record Changed(UUID previous) {}

    private final EmployeeRepository employees;

    public EmployeeDirectory(EmployeeRepository employees) {
        this.employees = employees;
    }

    @Cacheable(cacheNames = CACHE, key = "#p0.toString()")
    @Transactional(readOnly = true)
    public List<EmployeeResponse> load(UUID revision) {
        return employees.findAllByOrderByIdAsc().stream()
            .map(Employee::toResponse)
            .toList();
    }
}
