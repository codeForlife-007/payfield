package com.payroll.leave.service;

import com.payroll.leave.dto.LeaveRequest;
import com.payroll.leave.enums.Decision;
import java.time.LocalDate;
import java.util.List;
import com.payroll.auth.EmployeeScope;
import com.payroll.employee.repository.EmployeeLock;
import com.payroll.attendance.repository.AttendanceRepository;
import com.payroll.leave.repository.LeaveRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import org.springframework.stereotype.Service;

@Service
public class LeaveService {
    private final EmployeeLock employees;
    private final AttendanceRepository attendance;
    private final LeaveRepository leaves;

    public LeaveService(EmployeeLock employees, AttendanceRepository attendance, LeaveRepository leaves) {
        this.employees = employees;
        this.attendance = attendance;
        this.leaves = leaves;
    }

    @Transactional(readOnly = true)
    public List<LeaveRequest> list() {
        return leaves.list(EmployeeScope.current());
    }

    @Transactional
    public void apply(long employeeId, LocalDate date) {
        EmployeeScope.check(employeeId);
        leaves.insert(employeeId, date);
    }

    @Transactional
    public void decide(long id, Decision decision) {
        var request = leaves.lockForReview(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (!request.status().equals("PENDING")) {
            throw new ResponseStatusException(CONFLICT, "Request already reviewed");
        }
        if (decision == Decision.APPROVED) {
            employees.acquire(request.employeeId());
            if (attendance.isPresent(request.employeeId(), request.leaveDate())) {
                throw new ResponseStatusException(CONFLICT, "Employee already marked present");
            }
        }
        leaves.decide(id, decision);
    }
}
