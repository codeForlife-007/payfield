package com.payroll;

import com.payroll.employee.dto.CreateEmployeeRequest;
import com.payroll.employee.enums.SalaryType;
import com.payroll.employee.enums.WorkMode;
import com.payroll.employee.repository.DirectoryRevision;
import com.payroll.employee.repository.EmployeeRepository;
import com.payroll.employee.service.EmployeeService;
import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "payfield.payroll.messaging-enabled=false",
    "spring.datasource.url=jdbc:h2:mem:directory;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "PAYFIELD_ADMIN_EMAIL=", "PAYFIELD_ADMIN_PASSWORD="
})
class DirectoryCacheTest {
    @Container
    static final GenericContainer<?> redis = new GenericContainer<>("redis:8-alpine").withExposedPorts(6379)
        .waitingFor(Wait.forLogMessage(".*Ready to accept connections.*\\n", 1));

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) {
        properties.add("spring.data.redis.host", redis::getHost);
        properties.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired EmployeeService service;
    @Autowired DirectoryRevision revision;
    @Autowired TransactionTemplate transactions;
    @Autowired StringRedisTemplate cache;
    @Autowired LettuceConnectionFactory redisConnection;
    @MockitoSpyBean EmployeeRepository employees;

    @BeforeEach
    void verifyRedisConnection() {
        assertEquals(redis.getHost(), redisConnection.getHostName(), "Spring Redis host");
        assertEquals(redis.getMappedPort(6379).intValue(), redisConnection.getPort(), "Spring Redis port");
        String pong = assertDoesNotThrow(() -> {
            try (var connection = redisConnection.getConnection()) {
                return connection.ping();
            }
        }, "Spring must be able to connect to the Testcontainers Redis instance");
        assertEquals("PONG", pong, "Redis readiness");
    }
    private void create(String name) {
        service.create(new CreateEmployeeRequest(name, WorkMode.OFFICE, SalaryType.MONTHLY,
            new BigDecimal("12345.67")));
    }

    @Test
    void directoryCachesTypedResponsesAndOnlyInvalidatesOnCommit() {
        create("Alice");
        String key = "payfield:employees:" + revision.current();
        var first = service.list();
        assertEquals("Alice", first.get(0).name());
        assertEquals(first, service.list());
        verify(employees, times(1)).findAllByOrderByIdAsc();
        long seconds = cache.getExpire(key, TimeUnit.SECONDS);
        assertTrue(seconds > 0 && seconds <= 600);

        transactions.executeWithoutResult(status -> {
            create("Rolled back");
            status.setRollbackOnly();
        });
        assertTrue(cache.hasKey(key));
        assertEquals(first, service.list());
        verify(employees, times(1)).findAllByOrderByIdAsc();

        create("Bob");
        assertFalse(cache.hasKey(key));
        assertEquals(2, service.list().size());
        verify(employees, times(2)).findAllByOrderByIdAsc();
    }
}
