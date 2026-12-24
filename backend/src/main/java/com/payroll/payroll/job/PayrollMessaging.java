package com.payroll.payroll.job;

import java.util.concurrent.TimeUnit;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="payfield.payroll.messaging-enabled", havingValue="true", matchIfMissing=true)
public class PayrollMessaging {
    public static final String TOPIC = "payfield.payroll.requested";
    public static final String DEAD_LETTER_TOPIC = TOPIC + "-dlt";
    private final PayrollJobRepository jobs;
    private final PayrollJobs worker;
    private final KafkaTemplate<String, String> kafka;

    public PayrollMessaging(PayrollJobRepository jobs, PayrollJobs worker, KafkaTemplate<String, String> kafka) {
        this.jobs = jobs;
        this.worker = worker;
        this.kafka = kafka;
    }

    @Bean
    public NewTopic payrollRequestedTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic payrollDeadLetterTopic() {
        return TopicBuilder.name(DEAD_LETTER_TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    public DefaultErrorHandler payrollErrorHandler() {
        var deadLetter = new DeadLetterPublishingRecoverer(kafka, (record, ex) -> new TopicPartition(DEAD_LETTER_TOPIC, record.partition()));
        deadLetter.setFailIfSendResultIsError(true);
        var handler = new DefaultErrorHandler((record, exception) -> {
            deadLetter.accept(record, exception);
            worker.fail(String.valueOf(record.value()), "Processing failed after retries");
        }, new FixedBackOff(2000, 2));
        handler.addRetryableExceptions(IllegalArgumentException.class);
        handler.addNotRetryableExceptions(PayrollJobs.AttemptsExhausted.class);
        return handler;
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
        worker.start(id);
        worker.process(id);
    }
}