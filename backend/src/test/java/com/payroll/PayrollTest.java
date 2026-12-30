package com.payroll;

import com.payroll.payroll.service.PayrollCalculator;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PayrollTest extends ApiTest {
    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.simple.JdbcClient db;

    @org.springframework.beans.factory.annotation.Autowired
    com.payroll.payroll.job.PayrollJobs jobs;

    private String admin;

    @org.junit.jupiter.api.BeforeEach
    void authenticate() throws Exception {
        admin = bearer(login("admin@example.test"));
    }

    @Test
    void rejectsInvalidSalaryBeforeSaving() throws Exception {
        mvc.perform(post("/api/v1/employees").header("Authorization", admin).contentType("application/json").content("""
            {"name":"Demo","workMode":"OFFICE","salaryType":"DAILY","amount":-1}
            """)).andExpect(status().isBadRequest());
    }

    @Test
    void roundsOnce() {
        assertEquals(new BigDecimal("666.67"), PayrollCalculator.gross("MONTHLY", new BigDecimal("10000"), 2));
        assertEquals(new BigDecimal("200.00"), PayrollCalculator.gross("DAILY", new BigDecimal("100"), 2));
    }

    @Test
    void attendanceIsIdempotentAndLeaveExcludesPresence() throws Exception {
        mvc.perform(post("/api/v1/employees").header("Authorization", admin).contentType("application/json").content("""
            {"name":" Demo ","workMode":"WFH","salaryType":"MONTHLY","amount":30000}
            """)).andExpect(status().isCreated());
        long employeeId = db.sql("SELECT MAX(id) FROM employee").query(Long.class).single();
        mvc.perform(get("/api/v1/employees").header("Authorization", admin))
            .andExpect(jsonPath("$[-1].name").value("Demo"))
            .andExpect(jsonPath("$[-1].salaryType").value("MONTHLY"))
            .andExpect(jsonPath("$[-1].workMode").value("WFH"))
            .andExpect(jsonPath("$[-1].amount").value(30000));
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(put("/api/v1/attendance/" + employeeId + "?date=2026-01-01&status=PRESENT").header("Authorization", admin)).andExpect(status().isOk());
        }
        mvc.perform(post("/api/v1/leaves?employeeId=" + employeeId + "&date=2026-01-02").header("Authorization", admin)).andExpect(status().isCreated());
        long approved = db.sql("SELECT MAX(id) FROM leave_request").query(Long.class).single();
        mvc.perform(patch("/api/v1/leaves/" + approved + "?decision=APPROVED").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(put("/api/v1/attendance/" + employeeId + "?date=2026-01-02&status=PRESENT").header("Authorization", admin)).andExpect(status().isConflict());
        mvc.perform(put("/api/v1/attendance/" + employeeId + "?date=2026-01-02&status=ABSENT").header("Authorization", admin)).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/attendance?date=2026-01-02").header("Authorization", admin)).andExpect(jsonPath("$[-1].status").value("ON_LEAVE"));
        mvc.perform(get("/api/v1/attendance?date=2026-01-01").header("Authorization", admin)).andExpect(jsonPath("$[-1].status").value("PRESENT"));
        mvc.perform(get("/api/v1/leaves").header("Authorization", admin)).andExpect(jsonPath("$[0].status").value("APPROVED"));
        mvc.perform(patch("/api/v1/leaves/" + approved + "?decision=REJECTED").header("Authorization", admin)).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/leaves?employeeId=" + employeeId + "&date=2026-01-01").header("Authorization", admin)).andExpect(status().isCreated());
        long pending = db.sql("SELECT MAX(id) FROM leave_request").query(Long.class).single();
        mvc.perform(patch("/api/v1/leaves/" + pending + "?decision=APPROVED").header("Authorization", admin)).andExpect(status().isConflict());
        mvc.perform(patch("/api/v1/leaves/" + pending + "?decision=REJECTED").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/payroll?month=2026-02").header("Authorization", admin)).andExpect(jsonPath("$[-1].gross").value(0));
        mvc.perform(get("/api/v1/payroll?month=2026-01").header("Authorization", admin)).andExpect(jsonPath("$[-1].gross").value(1000));
    }
    @Test
    void submitsAndReadsPayrollJob() throws Exception {
        var response = mvc.perform(post("/api/v1/payroll/jobs?month=2026-01")
            .header("Authorization", admin)).andExpect(status().isAccepted()).andReturn();
        String id = new tools.jackson.databind.ObjectMapper()
            .readTree(response.getResponse().getContentAsString()).get("id").asText();
        mvc.perform(get("/api/v1/payroll/jobs/" + id).header("Authorization", admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.month").value("2026-01"));
    }

    @Test
    void payrollHistoryPreservesSalaryAfterRateChange() throws Exception {
        mvc.perform(post("/api/v1/employees").header("Authorization", admin).contentType("application/json").content("""
            {"name":"History Demo","workMode":"OFFICE","salaryType":"MONTHLY","amount":30000}
            """)).andExpect(status().isCreated());
        long employeeId = db.sql("SELECT MAX(id) FROM employee").query(Long.class).single();
        mvc.perform(put("/api/v1/attendance/" + employeeId + "?date=2026-03-01&status=PRESENT")
            .header("Authorization", admin)).andExpect(status().isOk());

        var firstResponse = mvc.perform(post("/api/v1/payroll/jobs?month=2026-03")
            .header("Authorization", admin)).andExpect(status().isAccepted()).andReturn();
        String firstJob = new tools.jackson.databind.ObjectMapper()
            .readTree(firstResponse.getResponse().getContentAsString()).get("id").asText();
        db.sql("UPDATE payroll_job SET status='PROCESSING' WHERE id=?").param(firstJob).update();
        jobs.process(firstJob);

        // Raise employee salary after job #1 completes
        db.sql("UPDATE employee SET amount=60000 WHERE id=?").param(employeeId).update();
        var secondResponse = mvc.perform(post("/api/v1/payroll/jobs?month=2026-03")
            .header("Authorization", admin)).andExpect(status().isAccepted()).andReturn();
        String secondJob = new tools.jackson.databind.ObjectMapper()
            .readTree(secondResponse.getResponse().getContentAsString()).get("id").asText();
        db.sql("UPDATE payroll_job SET status='PROCESSING' WHERE id=?").param(secondJob).update();
        jobs.process(secondJob);

        mvc.perform(get("/api/v1/payroll/jobs/" + firstJob).header("Authorization", admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.results[-1].id").value(employeeId))
            .andExpect(jsonPath("$.results[-1].amount").value(30000))
            .andExpect(jsonPath("$.results[-1].gross").value(1000));
        mvc.perform(get("/api/v1/payroll/jobs/" + secondJob).header("Authorization", admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.results[-1].id").value(employeeId))
            .andExpect(jsonPath("$.results[-1].amount").value(60000))
            .andExpect(jsonPath("$.results[-1].gross").value(2000));
    }
}
