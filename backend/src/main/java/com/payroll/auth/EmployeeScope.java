package com.payroll.auth;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

public final class EmployeeScope {
    private EmployeeScope() {}

    // Only managers may query across employees.
    public static Long current() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_HR"))) {
            return null;
        }
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt && jwt.hasClaim("employee")) {
            return Long.valueOf(jwt.getClaimAsString("employee"));
        }
        throw new AccessDeniedException("Employee account required");
    }

    public static void check(long requested) {
        Long owner = current();
        if (owner != null && owner != requested) throw new AccessDeniedException("Access denied");
    }
}
