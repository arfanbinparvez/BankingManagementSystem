package com.app.bankingapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.app.bankingapi.dto.AuthResponse;
import com.app.bankingapi.dto.RegisterRequest;
import com.app.bankingapi.dto.LoginRequest;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class BankingApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void fullBankingFlow() throws Exception {
        String aliceToken = registerAndLogin("alice@example.com", "Alice");
        String bobToken = registerAndLogin("bob@example.com", "Bob");

        String aliceAccount = createAccount(aliceToken, "SAVINGS", new BigDecimal("0.00"));
        String bobAccount = createAccount(bobToken, "CHECKING", new BigDecimal("0.00"));

        deposit(aliceToken, aliceAccount, new BigDecimal("1000.00")).andExpect(status().isOk());

        transfer(aliceToken, aliceAccount, bobAccount, new BigDecimal("500.00"));

        getAccount(aliceToken, aliceAccount)
                .andExpect(jsonPath("$.balance").value(500.00));
        getAccount(bobToken, bobAccount)
                .andExpect(jsonPath("$.balance").value(500.00));

        listTransactions(aliceToken).andExpect(jsonPath("$.content").isNotEmpty());
        Long transactionId = jdbcTemplate.queryForObject(
                "select id from transactions order by id fetch first row only", Long.class);
        assertThrows(DataAccessException.class,
                () -> jdbcTemplate.update("update transactions set amount = amount where id = ?", transactionId));
        assertThrows(DataAccessException.class,
                () -> jdbcTemplate.update("delete from transactions where id = ?", transactionId));

        // Cross-user access must be denied
        getAccount(aliceToken, bobAccount).andExpect(status().isNotFound());

        // Concurrent withdrawals must not spend the same balance twice.
        verifyConcurrentWithdrawals(aliceToken, aliceAccount);
        getAccount(aliceToken, aliceAccount).andExpect(jsonPath("$.balance").value(100.00));

        // Overdraft withdrawal must be rejected
        withdraw(aliceToken, aliceAccount, new BigDecimal("9999.00")).andExpect(status().isBadRequest());
        deposit(aliceToken, aliceAccount, new BigDecimal("1.001")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());

        // Duplicate registration must be rejected
        registerDuplicate("alice@example.com").andExpect(status().isConflict());

        // Wrong password must be rejected
        loginWrongPassword().andExpect(status().isUnauthorized());
    }

    private String registerAndLogin(String email, String fullName) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest(fullName, email, "Password123!", "Password123!"))))
                .andExpect(status().isOk());

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(email, "Password123!"))))
                .andExpect(status().isOk()).andReturn();

        AuthResponse response = objectMapper.readValue(login.getResponse().getContentAsString(), AuthResponse.class);
        return response.token();
    }

    private String createAccount(String token, String type, BigDecimal initialDeposit) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.AccountCreateRequest(type, initialDeposit))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accountNumber").asText();
    }

    private org.springframework.test.web.servlet.ResultActions deposit(String token, String accountNumber, BigDecimal amount) throws Exception {
        return mockMvc.perform(post("/api/transactions/deposit")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.DepositRequest(accountNumber, amount))));
    }

    private org.springframework.test.web.servlet.ResultActions withdraw(String token, String accountNumber, BigDecimal amount) throws Exception {
        return mockMvc.perform(post("/api/transactions/withdraw")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.WithdrawRequest(accountNumber, amount))));
    }

    private void transfer(String token, String source, String destination, BigDecimal amount) throws Exception {
        mockMvc.perform(post("/api/transactions/transfer")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.TransferRequest(source, destination, amount))))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions getAccount(String token, String accountNumber) throws Exception {
        return mockMvc.perform(get("/api/accounts/" + accountNumber)
                .header("Authorization", "Bearer " + token));
    }

    private org.springframework.test.web.servlet.ResultActions listTransactions(String token) throws Exception {
        return mockMvc.perform(get("/api/transactions")
                .header("Authorization", "Bearer " + token));
    }

    private org.springframework.test.web.servlet.ResultActions registerDuplicate(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest("Alice2", email, "Password123!", "Password123!"))));
    }

    private org.springframework.test.web.servlet.ResultActions loginWrongPassword() throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("alice@example.com", "WrongPassword!"))));
    }

    private void verifyConcurrentWithdrawals(String token, String accountNumber) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> first = executor.submit(() -> performConcurrentWithdrawal(
                    token, accountNumber, ready, start));
            Future<Integer> second = executor.submit(() -> performConcurrentWithdrawal(
                    token, accountNumber, ready, start));

            assertTrue(ready.await(10, TimeUnit.SECONDS), "Both withdrawal requests should be ready");
            start.countDown();
            int firstStatus = first.get(20, TimeUnit.SECONDS);
            int secondStatus = second.get(20, TimeUnit.SECONDS);
            assertTrue((firstStatus == 200 && secondStatus == 400)
                    || (firstStatus == 400 && secondStatus == 200),
                    "Exactly one withdrawal should succeed");
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private int performConcurrentWithdrawal(String token, String accountNumber,
            CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent withdrawal test did not start");
        }
        return withdraw(token, accountNumber, new BigDecimal("400.00"))
                .andReturn().getResponse().getStatus();
    }
}
