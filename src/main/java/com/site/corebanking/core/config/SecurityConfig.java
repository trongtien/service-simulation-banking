package com.site.corebanking.core.config;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import com.site.corebanking.core.enums.RoleEnum;
import com.site.corebanking.core.security.RestSecurityErrorHandler;
import com.site.corebanking.core.security.SessionJwtAuthenticationConverter;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
            "/auth/register", "/auth/login", "/auth/refresh",
            "/auth/admin/login", "/auth/admin/refresh",
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
            "/actuator/health/**"
    };

    private final RestSecurityErrorHandler errorHandler;
    private final SessionJwtAuthenticationConverter jwtAuthenticationConverter;

    /**
     * Tách chain riêng, không đọc Bearer token: client thường tự gắn access token
     * vào mọi request, nếu chung chain
     * thì access token hết hạn sẽ làm chính /auth/refresh và /auth/login trả 401.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain publicFilterChain(HttpSecurity http) throws Exception {
        return stateless(http.securityMatcher(PUBLIC_PATHS))
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        return stateless(http)
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/auth/logout").hasRole(RoleEnum.USER.name())
                        .requestMatchers(HttpMethod.POST, "/accounts/*/lock", "/accounts/*/unlock")
                        .hasRole(RoleEnum.USER.name())
                        .requestMatchers("/auth/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/provinces").authenticated()

                        .anyRequest().hasRole(RoleEnum.ADMIN.name()))
                .oauth2ResourceServer(server -> server
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .build();
    }

    private static HttpSecurity stateless(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }
}
