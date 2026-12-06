package com.app.bankingapi.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.app.bankingapi.entity.MfaRecoveryCode;

public interface MfaRecoveryCodeRepository extends JpaRepository<MfaRecoveryCode, Long> {

    List<MfaRecoveryCode> findByUser_IdAndUsedFalse(Long userId);

    void deleteByUser_Id(Long userId);
}
