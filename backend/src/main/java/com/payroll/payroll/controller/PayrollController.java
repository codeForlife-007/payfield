package com.payroll.payroll.controller;

import com.payroll.payroll.dto.Breakdown;
import java.time.YearMonth;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import com.payroll.payroll.service.PayrollService;

@RestController
public class PayrollController {
    private final PayrollService service;

    public PayrollController(PayrollService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/payroll")
    List<Breakdown> preview(@RequestParam YearMonth month) {
        return service.preview(month);
    }
}
