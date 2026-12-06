package com.app.bankingapi.repository;

import java.util.Optional;
import java.time.OffsetDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.app.bankingapi.entity.MfaChallenge;

import jakarta.persistence.LockModeType;

public interface MfaChallengeRepository extends JpaRepository<MfaChallenge, String> {

    void deleteByExpiresAtBefore(OffsetDateTime now);

    void deleteByUser_Id(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from MfaChallenge c where c.challengeHash = :hash")
    Optional<MfaChallenge> findByHashForUpdate(@Param("hash") String hash);
}
