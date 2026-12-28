package com.payroll;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthenticationTest extends ApiTest {
    @Test
    void sessionRotationAndRevocation() throws Exception {
        mvc.perform(get("/api/v1/employees")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").header("X-Payfield","1").contentType("application/json")
            .content("""
                {"email":"admin@example.test","password":"wrong"}
                """)).andExpect(status().isUnauthorized());
        var response = login("admin@example.test");
        Cookie first = response.getCookie("payfield_refresh");
        assertNotNull(first);
        assertTrue(first.isHttpOnly());
        mvc.perform(post("/api/v1/auth/refresh").cookie(first)).andExpect(status().isBadRequest());
        var rotated = mvc.perform(post("/api/v1/auth/refresh").cookie(first).header("X-Payfield","1"))
            .andExpect(status().isOk()).andReturn().getResponse();
        Cookie next = rotated.getCookie("payfield_refresh");
        assertNotEquals(first.getValue(), next.getValue());
        mvc.perform(post("/api/v1/auth/refresh").cookie(first).header("X-Payfield","1"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout").cookie(next).header("X-Payfield","1"))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/employees").header("Authorization", bearer(rotated)))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").cookie(next).header("X-Payfield","1"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void hrCanSeeEmployeesButCannotProvisionAccounts() throws Exception {
        String admin = bearer(login("admin@example.test"));
        String account = """
            {"email":"hr@example.test","password":"Example-password-2026","role":"HR"}
            """;
        mvc.perform(post("/api/v1/users").header("Authorization", admin).contentType("application/json")
            .content("""
                {"email":"emoji@example.test","password":"Example-password😊","role":"HR"}
                """)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/users").header("Authorization", admin).contentType("application/json")
            .content(account)).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/users").header("Authorization", admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].email").exists())
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        String hr = bearer(login("hr@example.test"));
        mvc.perform(get("/api/v1/employees").header("Authorization", hr)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/users").header("Authorization", hr)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/users").header("Authorization", hr).contentType("application/json")
            .content(account)).andExpect(status().isForbidden());
    }


    @Test
    void employeeAccessIsScoped() throws Exception {
        String admin = bearer(login("admin@example.test"));
        for (String name : new String[]{"Alice", "Bob"}) {
            mvc.perform(post("/api/v1/employees").header("Authorization", admin).contentType("application/json")
                .content("""
                    {"name":"%s","workMode":"OFFICE","salaryType":"DAILY","amount":500}
                    """.formatted(name))).andExpect(status().isCreated());
        }
        var people = mvc.perform(get("/api/v1/employees").header("Authorization", admin))
            .andReturn().getResponse();
        var rows = new ObjectMapper().readTree(people.getContentAsString());
        long alice = rows.get(rows.size()-2).get("id").asLong();
        long bob = rows.get(rows.size()-1).get("id").asLong();
        String account = """
            {"email":"alice@example.test","password":"Example-password-2026","role":"EMPLOYEE","employeeId":%d}
            """.formatted(alice);
        mvc.perform(post("/api/v1/users").header("Authorization",admin).contentType("application/json")
            .content(account)).andExpect(status().isCreated());
        String token = bearer(login("alice@example.test"));
        mvc.perform(get("/api/v1/employees").header("Authorization",token)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/users").header("Authorization",token).contentType("application/json")
            .content(account)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/leaves?date=2026-02-01&employeeId="+bob).header("Authorization",token))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/leaves?date=2026-02-01&employeeId="+alice).header("Authorization",token))
            .andExpect(status().isCreated());
        mvc.perform(patch("/api/v1/leaves/1?decision=APPROVED").header("Authorization",token))
            .andExpect(status().isForbidden());
        for (String path : new String[]{"leaves","attendance?date=2026-02-01","payroll?month=2026-02"}) {
            mvc.perform(get("/api/v1/"+path).header("Authorization",token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Alice"));
        }
    }
}
