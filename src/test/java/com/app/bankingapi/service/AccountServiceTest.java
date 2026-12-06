package com.app.bankingapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatcher;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.app.bankingapi.dto.AccountCreateRequest;
import com.app.bankingapi.dto.AccountResponse;
import com.app.bankingapi.entity.Account;
import com.app.bankingapi.entity.AccountStatus;
import com.app.bankingapi.entity.AccountType;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.AccountRepository;
import com.app.bankingapi.repository.AccountTypeRepository;
import com.app.bankingapi.repository.TransactionRepository;
import com.app.bankingapi.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AccountTypeRepository accountTypeRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AccountService accountService;

    private User user;
    private AccountType savingsType;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("alice@example.com");

        savingsType = new AccountType();
        savingsType.setId(1L);
        savingsType.setTypeName("SAVINGS");
        savingsType.setActive(true);

    }

    @Test
    void createAccount_shouldPersistAccountAndInitialDeposit() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(accountTypeRepository.findByTypeNameIgnoreCase("SAVINGS")).thenReturn(Optional.of(savingsType));
        when(accountRepository.existsByAccountNumber(any())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> {
            Account account = invocation.getArgument(0);
            account.setId(50L);
            return account;
        });

        AccountResponse response = accountService.createAccount(
                1L, new AccountCreateRequest("SAVINGS", new BigDecimal("100.00")));

        assertNotNull(response);
        assertEquals("SAVINGS", response.accountType());
        assertEquals(new BigDecimal("100.00"), response.balance());
        assertEquals(AccountStatus.ACTIVE.name(), response.status());
        verify(transactionRepository, times(1)).save(argThat((ArgumentMatcher<com.app.bankingapi.entity.Transaction>) t ->
                "DEPOSIT".equals(t.getType().name())));
    }

    @Test
    void createAccount_shouldMatchAccountTypeIgnoringCaseAndWhitespace() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(accountTypeRepository.findByTypeNameIgnoreCase("Savings")).thenReturn(Optional.of(savingsType));
        when(accountRepository.existsByAccountNumber(any())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse response = accountService.createAccount(
                1L, new AccountCreateRequest("  Savings  ", null));

        assertEquals("SAVINGS", response.accountType());
        assertEquals(BigDecimal.ZERO, response.balance());
    }

    @Test
    void createAccount_shouldRejectUnknownUser() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> accountService.createAccount(99L, new AccountCreateRequest("SAVINGS", null)));
    }

    @Test
    void createAccount_shouldRejectUnknownAccountType() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(accountTypeRepository.findByTypeNameIgnoreCase("FIXED")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> accountService.createAccount(1L, new AccountCreateRequest("FIXED", null)));
    }

    @Test
    void listAccounts_shouldReturnOwnedAccounts() {
        Account account = new Account();
        account.setId(1L);
        account.setAccountNumber("ACC0000001");
        account.setBalance(new BigDecimal("500.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account.setAccountType(savingsType);
        account.setUser(user);

        when(accountRepository.findByUser_Id(1L)).thenReturn(List.of(account));

        List<AccountResponse> accounts = accountService.listAccounts(1L);

        assertEquals(1, accounts.size());
        assertEquals("ACC0000001", accounts.get(0).accountNumber());
    }

    @Test
    void getAccount_shouldReturnOwnedAccount() {
        Account account = new Account();
        account.setId(1L);
        account.setAccountNumber("ACC0000001");
        account.setAccountType(savingsType);
        account.setUser(user);

        when(accountRepository.findByAccountNumber("ACC0000001")).thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccount(1L, "ACC0000001");

        assertEquals("ACC0000001", response.accountNumber());
    }

    @Test
    void getAccount_shouldRejectOtherUsersAccount() {
        User other = new User();
        other.setId(2L);
        Account account = new Account();
        account.setUser(other);

        when(accountRepository.findByAccountNumber("ACC0000001")).thenReturn(Optional.of(account));

        assertThrows(EntityNotFoundException.class,
                () -> accountService.getAccount(1L, "ACC0000001"));
    }

    @Test
    void findOwnedActive_shouldRejectMissingAccount() {
        when(accountRepository.findByAccountNumber("MISSING")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> accountService.findOwnedActive(1L, "MISSING"));
    }
}
