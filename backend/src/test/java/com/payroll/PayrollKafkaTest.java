package com.payroll;

import com.payroll.payroll.job.PayrollJobRepository;
import com.payroll.payroll.job.PayrollJobs;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = {
    "management.opentelemetry.tracing.export.otlp.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:kafka;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.data.redis.port=1", "PAYFIELD_ADMIN_EMAIL=", "PAYFIELD_ADMIN_PASSWORD="
})
class PayrollKafkaTest {
    @Container
    static final KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired io.micrometer.core.instrument.MeterRegistry meters;
    @Autowired io.micrometer.tracing.Tracer tracer;
    @Autowired PayrollJobRepository repository;
    @Autowired PayrollJobs worker;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient db;

    @Test
    void outboxPublishesAndWorkerProcessesOnce() {
        db.sql("INSERT INTO employee(name,work_mode,salary_type,amount) VALUES ('Kafka test','OFFICE','MONTHLY',30000)").update();
        Long employee = db.sql("SELECT MAX(id) FROM employee").query(Long.class).single();
        db.sql("INSERT INTO attendance(employee_id,work_date,status) VALUES (?,DATE '2026-01-01','PRESENT')")
            .param(employee).update();
        String id = UUID.randomUUID().toString();
        transactions.executeWithoutResult(status -> repository.insert(id, YearMonth.of(2026, 1), "ALL"));
        await().atMost(java.time.Duration.ofSeconds(90)).untilAsserted(() ->
            assertEquals("COMPLETED", repository.find(id, "ALL").orElseThrow().status()));
        worker.process(id);
        var result = repository.find(id, "ALL").orElseThrow().results();
        assertEquals(1, result.size());
        assertEquals(new BigDecimal("1000.00"), result.get(0).gross());
        assertTrue(meters.get("payfield.payroll.processing").tag("outcome", "completed").timer().count() > 0);
        assertNotNull(meters.find("payfield.payroll.outbox.pending").gauge());
        assertNotNull(tracer, "OpenTelemetry Tracer bean must be auto-configured");
    }
    @Test
    void failedJobIsDeadLetteredAndCanBeReprocessed() {
        db.sql("INSERT INTO employee(name,work_mode,salary_type,amount) VALUES ('Invalid test','OFFICE','INVALID',100)").update();
        Long employee = db.sql("SELECT MAX(id) FROM employee").query(Long.class).single();
        String id = UUID.randomUUID().toString();
        String scope = employee.toString();
        try {
            transactions.executeWithoutResult(status -> repository.insert(id, YearMonth.of(2026, 2), scope));
            await().atMost(java.time.Duration.ofSeconds(90)).untilAsserted(() -> {
                var job = repository.find(id, scope).orElseThrow();
                assertEquals("FAILED", job.status());
                assertEquals(3, job.attempts());
                assertNotNull(job.failureReason());
            });
            assertDeadLetterContains(id);
            db.sql("UPDATE employee SET salary_type='DAILY' WHERE id=?").param(employee).update();
            transactions.executeWithoutResult(status -> repository.reset(id));
            await().atMost(java.time.Duration.ofSeconds(60)).untilAsserted(() -> {
                var job = repository.find(id, scope).orElseThrow();
                assertEquals("COMPLETED", job.status());
                assertEquals(4, job.attempts());
                assertEquals(1, job.results().size());
            });
        } finally {
            db.sql("DELETE FROM payroll_result WHERE employee_id=?").param(employee).update();
            db.sql("DELETE FROM employee_salary_history WHERE employee_id=?").param(employee).update();
            db.sql("DELETE FROM payroll_outbox WHERE job_id=?").param(id).update();
            db.sql("DELETE FROM payroll_job WHERE id=?").param(id).update();
            db.sql("DELETE FROM employee WHERE id=?").param(employee).update();
        }
    }
    private void assertDeadLetterContains(String id) {
        var props = new java.util.Properties();
        props.put("bootstrap.servers", kafka.getBootstrapServers());
        props.put("group.id", UUID.randomUUID().toString());
        props.put("auto.offset.reset", "earliest");
        try (var consumer = new KafkaConsumer<String, String>(props, new StringDeserializer(), new StringDeserializer())) {
            var partition = new TopicPartition(com.payroll.payroll.job.PayrollMessaging.DEAD_LETTER_TOPIC, 0);
            consumer.assign(java.util.List.of(partition));
            consumer.seekToBeginning(java.util.List.of(partition));
            boolean found = false;
            long deadline = System.nanoTime() + java.time.Duration.ofSeconds(15).toNanos();
            while (!found && System.nanoTime() < deadline) {
                for (var record : consumer.poll(java.time.Duration.ofMillis(500))) {
                    if (id.equals(record.value())) found = true;
                }
            }
            assertTrue(found, "Failed job must be published to the dead-letter topic");
        }
    }

    @Test
    void processingCanResumeAfterWorkerRestart() {
        String id = UUID.randomUUID().toString();
        String scope = "ALL";
        transactions.executeWithoutResult(status -> {
            repository.insert(id, YearMonth.of(2026, 3), scope);
            repository.published(id);
        });
        worker.start(id);
        assertEquals("PROCESSING", repository.find(id, scope).orElseThrow().status());
        worker.start(id);
        worker.process(id);
        var job = repository.find(id, scope).orElseThrow();
        assertEquals("COMPLETED", job.status());
        assertEquals(2, job.attempts());
    }
    @Test
    void repeatedRecoveryDeliveryDoesNotInflateProcessingAttempts() {
        String id = UUID.randomUUID().toString();
        transactions.executeWithoutResult(status -> {
            repository.insert(id, YearMonth.of(2026, 4), "ALL");
            repository.published(id);
        });
        worker.start(id);
        worker.start(id);
        worker.start(id);
        // A failed dead-letter send can redeliver the original record.
        assertThrows(PayrollJobs.AttemptsExhausted.class, () -> worker.start(id));
        assertThrows(PayrollJobs.AttemptsExhausted.class, () -> worker.start(id));
        assertEquals(3, repository.find(id, "ALL").orElseThrow().attempts());
        worker.fail(id, "Processing failed after retries");
        transactions.executeWithoutResult(status -> repository.reset(id));
        // Prevent the relay from racing this simulated manual retry.
        transactions.executeWithoutResult(status -> repository.published(id));
        worker.start(id);
        worker.process(id);
        var job = repository.find(id, "ALL").orElseThrow();
        assertEquals("COMPLETED", job.status());
        assertEquals(4, job.attempts());
    }
}