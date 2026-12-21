package com.payroll.attendance.service;

import com.payroll.attendance.dto.AttendanceEntry;
import com.payroll.attendance.enums.AttendanceStatus;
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
public class AttendanceService {
    private final EmployeeLock employees;
    private final AttendanceRepository attendance;
    private final LeaveRepository leaves;

    public AttendanceService(EmployeeLock employees, AttendanceRepository attendance, LeaveRepository leaves) {
        this.employees = employees;
        this.attendance = attendance;
        this.leaves = leaves;
    }

    @Transactional(readOnly = true)
    public List<AttendanceEntry> list(LocalDate date) {
        return attendance.list(date, EmployeeScope.current());
    }

    @Transactional
    public void mark(long id, LocalDate date, AttendanceStatus status) {
        employees.acquire(id);
        if (status == AttendanceStatus.PRESENT && leaves.isApproved(id, date)) {
            throw new ResponseStatusException(CONFLICT, "Leave already approved for this date");
        }
        attendance.save(id, date, status);
    }
}
