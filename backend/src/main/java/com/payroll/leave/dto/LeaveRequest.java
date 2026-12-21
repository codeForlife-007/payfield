package com.payroll.leave.dto;

import java.time.LocalDate;

public record LeaveRequest(long id, long employeeId, String name, LocalDate leaveDate, String status) {}
