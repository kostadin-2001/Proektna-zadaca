package com.example.usermgmt.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import com.example.usermgmt.logging.AuthenticatedUserFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** REST API: stateless, HTTP Basic, no CSRF. */
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("SUPER_ADMIN")
                        // gym: both roles can read, only SUPER_ADMIN can change data
                        .requestMatchers(HttpMethod.GET, "/api/gym/**").hasAnyRole("SUPER_ADMIN", "MEMBER")
                        .requestMatchers("/api/gym/**").hasRole("SUPER_ADMIN")
                        .anyRequest().hasAnyRole("SUPER_ADMIN", "MEMBER"))
                .httpBasic(Customizer.withDefaults())
                .addFilterAfter(new AuthenticatedUserFilter(), AnonymousAuthenticationFilter.class)
                .build();
    }

    /** Web UI: session-based form login with CSRF protection. */
    @Bean
    @Order(2)
    SecurityFilterChain webSecurity(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/register", "/css/**", "/error").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/admin/**").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/gym/**").hasRole("SUPER_ADMIN")
                        .anyRequest().hasAnyRole("SUPER_ADMIN", "MEMBER"))
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout"))
                // records the signed-in user for the request log (see RequestLoggingFilter)
                .addFilterAfter(new AuthenticatedUserFilter(), AnonymousAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
