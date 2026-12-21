package com.payroll.employee.service;

import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.entity.Employee;
import com.payroll.employee.repository.EmployeeRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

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

    @TransactionalEventListener
    @CacheEvict(cacheNames = CACHE, key = "#p0.previous().toString()")
    public void invalidate(Changed change) {
        // Spring invokes this listener after commit. A late cache fill can only populate the old key.
    }
}
