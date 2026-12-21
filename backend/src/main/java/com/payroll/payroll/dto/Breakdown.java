package com.payroll.payroll.dto;

import java.math.BigDecimal;

public record Breakdown(long id, String name, String salaryType, BigDecimal amount, int days, BigDecimal gross) {}
