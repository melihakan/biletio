package com.melih.biletio.identity.repository;

import java.util.Optional;

import com.melih.biletio.identity.entity.UserAccount;
import com.melih.biletio.identity.entity.AccountRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    @Query("select account from UserAccount account where lower(account.email) = :email")
    Optional<UserAccount> findByEmail(@Param("email") String email);

    @Modifying
    @Query(value = """
            INSERT INTO user_account (email, password_hash, role)
            VALUES (:email, :passwordHash, 'STUDENT')
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int register(@Param("email") String email, @Param("passwordHash") String passwordHash);

    @Query("""
            select u from UserAccount u
            where (:email = '' or locate(:email, lower(u.email)) > 0)
                and (:role is null or u.role = :role)
            order by u.id desc
            """)
    Page<UserAccount> searchUsers(@Param("email") String email, @Param("role") AccountRole role, Pageable pageable);
}
