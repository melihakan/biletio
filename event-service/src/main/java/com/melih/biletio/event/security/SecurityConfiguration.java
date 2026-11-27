package com.melih.biletio.event.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${biletio.notification.service-token:}") String notificationToken) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/events/get",
                                "/api/v2/events/get",
                                "/api/v1/events/search")
                        .hasAnyRole("STUDENT", "ADMIN")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/events/create", "/api/v1/events/update", "/api/v1/events/delete")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/internal/notifications/events/{eventId}")
                        .access((authentication, context) -> {
                            String provided = context.getRequest().getHeader("X-Notification-Token");
                            return new AuthorizationDecision(!notificationToken.isBlank() && provided != null
                                    && MessageDigest.isEqual(
                                            notificationToken.getBytes(StandardCharsets.UTF_8),
                                            provided.getBytes(StandardCharsets.UTF_8)));
                        })
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    JwtIssuerValidator jwtIssuerValidator(@Value("${biletio.security.jwt.issuer}") String issuer) {
        return new JwtIssuerValidator(issuer);
    }

}
