package com.payroll;

import com.payroll.payroll.service.PayrollCalculator;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=${PAYFIELD_TEST_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE}")
@AutoConfigureMockMvc
class PayrollTest {
    @Autowired MockMvc mvc;

    @Test
    void rejectsInvalidSalaryBeforeSaving() throws Exception {
        mvc.perform(post("/api/employees").contentType("application/json").content("""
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
        mvc.perform(post("/api/employees").contentType("application/json").content("""
            {"name":" Demo ","workMode":"WFH","salaryType":"MONTHLY","amount":30000}
            """)).andExpect(status().isCreated());
        mvc.perform(get("/api/employees"))
            .andExpect(jsonPath("$[0].name").value("Demo"))
            .andExpect(jsonPath("$[0].salaryType").value("MONTHLY"))
            .andExpect(jsonPath("$[0].workMode").value("WFH"))
            .andExpect(jsonPath("$[0].amount").value(30000));
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(put("/api/attendance/1?date=2026-01-01&status=PRESENT")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/leaves?employeeId=1&date=2026-01-02")).andExpect(status().isCreated());
        mvc.perform(patch("/api/leaves/1?decision=APPROVED")).andExpect(status().isOk());
        mvc.perform(put("/api/attendance/1?date=2026-01-02&status=PRESENT")).andExpect(status().isConflict());
        mvc.perform(get("/api/attendance?date=2026-01-01")).andExpect(jsonPath("$[0].status").value("PRESENT"));
        mvc.perform(get("/api/leaves")).andExpect(jsonPath("$[0].status").value("APPROVED"));
        mvc.perform(patch("/api/leaves/1?decision=REJECTED")).andExpect(status().isConflict());
        mvc.perform(post("/api/leaves?employeeId=1&date=2026-01-01")).andExpect(status().isCreated());
        mvc.perform(patch("/api/leaves/2?decision=APPROVED")).andExpect(status().isConflict());
        mvc.perform(patch("/api/leaves/2?decision=REJECTED")).andExpect(status().isOk());
        mvc.perform(get("/api/payroll?month=2026-02")).andExpect(jsonPath("$[0].gross").value(0));
        mvc.perform(get("/api/payroll?month=2026-01")).andExpect(jsonPath("$[0].gross").value(1000));
    }
}
