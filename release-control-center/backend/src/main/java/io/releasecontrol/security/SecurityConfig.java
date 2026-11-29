package io.releasecontrol.security;

import io.releasecontrol.config.SecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Server-side role checks for every privileged action (report §4.7, Table 6.3 T-18). Stateless HTTP Basic over
 * TLS-terminated ingress; credentials are never sent to the browser bundle.
 */
@Configuration
public class SecurityConfig {
    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    PasswordEncoder passwordEncoder() { return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }

    @Bean
    UserDetailsService users(SecurityProperties props, PasswordEncoder enc) {
        List<UserDetails> users = new ArrayList<>();
        users.add(User.withUsername("viewer").password(enc.encode(orRandom(props.viewerPassword(), "viewer"))).roles("VIEWER").build());
        users.add(User.withUsername("operator").password(enc.encode(orRandom(props.operatorPassword(), "operator")))
                .roles("VIEWER", "OPERATOR").build());
        users.add(User.withUsername("ci").password(enc.encode(orRandom(props.ingestToken(), "ci"))).roles("INGEST").build());
        return new InMemoryUserDetailsManager(users);
    }

    private static String orRandom(String v, String user) {
        if (v != null && !v.isBlank()) return v;
        byte[] b = new byte[18];
        new SecureRandom().nextBytes(b);
        log.warn("No password configured for '{}': generated a random one; this account is effectively disabled", user);
        return HexFormat.of().formatHex(b);
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable) // stateless API, Basic credentials sent explicitly per request
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h
                    .contentSecurityPolicy(c -> c.policyDirectives(
                            "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; frame-ancestors 'none'"))
                    .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .authorizeHttpRequests(a -> a
                    .requestMatchers("/actuator/health/**", "/actuator/prometheus", "/actuator/info").permitAll()
                    .requestMatchers("/", "/index.html", "/assets/**", "/favicon.svg", "/login", "/delivery", "/dora", "/settings", "/audit").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/events/**").hasAnyRole("INGEST", "OPERATOR")
                    .requestMatchers(HttpMethod.POST, "/api/v1/rollouts/**", "/api/v1/simulation/**").hasRole("OPERATOR")
                    .requestMatchers(HttpMethod.GET, "/api/v1/**").hasAnyRole("VIEWER", "OPERATOR")
                    .anyRequest().denyAll())
            .httpBasic(b -> b.authenticationEntryPoint((req, res, ex) -> {
                // No WWW-Authenticate header: avoids the browser's native prompt; the SPA shows its own sign-in.
                res.setStatus(401);
                res.setContentType("application/problem+json");
                res.getWriter().write("{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Sign in required\"}");
            }));
        return http.build();
    }
}
