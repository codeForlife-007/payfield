package com.payroll;

import com.payroll.payroll.job.PayrollJobRepository;
import com.payroll.payroll.job.PayrollJobs;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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
@SpringBootTest(properties = {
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
    }
}