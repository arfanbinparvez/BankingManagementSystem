package com.app.bankingapi.repository;



import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.app.bankingapi.entity.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByReferenceId(UUID referenceId);

    @Query("""
            select t from Transaction t
            where t.referenceId = :referenceId
              and (t.sourceAccountNumber in :accountNumbers
                   or t.destinationAccountNumber in :accountNumbers)
            """)
    Optional<Transaction> findOwnedByReferenceId(@Param("referenceId") UUID referenceId,
            @Param("accountNumbers") List<String> accountNumbers);

    Page<Transaction> findBySourceAccountNumberOrDestinationAccountNumber(
            String sourceAccountNumber,
            String destinationAccountNumber,
            Pageable pageable
    );

    @Query("""
            select t from Transaction t
            where t.sourceAccountNumber in :accountNumbers
               or t.destinationAccountNumber in :accountNumbers
            order by t.transactionTime desc
            """)
    Page<Transaction> findByAccountNumbers(@Param("accountNumbers") List<String> accountNumbers,
            Pageable pageable);
}
