package com.app.bankingapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.app.bankingapi.dto.DepositRequest;
import com.app.bankingapi.dto.TransferRequest;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.AccountStatus;
import com.app.bankingapi.entity.AccountType;
import com.app.bankingapi.entity.Transaction;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.AccountTypeRepository;
import com.app.bankingapi.repository.TransactionRepository;
import com.app.bankingapi.repository.UserRepository;

@SpringBootTest
class TransactionRollbackIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AccountTypeRepository accountTypeRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private TransactionRepository transactionRepository;

    private User owner;
    private Account source;
    private Account destination;

    @BeforeEach
    void setUp() {
        AccountType savings = accountTypeRepository.findByTypeNameIgnoreCase("SAVINGS")
                .orElseThrow(() -> new EntityNotFoundException("SAVINGS account type is missing"));
        owner = createUser("owner");
        User recipient = createUser("recipient");
        source = createAccount(owner, savings, new BigDecimal("100.00"));
        destination = createAccount(recipient, savings, BigDecimal.ZERO);
        doThrow(new DataIntegrityViolationException("Simulated audit insert failure"))
                .when(transactionRepository).save(any(Transaction.class));
    }

    @Test
    void depositRollsBackWhenAuditInsertFails() {
        assertThrows(DataIntegrityViolationException.class,
                () -> transactionService.deposit(source.getAccountNumber(), owner.getId(),
                        new DepositRequest(source.getAccountNumber(), new BigDecimal("25.00"))));

        assertBalance(source, new BigDecimal("100.00"));
    }

    @Test
    void transferRollsBackBothBalancesWhenAuditInsertFails() {
        assertThrows(DataIntegrityViolationException.class,
                () -> transactionService.transfer(owner.getId(), new TransferRequest(
                        source.getAccountNumber(), destination.getAccountNumber(), new BigDecimal("25.00"))));

        assertBalance(source, new BigDecimal("100.00"));
        assertBalance(destination, new BigDecimal("0.00"));
    }

    private User createUser(String prefix) {
        User user = new User();
        user.setFullName(prefix);
        user.setEmail(prefix + "+" + UUID.randomUUID() + "@example.com");
        user.setPassword("not-used-in-this-test");
        user.setRole("USER");
        return userRepository.saveAndFlush(user);
    }

    private Account createAccount(User user, AccountType type, BigDecimal balance) {
        Account account = new Account();
        account.setAccountNumber(UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        account.setAccountType(type);
        account.setBalance(balance);
        account.setStatus(AccountStatus.ACTIVE);
        account.setUser(user);
        return accountRepository.saveAndFlush(account);
    }

    private void assertBalance(Account account, BigDecimal expected) {
        assertEquals(expected, accountRepository.findById(account.getId()).orElseThrow().getBalance());
    }
}
