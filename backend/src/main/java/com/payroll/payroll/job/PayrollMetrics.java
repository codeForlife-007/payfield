package com.payroll.payroll.job;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PayrollMetrics {
    private static final Logger log = LoggerFactory.getLogger(PayrollMetrics.class);
    private final MeterRegistry registry;

    public PayrollMetrics(MeterRegistry registry, PayrollJobRepository jobs) {
        this.registry = registry;
        registry.gauge("payfield.payroll.outbox.pending", jobs, PayrollJobRepository::pendingCount);
    }

    public void attempt() {
        registry.counter("payfield.payroll.attempts").increment();
    }

    public Timer.Sample start() { return Timer.start(registry); }

    public void finish(Timer.Sample sample, String id, String outcome) {
        sample.stop(registry.timer("payfield.payroll.processing", "outcome", outcome));
        log.atInfo().addKeyValue("payrollJobId", id).addKeyValue("outcome", outcome)
            .log("Payroll processing finished");
    }

    public void failed() { registry.counter("payfield.payroll.failed").increment(); }
}