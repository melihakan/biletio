package com.melih.biletio.gateway.security;


import java.net.http.HttpClient;
import java.time.Duration;

import com.melih.biletio.observability.CorrelationHttpInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class TokenRevocationValidator implements OAuth2TokenValidator<Jwt> {

    private final RestClient identityClient;

    public TokenRevocationValidator(
            @Value("${biletio.identity.url}") String identityUrl,
            CorrelationHttpInterceptor correlationHttpInterceptor) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(3));

        this.identityClient = RestClient.builder().requestInterceptor(correlationHttpInterceptor)
                .baseUrl(identityUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        try {
            int status = identityClient.get()
                    .uri("/internal/auth/session")
                    .headers(headers -> headers.setBearerAuth(token.getTokenValue()))
                    .exchange((request, response) -> response.getStatusCode().value());

            if (status == HttpStatus.NO_CONTENT.value()) {
                return OAuth2TokenValidatorResult.success();
            }
            if (status == HttpStatus.UNAUTHORIZED.value()) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "The access token is inactive.", null));
            }
            throw new JwtException("Identity service could not verify the access token.");
        } catch (RestClientException ex) {
            throw new JwtException("Identity service could not verify the access token.", ex);
        }
    }
}
