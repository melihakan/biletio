package com.melih.biletio.identity.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.melih.biletio.identity.entity.UserAccount;
import com.melih.biletio.identity.repository.RevokedTokenRepository;
import com.melih.biletio.identity.repository.UserAccountRepository;
import com.melih.biletio.observability.LogContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class AuthServiceImpl implements AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final int TOKEN_LIFETIME_SECONDS = 900;
    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    private final LogContext logContext;
    private final UserAccountRepository userAccountRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final String missingAccountPasswordHash;
    private final String jwtIssuer;
    private final String jwtAudience;
    private final TransactionTemplate transactionTemplate;

    public AuthServiceImpl(
            UserAccountRepository userAccountRepository,
            RevokedTokenRepository revokedTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            @Value("${biletio.security.jwt.issuer}") String jwtIssuer,
            @Value("${biletio.security.jwt.audience}") String jwtAudience,
            TransactionTemplate transactionTemplate,
            LogContext logContext) {
        this.logContext = logContext;
        this.userAccountRepository = userAccountRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.missingAccountPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
        this.jwtIssuer = jwtIssuer;
        this.jwtAudience = jwtAudience;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public RegisterAnswer register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES
                || request.password().indexOf('\0') >= 0) {
            return new RegisterAnswer(RegisterStatus.INVALID_REQUEST, null);
        }
        try {
            String email = request.email().toLowerCase(Locale.ROOT);
            String passwordHash = passwordEncoder.encode(request.password());
            return transactionTemplate.execute(transaction -> {
                if (userAccountRepository.register(email, passwordHash) == 0) {
                    return new RegisterAnswer(RegisterStatus.CONFLICT, null);
                }
                Long userId = userAccountRepository.findByEmail(email).orElseThrow().getId();
                logContext.user(userId.toString());
                logger.info("Account registered.");
                return new RegisterAnswer(RegisterStatus.SUCCESS, userId);
            });
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new RegisterAnswer(RegisterStatus.FAILURE, null);
        }
    }

    @Override
    public LoginAnswer login(LoginRequest request) {
        String password = request.password();
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES
                || password.indexOf('\0') >= 0) {
            return new LoginAnswer(LoginStatus.INVALID_REQUEST, null, null, null);
        }

        try {
            String email = request.email().toLowerCase(Locale.ROOT);
            UserAccount account = userAccountRepository.findByEmail(email).orElse(null);
            String passwordHash = account == null ? missingAccountPasswordHash : account.getPasswordHash();
            boolean passwordMatches = passwordEncoder.matches(password, passwordHash);

            if (!passwordMatches || account == null) {
                return new LoginAnswer(LoginStatus.INVALID_CREDENTIALS, null, null, null);
            }

            logContext.user(account.getId().toString());
            logger.info("Login succeeded.");
            Instant issuedAt = Instant.now();
            JwtClaimsSet claims = JwtClaimsSet.builder()
                    .issuer(jwtIssuer)
                    .subject(account.getId().toString())
                    .audience(List.of(jwtAudience))
                    .id(UUID.randomUUID().toString())
                    .issuedAt(issuedAt)
                    .expiresAt(issuedAt.plusSeconds(TOKEN_LIFETIME_SECONDS))
                    .claim("role", account.getRole().name())
                    .build();
            JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
            String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

            return new LoginAnswer(LoginStatus.SUCCESS, accessToken, "Bearer", TOKEN_LIFETIME_SECONDS);
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new LoginAnswer(LoginStatus.FAILURE, null, null, null);
        }
    }

    @Override
    public LogoutAnswer logout(LogoutRequest request) {
        try {
            revokedTokenRepository.deleteExpired(Instant.now().minus(1, ChronoUnit.MINUTES));
            revokedTokenRepository.revoke(tokenHash(request.token().getTokenValue()), request.token().getExpiresAt());
            return new LogoutAnswer(SessionStatus.SUCCESS);
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new LogoutAnswer(SessionStatus.FAILURE);
        }
    }

    @Override
    public GetSessionAnswer getSession(GetSessionRequest request) {
        try {
            if (revokedTokenRepository.isRevoked(tokenHash(request.token().getTokenValue()))) {
                return new GetSessionAnswer(SessionStatus.REVOKED);
            }
            return new GetSessionAnswer(SessionStatus.SUCCESS);
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new GetSessionAnswer(SessionStatus.FAILURE);
        }
    }

    private String tokenHash(String accessToken) throws NoSuchAlgorithmException {
        // Hash the signed input so alternate encodings of the same signature share one entry.
        String signingInput = accessToken.substring(0, accessToken.lastIndexOf('.'));
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(signingInput.getBytes(StandardCharsets.US_ASCII));
        return HexFormat.of().formatHex(digest);
    }
}
