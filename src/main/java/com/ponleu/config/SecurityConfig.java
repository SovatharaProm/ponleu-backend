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

    private static final Set<String> TOKEN_ENDPOINTS = Set.of("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout");

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtDecoder jwtDecoder, UserRepository users, SessionService sessions,
                                    SecurityErrorWriter errors) throws Exception {
        DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();
        BearerTokenResolver bearerTokens = request -> TOKEN_ENDPOINTS.contains(request.getRequestURI()) ? null : headerResolver.resolve(request);

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, TOKEN_ENDPOINTS.toArray(String[]::new)).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/camdx/push").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/error").permitAll()
                        .requestMatchers("/api/v1/admin/users/*/communes", "/api/v1/admin/users/*/communes/**", "/api/v1/admin/commune-assignments")
                        .hasAuthority(Permission.COMMUNE_ASSIGN.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/users/**").hasAuthority(Permission.USER_VIEW.name())
                        .requestMatchers("/api/v1/admin/users/**").hasAuthority(Permission.USER_MANAGE.name())
                        .requestMatchers("/api/v1/admin/tasks/**").hasAuthority(Permission.TASK_ASSIGN.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/jobs/**", "/api/v1/admin/submissions/**", "/api/v1/admin/exchange-logs/**")
                        .hasAuthority(Permission.JOB_VIEW.name())
                        .requestMatchers("/api/v1/admin/submissions/**").hasAuthority(Permission.JOB_RETRY.name())
                        .requestMatchers("/api/v1/admin/jobs/**").hasAuthority(Permission.JOB_RETRY.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/dashboard").hasAuthority(Permission.TASK_VIEW_ALL.name())
                        .requestMatchers("/api/v1/admin/**").denyAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/tasks", "/api/v1/tasks/**").hasAuthority(Permission.TASK_VIEW.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/tasks/**").hasAuthority(Permission.TASK_WORK.name())
                        .requestMatchers(HttpMethod.PUT, "/api/v1/tasks/**").hasAuthority(Permission.TASK_WORK.name())
                        .anyRequest().authenticated())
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
