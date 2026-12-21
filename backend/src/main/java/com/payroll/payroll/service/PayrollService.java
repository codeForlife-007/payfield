package com.payroll.payroll.service;

import com.payroll.payroll.dto.Breakdown;
import java.time.YearMonth;
import java.util.List;
import com.payroll.auth.EmployeeScope;
import org.springframework.transaction.annotation.Transactional;
import com.payroll.payroll.repository.PayrollRepository;
import org.springframework.stereotype.Service;

@Service
public class PayrollService {
    private final PayrollRepository repository;

    public PayrollService(PayrollRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Breakdown> preview(YearMonth month) {
        return repository.loadInputs(month.atDay(1), month.atEndOfMonth(), EmployeeScope.current()).stream()
            .map(input -> new Breakdown(input.id(), input.name(), input.salaryType(), input.amount(), input.days(),
                PayrollCalculator.gross(input.salaryType(), input.amount(), input.days())))
            .toList();
    }
}
