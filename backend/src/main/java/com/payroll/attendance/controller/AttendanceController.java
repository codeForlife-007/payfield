package com.payroll.attendance.controller;

import com.payroll.attendance.dto.AttendanceEntry;
import com.payroll.attendance.enums.AttendanceStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import com.payroll.attendance.service.AttendanceService;

@RestController
public class AttendanceController {
    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/attendance")
    List<AttendanceEntry> list(@RequestParam LocalDate date) {
        return service.list(date);
    }

    @PutMapping("/api/v1/attendance/{id}")
    void mark(@PathVariable long id, @RequestParam LocalDate date, @RequestParam AttendanceStatus status) {
        service.mark(id, date, status);
    }
}
