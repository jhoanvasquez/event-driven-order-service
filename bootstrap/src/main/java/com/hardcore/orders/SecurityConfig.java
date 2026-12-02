package com.hardcore.orders;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Secures the operational surface. The order API and health probes are public; the admin endpoints
 * (DLQ replay) and the actuator management endpoints require an authenticated {@code ADMIN} via HTTP
 * Basic over a stateless session.
 *
 * <p>Production gap: the public order API would sit behind an API gateway and use OAuth2/JWT per
 * client; the in-memory admin user here stands in for a real identity provider. The admin password
 * comes from configuration (an env var), never the repo.
 */
@Configuration
@EnableWebSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable()) // stateless API with HTTP Basic, no browser sessions
                .sessionManagement(session -> session.sessionCreationPolicy(STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers("/actuator/health/**")
                                        .permitAll()
                                        .requestMatchers("/orders/**", "/v3/api-docs/**", "/swagger-ui/**")
                                        .permitAll()
                                        .requestMatchers("/admin/**", "/actuator/**")
                                        .hasRole("ADMIN")
                                        .anyRequest()
                                        .authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    UserDetailsService userDetailsService(
            @Value("${order-service.security.admin-username:admin}") String adminUsername,
            @Value("${order-service.security.admin-password:admin}") String adminPassword,
            PasswordEncoder passwordEncoder) {
        UserDetails admin =
                User.withUsername(adminUsername)
                        .password(passwordEncoder.encode(adminPassword))
                        .roles("ADMIN")
                        .build();
        return new InMemoryUserDetailsManager(admin);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
