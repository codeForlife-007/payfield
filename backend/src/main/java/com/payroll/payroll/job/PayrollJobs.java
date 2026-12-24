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
    public static class AttemptsExhausted extends RuntimeException {
        public AttemptsExhausted() { super("Payroll processing attempts exhausted"); }
    }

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
        if (!job.status().equals("PROCESSING")) return;

        YearMonth month = YearMonth.parse(job.month());
        Long employee = job.scope().equals("ALL") ? null : Long.valueOf(job.scope());
        for (var input : payroll.loadInputs(month.atDay(1), month.atEndOfMonth(), employee)) {
            jobs.saveResult(id, new Breakdown(input.id(), input.name(), input.salaryType(), input.amount(),
                input.days(), PayrollCalculator.gross(input.salaryType(), input.amount(), input.days())));
        }
        jobs.status(id, "COMPLETED");
    }

    @Transactional
    public void start(String id) {
        var job = jobs.lock(id).orElseThrow(() -> new IllegalArgumentException("Unknown payroll job"));
        if ((job.status().equals("PENDING") || job.status().equals("PROCESSING")) && !jobs.startAttempt(id))
            throw new AttemptsExhausted();
    }

    @Transactional
    public void fail(String id, String reason) {
        if (jobs.lock(id).isPresent()) jobs.failed(id, reason);
    }

    @Transactional
    public void retry(String id) {
        var job = jobs.find(id, scope()).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        var locked = jobs.lock(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (!locked.status().equals("FAILED"))
            throw new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Only failed jobs can be retried");
        jobs.reset(id);
    }
}