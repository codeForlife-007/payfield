package com.payroll;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "payfield.payroll.messaging-enabled=false",
    "management.opentelemetry.tracing.export.otlp.enabled=false",
    "spring.datasource.url=${PAYFIELD_TEST_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE}",
    "spring.data.redis.port=1",
    "PAYFIELD_ADMIN_EMAIL=admin@example.test", "PAYFIELD_ADMIN_PASSWORD=Example-password-2026"
})
@AutoConfigureMockMvc
abstract class ApiTest {
    @Autowired MockMvc mvc;

    MockHttpServletResponse login(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").header("X-Payfield", "1").contentType("application/json")
            .content("""
                {"email":"%s","password":"Example-password-2026"}
                """.formatted(email))).andExpect(status().isOk()).andReturn().getResponse();
    }

    String bearer(MockHttpServletResponse response) throws Exception {
        return "Bearer " + new ObjectMapper().readTree(response.getContentAsString()).get("accessToken").asString();
    }
}
