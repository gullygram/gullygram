package com.gullygram.backend.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${cors.allowed-origins:http://localhost:3000,http://localhost:5173,http://localhost:3001}")
    private String allowedOrigins;

    @Value("${cors.allowed-origin-patterns:}")
    private String allowedOriginPatterns;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/interests").permitAll()
                .requestMatchers("/api/health").permitAll()
                .requestMatchers("/uploads/**").permitAll()
                .requestMatchers("/api/admin/seed/**").permitAll()
                .requestMatchers("/api/test-token/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/societies").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/classes").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/coaches").permitAll()
                // Role-gated areas (spec: role-based auth). Seed endpoints above
                // must stay permitAll and ordered BEFORE this admin matcher.
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/coach/**").hasAnyRole("COACH", "ADMIN")
                .requestMatchers("/api/growth/**").permitAll()
                .requestMatchers("/ws/**").permitAll()
                // OG-preview SSR + anonymous share-click beacon (PR 4a/4c).
                .requestMatchers("/share/**").permitAll()
                .requestMatchers("/api/share/click").permitAll()
                // Auth-required collection endpoints on /api/circles must come BEFORE
                // the broader /api/circles/* permitAll below — otherwise the wildcard
                // would accidentally open them.
                .requestMatchers(HttpMethod.GET, "/api/circles/my", "/api/circles/nearby").authenticated()
                // Public huddle/circle detail — the share-link landing target so
                // WhatsApp recipients can view (and re-share) the card without
                // signing up. Single-segment wildcard, so other nested paths like
                // /api/circles/{id}/members stay auth-required (covered by the
                // trailing anyRequest().authenticated()).
                // All POST/PUT/PATCH/DELETE on the same paths remain auth-required.
                .requestMatchers(HttpMethod.GET, "/api/huddles/*").permitAll()
                // Public RSVP roster so anyone viewing the huddle (incl. anonymous
                // share-link viewers) can see who's registered. Returns alias +
                // avatar only — no contact info.
                .requestMatchers(HttpMethod.GET, "/api/huddles/*/participants").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/circles/*").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // Exact origins (no wildcards)
        configuration.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList()));
        
        // Wildcard patterns
        if (allowedOriginPatterns != null && !allowedOriginPatterns.isBlank()) {
            configuration.setAllowedOriginPatterns(Arrays.stream(allowedOriginPatterns.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList()));
        }
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
