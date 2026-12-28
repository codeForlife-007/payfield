package com.payroll.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
class AuthController {
    enum Role { ADMIN, HR, EMPLOYEE }
    record Login(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(max=72) String password) {}
    record NewUser(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(min=12,max=72) String password,
                   @NotNull Role role, @Positive Long employeeId) {}

    private final AuthService auth;
    private final boolean secure;
    private final Map<String, Attempts> failures = new LinkedHashMap<>(128, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
            return size() > 4096;
        }
    };
    private record Attempts(int count, long until) {}

    AuthController(AuthService auth, @Value("${payfield.secure-cookie:true}") boolean secure) {
        this.auth = auth;
        this.secure = secure;
    }

    @GetMapping("/users")
    List<AccountRepository.UserSummary> list() {
        return auth.list();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody NewUser user) {
        auth.create(user.email(), user.password(), user.role().name(), user.employeeId());
    }

    @PostMapping("/auth/login")
    ResponseEntity<AuthService.Access> login(@RequestHeader("X-Payfield") String header,
                                             @Valid @RequestBody Login login) {
        String email = login.email().toLowerCase(Locale.ROOT);
        synchronized (failures) {
            long now = System.currentTimeMillis();
            var attempts = failures.get(email);
            if (attempts == null || attempts.until() <= now) attempts = new Attempts(0, now + 60000);
            if (attempts.count() >= 8) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Try again in a minute");
            }
            failures.put(email, new Attempts(attempts.count() + 1, attempts.until()));
        }
        var result = auth.login(email, login.password());
        synchronized (failures) {
            failures.remove(email);
        }
        return response(result);
    }

    @PostMapping("/auth/refresh")
    ResponseEntity<AuthService.Access> refresh(@RequestHeader("X-Payfield") String header,
            @CookieValue(name="payfield_refresh", defaultValue="") String token) {
        return response(auth.refresh(token));
    }

    @PostMapping("/auth/logout")
    ResponseEntity<Void> logout(@RequestHeader("X-Payfield") String header,
            @CookieValue(name="payfield_refresh", defaultValue="") String token) {
        auth.logout(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    private ResponseEntity<AuthService.Access> response(AuthService.Tokens tokens) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, cookie(tokens.refresh(), tokens.remaining())).body(tokens.access());
    }

    private String cookie(String value, Duration lifetime) {
        return ResponseCookie.from("payfield_refresh", value).httpOnly(true).secure(secure)
            .sameSite("Strict").path("/api/v1/auth").maxAge(lifetime).build().toString();
    }
}
