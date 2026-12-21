package com.payroll.employee.dto;

import com.payroll.employee.enums.SalaryType;
import com.payroll.employee.enums.WorkMode;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateEmployeeRequest(
    @NotBlank @Size(max = 100) String name,
    @NotNull WorkMode workMode,
    @NotNull SalaryType salaryType,
    @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount
) {}
