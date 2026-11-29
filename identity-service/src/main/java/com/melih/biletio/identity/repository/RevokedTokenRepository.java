package com.melih.biletio.identity.repository;

import java.time.Instant;

import com.melih.biletio.identity.entity.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Long> {

    @Query("select count(token) > 0 from RevokedToken token where token.tokenHash = :tokenHash")
    boolean isRevoked(@Param("tokenHash") String tokenHash);

    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO revoked_token (token_hash, expires_at)
            VALUES (:tokenHash, :expiresAt)
            ON CONFLICT (token_hash) DO NOTHING
            """, nativeQuery = true)
    void revoke(@Param("tokenHash") String tokenHash, @Param("expiresAt") Instant expiresAt);

    @Transactional
    @Modifying
    @Query("delete from RevokedToken token where token.expiresAt < :cutoff")
    void deleteExpired(@Param("cutoff") Instant cutoff);
}
