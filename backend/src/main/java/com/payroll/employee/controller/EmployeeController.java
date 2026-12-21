package com.payroll.employee.controller;

import com.payroll.employee.dto.CreateEmployeeRequest;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.service.EmployeeService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {
    private final EmployeeService service;

    public EmployeeController(EmployeeService service) {
        this.service = service;
    }

    @GetMapping
    List<EmployeeResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody CreateEmployeeRequest request) {
        service.create(request);
    }
}
