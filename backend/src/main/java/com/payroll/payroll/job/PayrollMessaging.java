package com.payroll.payroll.job;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="payfield.payroll.messaging-enabled", havingValue="true", matchIfMissing=true)
public class PayrollMessaging {
    public static final String TOPIC = "payfield.payroll.requested";
    private static final Logger log = LoggerFactory.getLogger(PayrollMessaging.class);
    private final PayrollJobRepository jobs;
    private final PayrollJobs worker;
    private final KafkaTemplate<String, String> kafka;

    public PayrollMessaging(PayrollJobRepository jobs, PayrollJobs worker, KafkaTemplate<String, String> kafka) {
        this.jobs = jobs;
        this.worker = worker;
        this.kafka = kafka;
    }

    @Bean
    public DefaultErrorHandler payrollErrorHandler() {
        // Retry infrastructure failures without acknowledging the event.
        return new DefaultErrorHandler(new FixedBackOff(2000, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
    @Scheduled(fixedDelayString="${payfield.payroll.outbox-delay:2000}")
    @Transactional
    public void publish() {
        jobs.nextOutbox().ifPresent(id -> {
            try {
                kafka.send(TOPIC, id, id).get(10, TimeUnit.SECONDS);
                jobs.published(id);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Payroll publication interrupted", ex);
            } catch (Exception ex) {
                throw new IllegalStateException("Payroll publication failed", ex);
            }
        });
    }

    @KafkaListener(topics=TOPIC, groupId="payfield-payroll-worker")
    public void consume(String id) {
        try {
            worker.process(id);
        } catch (IllegalArgumentException ex) {
            log.warn("Payroll job could not be processed: {}", id);
            worker.fail(id);
        }
    }
}