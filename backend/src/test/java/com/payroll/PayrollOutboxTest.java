package com.payroll;

import com.payroll.payroll.job.PayrollJobRepository;
import com.payroll.payroll.job.PayrollJobs;
import com.payroll.payroll.job.PayrollMessaging;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PayrollOutboxTest {
    @Test
    @SuppressWarnings("unchecked")
    void failedPublicationLeavesOutboxPendingForNextAttempt() {
        var jobs = mock(PayrollJobRepository.class);
        var kafka = (KafkaTemplate<String, String>) mock(KafkaTemplate.class);
        var messaging = new PayrollMessaging(jobs, mock(PayrollJobs.class), kafka);
        when(jobs.nextOutbox()).thenReturn(Optional.of("job-1"));
        when(kafka.send(PayrollMessaging.TOPIC, "job-1", "job-1"))
            .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Broker unavailable")))
            .thenReturn(CompletableFuture.completedFuture(null));

        assertThrows(IllegalStateException.class, messaging::publish);
        verify(jobs, never()).published("job-1");
        messaging.publish();
        verify(jobs).published("job-1");
    }
}