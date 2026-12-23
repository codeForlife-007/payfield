package com.payroll.payroll.job;

import com.payroll.auth.EmployeeScope;
import com.payroll.payroll.dto.Breakdown;
import com.payroll.payroll.repository.PayrollRepository;
import com.payroll.payroll.service.PayrollCalculator;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class PayrollJobs {
    private final PayrollJobRepository jobs;
    private final PayrollRepository payroll;

    public PayrollJobs(PayrollJobRepository jobs, PayrollRepository payroll) {
        this.jobs = jobs;
        this.payroll = payroll;
    }

    private String scope() {
        Long employee = EmployeeScope.current();
        return employee == null ? "ALL" : employee.toString();
    }

    @Transactional
    public String submit(YearMonth month) {
        String id = UUID.randomUUID().toString();
        jobs.insert(id, month, scope());
        return id;
    }

    @Transactional(readOnly = true)
    public PayrollJobRepository.Job get(String id) {
        return jobs.find(id, scope()).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    // The row lock and result writes share a transaction. Replayed events are harmless.
    @Transactional
    public void process(String id) {
        var job = jobs.lock(id).orElseThrow(() -> new IllegalArgumentException("Unknown payroll job"));
        if (!job.status().equals("PENDING")) return;
        jobs.status(id, "PROCESSING");
        YearMonth month = YearMonth.parse(job.month());
        Long employee = job.scope().equals("ALL") ? null : Long.valueOf(job.scope());
        for (var input : payroll.loadInputs(month.atDay(1), month.atEndOfMonth(), employee)) {
            jobs.saveResult(id, new Breakdown(input.id(), input.name(), input.salaryType(), input.amount(),
                input.days(), PayrollCalculator.gross(input.salaryType(), input.amount(), input.days())));
        }
        jobs.status(id, "COMPLETED");
    }

    @Transactional
    public void fail(String id) {
        var job = jobs.lock(id).orElseThrow();
        if (job.status().equals("PENDING")) jobs.status(id, "FAILED");
    }
}