package com.payroll;

import com.payroll.payroll.job.PayrollJobRepository;
import com.payroll.payroll.job.PayrollJobs;
import com.payroll.payroll.job.PayrollMetrics;
import com.payroll.payroll.repository.PayrollRepository;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PayrollTracingTest {
    @Test
    void processRecordsSpanAttributesAndOutcome() {
        var registry = ObservationRegistry.create();
        var captured = new AtomicReference<Observation.Context>();
        registry.observationConfig().observationHandler(new ObservationHandler<>() {
            @Override
            public boolean supportsContext(Observation.Context context) {
                return "payroll.job.process".equals(context.getName());
            }

            @Override
            public void onStop(Observation.Context context) {
                captured.set(context);
            }
        });

        var jobs = mock(PayrollJobRepository.class);
        var payroll = mock(PayrollRepository.class);
        var metrics = mock(PayrollMetrics.class);
        when(jobs.lock("job-42")).thenReturn(Optional.of(
            new PayrollJobRepository.LockedJob("job-42", "2026-01", "ALL", "PROCESSING")));
        when(payroll.loadInputs(any(), any(), isNull())).thenReturn(List.of());

        new PayrollJobs(jobs, payroll, metrics, registry).process("job-42");

        var context = captured.get();
        assertNotNull(context, "Expected payroll.job.process observation to be recorded");
        assertEquals("completed", keyValue(context.getLowCardinalityKeyValues(), "outcome"));
        assertEquals("job-42", keyValue(context.getHighCardinalityKeyValues(), "payroll.job.id"));
    }

    @Test
    void processRecordsErrorOutcomeOnFailure() {
        var registry = ObservationRegistry.create();
        var captured = new AtomicReference<Observation.Context>();
        registry.observationConfig().observationHandler(new ObservationHandler<>() {
            @Override
            public boolean supportsContext(Observation.Context context) {
                return "payroll.job.process".equals(context.getName());
            }

            @Override
            public void onStop(Observation.Context context) {
                captured.set(context);
            }
        });

        var jobs = mock(PayrollJobRepository.class);
        var payroll = mock(PayrollRepository.class);
        var metrics = mock(PayrollMetrics.class);
        when(jobs.lock("bad-job")).thenReturn(Optional.empty());

        var worker = new PayrollJobs(jobs, payroll, metrics, registry);
        assertThrows(IllegalArgumentException.class, () -> worker.process("bad-job"));

        var context = captured.get();
        assertNotNull(context, "Expected payroll.job.process observation on error");
        assertEquals("error", keyValue(context.getLowCardinalityKeyValues(), "outcome"));
        assertEquals("bad-job", keyValue(context.getHighCardinalityKeyValues(), "payroll.job.id"));
        assertNotNull(context.getError(), "Expected exception to be recorded on observation");
    }

    private static String keyValue(Iterable<KeyValue> values, String key) {
        for (var value : values) {
            if (key.equals(value.getKey())) return value.getValue();
        }
        return null;
    }
}
