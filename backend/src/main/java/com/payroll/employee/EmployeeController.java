package com.payroll.employee;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private final JdbcClient db;

    public EmployeeController(JdbcClient db) {
        this.db = db;
    }

    enum Mode { OFFICE, WFH, ON_SITE }
    enum Salary { MONTHLY, DAILY }
    record NewEmployee(@NotBlank @Size(max = 100) String name, @NotNull Mode workMode,
                       @NotNull Salary salaryType, @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount) {}
    record Employee(long id, String name, String workMode, String salaryType, BigDecimal amount) {}

    @GetMapping
    List<Employee> list() {
        return db.sql("SELECT * FROM employee ORDER BY id").query(Employee.class).list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody NewEmployee employee) {
        db.sql("INSERT INTO employee(name, work_mode, salary_type, amount) VALUES (?,?,?,?)")
            .params(employee.name().strip(), employee.workMode().name(), employee.salaryType().name(), employee.amount())
            .update();
    }
}
