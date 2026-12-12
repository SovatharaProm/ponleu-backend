package com.ponleu.config;

import com.ponleu.enums.Permission;
import com.ponleu.repository.UserRepository;
import com.ponleu.security.ActiveUserFilter;
import com.ponleu.security.SecurityErrorWriter;
import com.ponleu.service.SessionService;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private static final Set<String> PUBLIC_AUTH_ENDPOINTS = Set.of("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout");

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtDecoder jwtDecoder, UserRepository users, SessionService sessions,
                                    SecurityErrorWriter errors) throws Exception {
        DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();
        BearerTokenResolver bearerTokens = request -> PUBLIC_AUTH_ENDPOINTS.contains(request.getRequestURI()) ? null : headerResolver.resolve(request);

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, PUBLIC_AUTH_ENDPOINTS.toArray(String[]::new)).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/password").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/roles").hasAuthority(Permission.USER_VIEW.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/users/*/transfer").hasAuthority(Permission.USER_MANAGE.name())
                        .requestMatchers("/api/v1/commune-assignments", "/api/v1/users/*/communes", "/api/v1/users/*/communes/**")
                        .hasAuthority(Permission.COMMUNE_ASSIGN.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/users", "/api/v1/users/**").hasAuthority(Permission.USER_VIEW.name())
                        .requestMatchers("/api/v1/users", "/api/v1/users/**").hasAuthority(Permission.USER_MANAGE.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/dashboard").hasAuthority(Permission.DASHBOARD_VIEW.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/dashboard/me").hasAuthority(Permission.OWN_STATS_VIEW.name())
                        .requestMatchers("/api/v1/sync-runs", "/api/v1/sync-runs/**").hasAuthority(Permission.SYNC_RUN.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/exchange-logs").hasAuthority(Permission.EXCHANGE_LOG_VIEW.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/jobs", "/api/v1/submissions").hasAuthority(Permission.JOB_VIEW.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/jobs/*/retry").hasAuthority(Permission.JOB_RETRY.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/submissions/*/resend")
                        .hasAnyAuthority(Permission.JOB_RETRY.name(), Permission.TASK_WORK.name())
                        .requestMatchers(HttpMethod.PUT, "/api/v1/tasks/*/assignee").hasAuthority(Permission.TASK_ASSIGN.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/tasks", "/api/v1/tasks/**").hasAuthority(Permission.TASK_VIEW.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/tasks/**").hasAuthority(Permission.TASK_WORK.name())
                        .requestMatchers(HttpMethod.PUT, "/api/v1/tasks/**").hasAuthority(Permission.TASK_WORK.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/provinces", "/api/v1/districts", "/api/v1/communes", "/api/v1/auth/me")
                        .authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(bearerTokens)
                        .jwt(jwt -> jwt.decoder(jwtDecoder))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(handling -> handling.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .addFilterAfter(new ActiveUserFilter(users, sessions, errors), BearerTokenAuthenticationFilter.class)
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecurityProperties properties) {
        return NimbusJwtDecoder.withSecretKey(signingKey(properties)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtEncoder jwtEncoder(SecurityProperties properties) {
        return NimbusJwtEncoder.withSecretKey(signingKey(properties)).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private static SecretKey signingKey(SecurityProperties properties) {
        return new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
