package com.payroll.payroll.controller;

import com.payroll.payroll.job.PayrollJobRepository.Job;
import com.payroll.payroll.job.PayrollJobs;
import java.time.YearMonth;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payroll/jobs")
public class PayrollJobsController {
    private final PayrollJobs jobs;

    public PayrollJobsController(PayrollJobs jobs) { this.jobs = jobs; }

    public record Submitted(String id) {}

    @PostMapping
    public ResponseEntity<Submitted> submit(@RequestParam YearMonth month) {
        return ResponseEntity.accepted().body(new Submitted(jobs.submit(month)));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<Submitted> retry(@PathVariable String id) {
        jobs.retry(id);
        return ResponseEntity.accepted().body(new Submitted(id));
    }
    @GetMapping("/{id}")
    public Job get(@PathVariable String id) { return jobs.get(id); }
}