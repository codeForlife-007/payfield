package com.payroll.payroll.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PayrollCalculator {
    private PayrollCalculator() {}

    public static BigDecimal gross(String type, BigDecimal amount, int days) {
        int divisor = switch (type) {
            case "MONTHLY" -> 30;
            case "DAILY" -> 1;
            default -> throw new IllegalArgumentException("Unknown salary type");
        };
        return amount.multiply(BigDecimal.valueOf(days))
            .divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP);
    }
}
