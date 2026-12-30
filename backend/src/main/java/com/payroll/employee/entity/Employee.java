package com.payroll.employee.entity;

import com.payroll.employee.enums.SalaryType;
import com.payroll.employee.enums.WorkMode;
import com.payroll.employee.dto.EmployeeResponse;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "employee")
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_mode", nullable = false, length = 16)
    private WorkMode workMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "salary_type", nullable = false, length = 10)
    private SalaryType salaryType;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    protected Employee() {}

    public Employee(String name, WorkMode workMode, SalaryType salaryType, BigDecimal amount) {
        this.name = name.strip();
        this.workMode = workMode;
        this.salaryType = salaryType;
        this.amount = amount;
    }

    public Long getId() {
        return id;
    }

    public EmployeeResponse toResponse() {
        return new EmployeeResponse(id, name, workMode, salaryType, amount);
    }
}
