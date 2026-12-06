package com.app.bankingapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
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

import com.app.bankingapi.dto.RegisterRequest;
import com.app.bankingapi.dto.LoginRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;

@SpringBootTest
@AutoConfigureMockMvc
class BankingApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void swaggerDocumentsNewRoutesAndAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/transactions/{referenceId}'].get.summary")
                        .value("Get a transaction by reference ID"))
                .andExpect(jsonPath("$.paths['/api/users/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/admin/accounts/{accountNumber}/freeze'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/mfa/re-enrollment'].post.security[0].bearerAuth").exists());
    }

    @Test
    void recoveryCodeIsSingleUseAndRequiresMfaEnrollmentAgain() throws Exception {
        String email = "recovery@example.com";
        MvcResult registration = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest(
                        "Recovery User", email, "Password123!", "Password123!"))))
                .andExpect(status().isOk()).andReturn();
        String enrollmentChallenge = objectMapper.readTree(registration.getResponse().getContentAsString())
                .get("challengeId").asText();
        String initialSecret = getEnrollmentSecret(enrollmentChallenge);
        MvcResult enrollment = mockMvc.perform(post("/api/auth/mfa/enrollment/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new com.app.bankingapi.dto.MfaCodeRequest(
                        enrollmentChallenge, generateTotp(initialSecret, Instant.now().getEpochSecond() / 30 - 1)))))
                .andExpect(status().isOk()).andReturn();
        String recoveryCode = objectMapper.readTree(enrollment.getResponse().getContentAsString())
                .get("recoveryCodes").get(0).asText();

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(email, "Password123!"))))
                .andExpect(status().isOk()).andReturn();
        String loginChallenge = objectMapper.readTree(login.getResponse().getContentAsString())
                .get("challengeId").asText();
        MvcResult recovery = mockMvc.perform(post("/api/auth/mfa/recovery/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new com.app.bankingapi.dto.MfaRecoveryRequest(
                        loginChallenge, recoveryCode))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("MFA_SETUP_REQUIRED"))
                .andReturn();
        String replacementChallenge = objectMapper.readTree(recovery.getResponse().getContentAsString())
                .get("challengeId").asText();
        String replacementSecret = getEnrollmentSecret(replacementChallenge);
        mockMvc.perform(post("/api/auth/mfa/enrollment/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new com.app.bankingapi.dto.MfaCodeRequest(
                        replacementChallenge,
                        generateTotp(replacementSecret, Instant.now().getEpochSecond() / 30 - 1)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());

        MvcResult secondLogin = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(email, "Password123!"))))
                .andExpect(status().isOk()).andReturn();
        String secondChallenge = objectMapper.readTree(secondLogin.getResponse().getContentAsString())
                .get("challengeId").asText();
        mockMvc.perform(post("/api/auth/mfa/recovery/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new com.app.bankingapi.dto.MfaRecoveryRequest(
                        secondChallenge, recoveryCode))))
                .andExpect(status().isUnauthorized());
    }

    private String getEnrollmentSecret(String challengeId) throws Exception {
        MvcResult response = mockMvc.perform(post("/api/auth/mfa/enrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.MfaEnrollmentRequest(challengeId))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(response.getResponse().getContentAsString()).get("manualEntryKey").asText();
    }

    @Test
    void fullBankingFlow() throws Exception {
        String aliceToken = registerAndLogin("alice@example.com", "Alice");
        String bobToken = registerAndLogin("bob@example.com", "Bob");

        String aliceAccount = createAccount(aliceToken, "SAVINGS", new BigDecimal("0.00"));
        String bobAccount = createAccount(bobToken, "CHECKING", new BigDecimal("0.00"));

        deposit(aliceToken, aliceAccount, new BigDecimal("1000.00")).andExpect(status().isOk());

        String transferReference = transfer(aliceToken, aliceAccount, bobAccount, new BigDecimal("500.00"));
        mockMvc.perform(get("/api/transactions/" + transferReference)
                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.referenceId").value(transferReference));
        mockMvc.perform(get("/api/transactions/" + transferReference)
                .header("Authorization", "Bearer " + bobToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("alice@example.com"));

        getAccount(aliceToken, aliceAccount)
                .andExpect(jsonPath("$.balance").value(500.00));
        getAccount(bobToken, bobAccount)
                .andExpect(jsonPath("$.balance").value(500.00));

        listTransactions(aliceToken).andExpect(status().isOk()).andExpect(jsonPath("$.content").isNotEmpty());
        mockMvc.perform(get("/api/transactions?page=0&size=10&sort=string")
                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isNotEmpty());
        Long transactionId = jdbcTemplate.queryForObject(
                "select id from transactions order by id fetch first row only", Long.class);
        assertThrows(DataAccessException.class,
                () -> jdbcTemplate.update("update transactions set amount = amount where id = ?", transactionId));
        assertThrows(DataAccessException.class,
                () -> jdbcTemplate.update("delete from transactions where id = ?", transactionId));

        // Cross-user access must be denied
        getAccount(aliceToken, bobAccount).andExpect(status().isNotFound());

        mockMvc.perform(post("/api/admin/accounts/" + bobAccount + "/freeze")
                .header("Authorization", "Bearer " + bobToken)).andExpect(status().isForbidden());
        jdbcTemplate.update("update users set role = 'ADMIN' where email = ?", "alice@example.com");
        mockMvc.perform(post("/api/admin/accounts/" + bobAccount + "/freeze")
                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FROZEN"));
        mockMvc.perform(get("/api/admin/accounts/" + bobAccount + "/status-history")
                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].action").value("ADMIN_FROZE"));
        mockMvc.perform(post("/api/admin/accounts/" + bobAccount + "/unfreeze")
                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));

        String emptyAccount = createAccount(aliceToken, "SAVINGS", BigDecimal.ZERO);
        mockMvc.perform(post("/api/accounts/" + emptyAccount + "/close")
                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
        deposit(aliceToken, emptyAccount, BigDecimal.ONE).andExpect(status().isBadRequest());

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
        MvcResult registration = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest(fullName, email, "Password123!", "Password123!"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("MFA_SETUP_REQUIRED"))
                .andReturn();
        String setupChallenge = objectMapper.readTree(registration.getResponse().getContentAsString())
                .get("challengeId").asText();
        MvcResult enrollment = mockMvc.perform(post("/api/auth/mfa/enrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.MfaEnrollmentRequest(setupChallenge))))
                .andExpect(status().isOk()).andReturn();
        String secret = objectMapper.readTree(enrollment.getResponse().getContentAsString())
                .get("manualEntryKey").asText();
        String setupCode = generateTotp(secret, Instant.now().getEpochSecond() / 30 - 1);
        mockMvc.perform(post("/api/auth/mfa/enrollment/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.MfaCodeRequest(setupChallenge, setupCode))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recoveryCodes.length()").value(10));

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(email, "Password123!"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("MFA_REQUIRED")).andReturn();
        String loginChallenge = objectMapper.readTree(login.getResponse().getContentAsString())
                .get("challengeId").asText();
        String loginCode = generateTotp(secret, Instant.now().getEpochSecond() / 30);
        MvcResult verified = mockMvc.perform(post("/api/auth/mfa/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.MfaCodeRequest(loginChallenge, loginCode))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(verified.getResponse().getContentAsString()).get("token").asText();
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

    private String transfer(String token, String source, String destination, BigDecimal amount) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/transactions/transfer")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new com.app.bankingapi.dto.TransferRequest(source, destination, amount))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("referenceId").asText();
    }

    private String generateTotp(String secret, long step) throws Exception {
        CodeGenerator generator = new DefaultCodeGenerator(HashingAlgorithm.SHA1, 6);
        return generator.generate(secret, step);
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
