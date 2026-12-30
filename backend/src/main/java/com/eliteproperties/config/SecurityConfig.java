package com.eliteproperties.config;

import com.eliteproperties.security.JwtAuthFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtFilter) throws Exception {
        http
            .csrf(c -> c.disable()) // stateless API; access token is sent in a header, not a cookie
            .cors(c -> {})
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.frameOptions(f -> f.deny()).contentTypeOptions(c -> {}))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/actuator/health", "/api/health").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/users/login", "/api/users/register", "/api/users/refresh",
                        "/api/users/logout", "/api/users/forgot", "/api/users/resend-verification",
                        "/api/users/admin", "/api/users/admin/refresh", "/api/users/admin/logout").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/users/reset/*").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/users/verify/*").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products/list", "/api/products/single/*", "/api/images/*").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/appointments/schedule", "/api/forms/submit").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/products/add", "/api/products/update", "/api/products/remove").hasRole("ADMIN")
                .requestMatchers("/api/appointments/all", "/api/appointments/stats", "/api/appointments/status",
                        "/api/appointments/update-meeting").hasRole("ADMIN")
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> json(res, 401, "Please sign in to continue", "UNAUTHORIZED"))
                .accessDeniedHandler((req, res, ex) -> json(res, 403, "You do not have permission to do that", "FORBIDDEN")))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void json(HttpServletResponse res, int status, String message, String code) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.getWriter().write("{\"success\":false,\"message\":\"" + message + "\",\"code\":\"" + code + "\"}");
    }

    /** Only the website and admin origins listed in CORS_ORIGINS may call the API with credentials. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origins}") String origins) {
        CorsConfiguration c = new CorsConfiguration();
        List<String> allowed = Arrays.stream(origins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        c.setAllowedOrigins(allowed);
        c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        c.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With"));
        c.setExposedHeaders(List.of("X-Export-Limit", "X-Export-Total", "X-Export-Truncated", "Content-Disposition"));
        c.setAllowCredentials(true);
        c.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource s = new UrlBasedCorsConfigurationSource();
        s.registerCorsConfiguration("/**", c);
        return s;
    }
}
