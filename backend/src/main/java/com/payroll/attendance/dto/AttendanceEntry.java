package com.payroll.attendance.dto;

import java.time.LocalDate;

public record AttendanceEntry(long employeeId, String name, LocalDate workDate, String status) {}
