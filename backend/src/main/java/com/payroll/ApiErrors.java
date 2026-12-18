package com.payroll;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail invalidRecord() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Check the employee and any existing request for that date.");
    }
}
