package com.payroll.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class BootstrapAdmin implements ApplicationRunner {
    private final AccountRepository accounts;
    private final AuthService auth;
    private final String email;
    private final String password;

    BootstrapAdmin(AccountRepository accounts, AuthService auth,
                   @Value("${PAYFIELD_ADMIN_EMAIL:}") String email,
                   @Value("${PAYFIELD_ADMIN_PASSWORD:}") String password) {
        this.accounts = accounts;
        this.auth = auth;
        this.email = email;
        this.password = password;
    }

    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !password.isBlank() && accounts.empty()) {
            auth.create(email, password, "ADMIN", null);
        }
    }
}
