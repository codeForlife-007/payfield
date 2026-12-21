package com.payroll.employee.dto;

import com.payroll.employee.enums.SalaryType;
import com.payroll.employee.enums.WorkMode;
import java.math.BigDecimal;

public record EmployeeResponse(
    long id, String name, WorkMode workMode, SalaryType salaryType, BigDecimal amount
) {}
