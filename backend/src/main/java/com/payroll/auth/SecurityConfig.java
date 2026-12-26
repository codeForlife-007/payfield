package com.payroll.auth;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
class SecurityConfig {
    @Bean
    BCryptPasswordEncoder passwords() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecretKey signingKey(@Value("${payfield.jwt-key:}") String configured) {
        byte[] bytes = new byte[32];
        if (configured.isBlank()) {
            new SecureRandom().nextBytes(bytes);
        } else {
            bytes = Base64.getDecoder().decode(configured);
            if (bytes.length < 32) throw new IllegalArgumentException("JWT key requires at least 32 bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder decoder(SecretKey key, AccountRepository accounts) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).build();
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator("payfield"),
            new JwtClaimValidator<String>("sub", value -> value != null)));
        return token -> {
            Jwt jwt = decoder.decode(token);
            if (jwt.getExpiresAt() == null || !accounts.active(jwt)) {
                throw new BadJwtException("Session expired");
            }
            return jwt;
        };
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, JwtDecoder decoder) throws Exception {
        AuthenticationEntryPoint unauthorized = (req, res, ex) -> {
            res.setHeader("WWW-Authenticate", "Bearer");
            problem(res, 401, "Unauthorized");
        };
        AccessDeniedHandler forbidden = (req, res, ex) -> problem(res, 403, "Forbidden");
        return http
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Business APIs require bearer credentials. Cookie endpoints require a custom
            // header and reject cross-origin preflight requests.
            .csrf(c -> c.disable())
            .logout(l -> l.disable())
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh",
                    "/api/v1/auth/logout").permitAll()
                .requestMatchers("/api/v1/users", "/api/v1/users/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/attendance", "/api/v1/leaves",
                    "/api/v1/payroll").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/leaves").authenticated()
                .requestMatchers("/api/v1/**").hasAnyRole("ADMIN", "HR")
                .requestMatchers("/actuator/health/**",
                                 "/actuator/prometheus",
                                 "/swagger-ui.html",
                                 "/swagger-ui/**",
                                 "/v3/api-docs/**"
                ).permitAll()
                .anyRequest().denyAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
            .oauth2ResourceServer(o -> o.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden)
                .jwt(j -> j.decoder(decoder).jwtAuthenticationConverter(jwt ->
                    new JwtAuthenticationToken(jwt, List.of(
                        new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role")))))))
            .build();
    }

    private static void problem(HttpServletResponse response, int status, String title) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.getWriter().write("{\"title\":\"" + title + "\",\"status\":" + status + "}");
    }
}
