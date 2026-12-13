package com.worksphere.backend.security;

import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final UserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .authorizeHttpRequests(auth -> auth
                // These dispatches continue a request that has already passed the filter chain.
                .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                // Public endpoints
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/h2-console/**").permitAll()

                .requestMatchers(HttpMethod.PUT, "/api/users/me/password").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/users/me/access").authenticated()
                .requestMatchers("/api/users/**").access(moduleAccess("ROLE_ADMIN", null))
                .requestMatchers(HttpMethod.DELETE, "/api/employees/**").access(moduleAccess("ROLE_ADMIN,ROLE_SUB_ADMIN", "Employees"))
                .requestMatchers(HttpMethod.DELETE, "/api/departments/**", "/api/payrolls/**")
                    .access(moduleAccess("ROLE_ADMIN", null))
                .requestMatchers(HttpMethod.GET, "/api/employees/options")
                    .access(moduleAccess(null, "Employees,Attendance,Leaves,Payroll,Documents"))
                .requestMatchers("/api/employees/**").access(moduleAccess(null, "Employees"))
                .requestMatchers("/api/designations/**", "/api/departments/**").access(moduleAccess(null, "Departments"))
                .requestMatchers("/api/dashboard/**").access(moduleAccess(null, "Dashboard"))
                .requestMatchers("/api/attendances/**").access(moduleAccess(null, "Attendance"))
                .requestMatchers(HttpMethod.PUT, "/api/leaverequests/**").access(moduleAccess("ROLE_ADMIN,ROLE_HR,ROLE_SUB_ADMIN", "Leaves"))
                .requestMatchers(HttpMethod.DELETE, "/api/leaverequests/**").access(moduleAccess("ROLE_ADMIN,ROLE_HR,ROLE_SUB_ADMIN", "Leaves"))
                .requestMatchers("/api/leaverequests/**").access(moduleAccess(null, "Leaves"))
                .requestMatchers("/api/payrolls/**").access(moduleAccess(null, "Payroll"))
                .requestMatchers("/api/reports/**").access(moduleAccess(null, "Reports"))
                .requestMatchers("/api/documents/**").access(moduleAccess(null, "Documents"))
                .anyRequest().authenticated()
            )
            .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private AuthorizationManager<RequestAuthorizationContext> moduleAccess(String roles, String modules) {
        List<String> allowedRoles = roles == null ? List.of() : List.of(roles.split(","));
        List<String> allowedModules = modules == null ? List.of() : List.of(modules.split(","));
        return (authentication, context) -> {
            var auth = authentication.get();
            if (!(auth.getPrincipal() instanceof WorkSpherePrincipal principal)
                    || principal.isPasswordChangeRequired()
                    || Boolean.TRUE.equals(context.getRequest().getAttribute(JwtAuthenticationFilter.PASSWORD_CHANGE_REQUIRED))) {
                return new AuthorizationDecision(false);
            }
            boolean hasRole = allowedRoles.isEmpty() || auth.getAuthorities().stream()
                    .anyMatch(authority -> allowedRoles.contains(authority.getAuthority()));
            boolean hasModule = allowedModules.isEmpty() || principal.getModules().stream()
                    .anyMatch(allowedModules::contains);
            return new AuthorizationDecision(hasRole && hasModule);
        };
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setExposedHeaders(List.of(HttpHeaders.CONTENT_DISPOSITION));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
