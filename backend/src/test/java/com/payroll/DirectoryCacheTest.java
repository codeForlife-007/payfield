package com.payroll;

import com.payroll.employee.dto.CreateEmployeeRequest;
import com.payroll.employee.enums.SalaryType;
import com.payroll.employee.enums.WorkMode;
import com.payroll.employee.repository.DirectoryRevision;
import com.payroll.employee.service.EmployeeDirectory;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheManager;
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

import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.junit.jupiter.api.Assertions.*;


@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "payfield.payroll.messaging-enabled=false",
    "management.opentelemetry.tracing.export.otlp.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:directory;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.data.redis.connect-timeout=5s",
    "spring.data.redis.timeout=5s",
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
    @Autowired RedisCacheManager cacheManager;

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
        var directoryCache = (RedisCache) cacheManager.getCache(EmployeeDirectory.CACHE);
        long initialMisses = directoryCache.getStatistics().getMisses();
        long initialHits = directoryCache.getStatistics().getHits();
        var first = service.list();
        assertEquals("Alice", first.get(0).name());
        assertTrue(cache.hasKey(key), "First read must populate Redis key");
        assertEquals(first, service.list());
        assertEquals(initialMisses + 1, directoryCache.getStatistics().getMisses(), "First read must miss");
        assertEquals(initialHits + 1, directoryCache.getStatistics().getHits(), "Repeated read must hit");
        long seconds = cache.getExpire(key, TimeUnit.SECONDS);
        assertTrue(seconds > 0 && seconds <= 600);

        transactions.executeWithoutResult(status -> {
            create("Rolled back");
            status.setRollbackOnly();
        });
        assertTrue(cache.hasKey(key));
        assertEquals(first, service.list());
        assertEquals(initialMisses + 1, directoryCache.getStatistics().getMisses(), "Rollback must preserve cache");
        assertEquals(initialHits + 2, directoryCache.getStatistics().getHits(), "Read after rollback must hit");

        create("Bob");
        assertFalse(cache.hasKey(key));
        assertEquals(2, service.list().size());
        assertEquals(initialMisses + 2, directoryCache.getStatistics().getMisses(), "Committed change must cause a miss");
    }
}
