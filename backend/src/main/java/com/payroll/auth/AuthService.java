package com.payroll.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AuthService {
    record Access(String accessToken, String email, String role, Long employeeId) {}
    record Tokens(Access access, String refresh, Duration remaining) {}

    private final AccountRepository accounts;
    private final BCryptPasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    AuthService(AccountRepository accounts, BCryptPasswordEncoder passwords, JwtEncoder encoder) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.encoder = encoder;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    List<AccountRepository.UserSummary> list() {
        return accounts.list();
    }

    void create(String email, String password, String role, Long employeeId) {
        if (password.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !password.matches("[\\x20-\\x7E]+")
                || ("EMPLOYEE".equals(role) && employeeId == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Check password rules (12-72 standard letters, numbers, or symbols, no emojis) and employee link");
        }
        accounts.create(email.toLowerCase(Locale.ROOT), passwords.encode(password), role, employeeId);
    }

    @Transactional
    public Tokens login(String email, String password) {
        var user = accounts.find(email.toLowerCase(Locale.ROOT)).orElse(null);
        if (password.getBytes(StandardCharsets.UTF_8).length > 72 ||
                !passwords.matches(password, user == null ? dummyHash : user.passwordHash())
                || user == null || !user.enabled()) throw invalid();
        UUID id = UUID.randomUUID();
        String secret = secret();
        Instant expiry = Instant.now().plus(Duration.ofDays(7));
        accounts.start(id, user.id(), hash(secret), expiry);
        return issue(user, id, secret, expiry);
    }

    @Transactional
    public Tokens refresh(String previous) {
        var session = accounts.lock(hash(previous)).orElseThrow(AuthService::invalid);
        var user = accounts.enabled(session.userId()).orElseThrow(AuthService::invalid);
        String next = secret();
        accounts.rotate(session.id(), hash(next));
        return issue(user, session.id(), next, session.expiresAt().toInstant());
    }

    void logout(String secret) {
        accounts.revoke(hash(secret));
    }

    private Tokens issue(AccountRepository.Account user, UUID id, String secret, Instant expiry) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("payfield").subject(Long.toString(user.id()))
            .issuedAt(now).expiresAt(now.plusSeconds(900)).id(UUID.randomUUID().toString())
            .claim("sid", id.toString()).claim("role", user.role());
        if (user.employeeId() != null) claims.claim("employee", user.employeeId().toString());
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var jwt = encoder.encode(JwtEncoderParameters.from(header, claims.build()));
        return new Tokens(new Access(jwt.getTokenValue(), user.email(), user.role(), user.employeeId()),
            secret, Duration.between(now, expiry));
    }

    private String secret() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials or expired session");
    }
}
