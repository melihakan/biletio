package com.melih.biletio.gateway.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    private static final String EVENT_PATH = "/api/{version:v[0-9]+}/events/**";
    private static final String TICKET_PATH = "/api/{version:v[0-9]+}/tickets/**";
    private static final String STUDENT = "STUDENT";
    private static final String ADMIN = "ADMIN";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/openapi/*.yaml").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/payments/callback").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/payments/checkout").hasAnyRole(STUDENT, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/users/get", "/api/v1/users/search")
                        .hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").authenticated()
                        .requestMatchers(HttpMethod.GET, EVENT_PATH).hasAnyRole(STUDENT, ADMIN)
                        .requestMatchers(HttpMethod.HEAD, EVENT_PATH).hasAnyRole(STUDENT, ADMIN)
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/events/get", "/api/v2/events/get", "/api/v1/events/search")
                        .hasAnyRole(STUDENT, ADMIN)
                        .requestMatchers(EVENT_PATH).hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/v1/tickets/admin/search").hasRole(ADMIN)
                        .requestMatchers(TICKET_PATH).hasAnyRole(STUDENT, ADMIN)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    public JwtIssuerValidator jwtIssuerValidator(@Value("${biletio.security.jwt.issuer}") String jwtIssuer) {
        return new JwtIssuerValidator(jwtIssuer);
    }
}
