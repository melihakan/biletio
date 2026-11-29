package com.melih.biletio.identity.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${biletio.notification.service-token:}") String notificationToken) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/users/get", "/api/v1/users/search")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").authenticated()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/internal/auth/session").authenticated()
                        .requestMatchers(HttpMethod.GET, "/internal/notifications/users/{userId}")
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
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public JwtIssuerValidator jwtIssuerValidator(@Value("${biletio.security.jwt.issuer}") String jwtIssuer) {
        return new JwtIssuerValidator(jwtIssuer);
    }

    @Bean
    public JwtTimestampValidator jwtTimestampValidator() {
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(Duration.ZERO);
        timestampValidator.setAllowEmptyExpiryClaim(false);
        return timestampValidator;
    }

    @Bean
    public JwtEncoder jwtEncoder(
            @Value("${biletio.security.jwt.public-key}") Resource publicKeyResource,
            @Value("${biletio.security.jwt.private-key}") Resource privateKeyResource) throws IOException {
        try (InputStream publicKeyStream = publicKeyResource.getInputStream();
                InputStream privateKeyStream = privateKeyResource.getInputStream()) {
            RSAPublicKey publicKey = RsaKeyConverters.x509().convert(publicKeyStream);
            RSAPrivateKey privateKey = RsaKeyConverters.pkcs8().convert(privateKeyStream);

            if (publicKey == null || privateKey == null
                    || publicKey.getModulus().bitLength() < 2048
                    || !publicKey.getModulus().equals(privateKey.getModulus())) {
                throw new IllegalArgumentException("JWT requires a matching RSA key pair of at least 2048 bits.");
            }

            return NimbusJwtEncoder.withKeyPair(publicKey, privateKey).build();
        }
    }
}
