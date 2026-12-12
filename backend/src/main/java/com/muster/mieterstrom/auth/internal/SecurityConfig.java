package com.muster.mieterstrom.auth.internal;

import com.muster.mieterstrom.auth.domain.InMemoryRateLimiter;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.shared.ProblemResponseWriter;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public InMemoryRateLimiter inMemoryRateLimiter(Clock clock) {
        return new InMemoryRateLimiter(clock);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            InMemoryRateLimiter rateLimiter,
            AuthProperties authProperties,
            ProblemResponseWriter problemResponseWriter)
            throws Exception {
        RateLimitFilter rateLimitFilter = new RateLimitFilter(rateLimiter, authProperties, problemResponseWriter);
        JwtAuthenticationFilter jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtService);

        return http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .headers(headers ->
                        headers.referrerPolicy(rp -> rp.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(
                        eh -> eh.authenticationEntryPoint((request, response, ex) -> problemResponseWriter.write(
                                        request,
                                        response,
                                        ApiProblemException.unauthenticated("Authentication required.")))
                                .accessDeniedHandler((request, response, ex) -> problemResponseWriter.write(
                                        request, response, ApiProblemException.unauthenticated("Access denied."))))
                .authorizeHttpRequests(
                        auth -> auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh")
                                .permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/v1/public/build")
                                .permitAll()
                                .requestMatchers(
                                        "/swagger-ui",
                                        "/swagger-ui/**",
                                        "/swagger-ui.html",
                                        "/v3/api-docs",
                                        "/v3/api-docs/**",
                                        "/v3/api-docs.yaml",
                                        "/actuator/health",
                                        "/actuator/health/**",
                                        "/actuator/info")
                                .permitAll()
                                .anyRequest()
                                .hasRole("TENANT"))
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
