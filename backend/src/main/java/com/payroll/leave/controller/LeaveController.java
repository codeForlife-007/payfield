package com.payroll.leave.controller;

import com.payroll.leave.dto.LeaveRequest;
import com.payroll.leave.enums.Decision;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import com.payroll.leave.service.LeaveService;
import static org.springframework.http.HttpStatus.CREATED;

@RestController
public class LeaveController {
    private final LeaveService service;

    public LeaveController(LeaveService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/leaves")
    List<LeaveRequest> list() {
        return service.list();
    }

    @PostMapping("/api/v1/leaves")
    @ResponseStatus(CREATED)
    void apply(@RequestParam long employeeId, @RequestParam LocalDate date) {
        service.apply(employeeId, date);
    }

    @PatchMapping("/api/v1/leaves/{id}")
    void decide(@PathVariable long id, @RequestParam Decision decision) {
        service.decide(id, decision);
    }
}
