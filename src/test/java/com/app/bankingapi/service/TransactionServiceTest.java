package com.app.bankingapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.app.bankingapi.dto.TransferRequest;
import com.app.bankingapi.dto.TransactionResponse;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.AccountStatus;
import com.app.bankingapi.entity.Transaction;
import com.app.bankingapi.entity.TransactionStatus;
import com.app.bankingapi.entity.TransactionType;
import com.app.bankingapi.exception.AccountNotActiveException;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.exception.InsufficientFundsException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private TransactionService transactionService;

    private Account source;
    private Account destination;

    @BeforeEach
    void setUp() {
        source = new Account();
        source.setId(1L);
        source.setAccountNumber("ACC0000001");
        source.setStatus(AccountStatus.ACTIVE);
        source.setBalance(new BigDecimal("1000.00"));
        source.setUser(owner(1L));

        destination = new Account();
        destination.setId(2L);
        destination.setAccountNumber("ACC0000002");
        destination.setStatus(AccountStatus.ACTIVE);
        destination.setBalance(new BigDecimal("0.00"));
        destination.setUser(owner(1L));

    }

    private void stubTransactionSave() {
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            tx.setId(10L);
            tx.setReferenceId(UUID.randomUUID());
            return tx;
        });
    }

    private static com.app.bankingapi.entity.User owner(Long id) {
        com.app.bankingapi.entity.User user = new com.app.bankingapi.entity.User();
        user.setId(id);
        return user;
    }

    @Test
    void transfer_shouldMoveAmountAtomicallyAndRecordTransaction() {
        stubTransactionSave();
        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumberLocked("ACC0000002")).thenReturn(Optional.of(destination));

        TransactionResponse response = transactionService.transfer(1L,
                new TransferRequest("ACC0000001", "ACC0000002", new BigDecimal("500.00")));

        assertNotNull(response);
        assertEquals(TransactionType.TRANSFER.name(), response.type());
        assertEquals(TransactionStatus.SUCCESS.name(), response.status());
        assertEquals(new BigDecimal("500.00"), response.amount());
        assertEquals("ACC0000001", response.sourceAccountNumber());
        assertEquals("ACC0000002", response.destinationAccountNumber());
        assertEquals(new BigDecimal("500.00"), source.getBalance());
        assertEquals(new BigDecimal("500.00"), destination.getBalance());
        verify(accountRepository).save(source);
        verify(accountRepository).save(destination);
        verify(transactionRepository, times(1)).save(any(Transaction.class));
    }

    @Test
    void transfer_shouldRejectSameAccount() {
        assertThrows(IllegalArgumentException.class,
                () -> transactionService.transfer(1L,
                        new TransferRequest("ACC0000001", "ACC0000001", new BigDecimal("50.00"))));
    }

    @Test
    void transfer_shouldRejectInsufficientFunds() {
        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumberLocked("ACC0000002")).thenReturn(Optional.of(destination));

        assertThrows(InsufficientFundsException.class,
                () -> transactionService.transfer(1L,
                        new TransferRequest("ACC0000001", "ACC0000002", new BigDecimal("5000.00"))));
    }

    @Test
    void transfer_shouldRejectUnknownDestination() {
        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumberLocked("ACC0000002")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> transactionService.transfer(1L,
                        new TransferRequest("ACC0000001", "ACC0000002", new BigDecimal("50.00"))));
    }

    @Test
    void transfer_shouldAllowOtherUsersDestination() {
        stubTransactionSave();
        Account notOwned = new Account();
        notOwned.setId(3L);
        notOwned.setAccountNumber("ACC0000003");
        notOwned.setStatus(AccountStatus.ACTIVE);
        notOwned.setBalance(BigDecimal.ZERO);
        notOwned.setUser(owner(2L));

        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumberLocked("ACC0000003")).thenReturn(Optional.of(notOwned));

        TransactionResponse response = transactionService.transfer(1L,
                new TransferRequest("ACC0000001", "ACC0000003", new BigDecimal("50.00")));

        assertEquals("ACC0000003", response.destinationAccountNumber());
        assertEquals(new BigDecimal("950.00"), source.getBalance());
        assertEquals(new BigDecimal("50.00"), notOwned.getBalance());
    }

    @Test
    void transfer_shouldRejectInactiveDestination() {
        Account frozen = new Account();
        frozen.setId(3L);
        frozen.setAccountNumber("ACC0000003");
        frozen.setStatus(AccountStatus.FROZEN);
        frozen.setBalance(BigDecimal.ZERO);
        frozen.setUser(owner(1L));

        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumberLocked("ACC0000003")).thenReturn(Optional.of(frozen));

        assertThrows(AccountNotActiveException.class,
                () -> transactionService.transfer(1L,
                        new TransferRequest("ACC0000001", "ACC0000003", new BigDecimal("50.00"))));
    }

    @Test
    void deposit_shouldRecordTransaction() {
        stubTransactionSave();
        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransactionResponse response = transactionService.deposit("ACC0000001", 1L,
                new com.app.bankingapi.dto.DepositRequest("ACC0000001", new BigDecimal("250.00")));

        assertEquals(new BigDecimal("1250.00"), source.getBalance());
        assertEquals(TransactionType.DEPOSIT.name(), response.type());
        assertEquals("ACC0000001", response.destinationAccountNumber());
    }

    @Test
    void withdraw_shouldRecordTransaction() {
        stubTransactionSave();
        when(accountRepository.findByAccountNumberLocked("ACC0000001")).thenReturn(Optional.of(source));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransactionResponse response = transactionService.withdraw("ACC0000001", 1L,
                new com.app.bankingapi.dto.WithdrawRequest("ACC0000001", new BigDecimal("250.00")));

        assertEquals(new BigDecimal("750.00"), source.getBalance());
        assertEquals(TransactionType.WITHDRAWAL.name(), response.type());
        assertEquals("ACC0000001", response.sourceAccountNumber());
    }

    @Test
    void getTransactions_shouldReturnPage() {
        when(accountRepository.findByUser_Id(1L)).thenReturn(List.of(source, destination));
        when(transactionRepository.findByAccountNumbers(anyList(), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(org.springframework.data.domain.Page.empty());

        var page = transactionService.getTransactions(1L,
                org.springframework.data.domain.PageRequest.of(0, 10));

        assertNotNull(page);
        assertEquals(0, page.getTotalElements());
    }
}
