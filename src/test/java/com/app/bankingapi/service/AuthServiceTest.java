package com.app.bankingapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatcher;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.app.bankingapi.dto.AuthFlowResponse;
import com.app.bankingapi.dto.LoginRequest;
import com.app.bankingapi.dto.RegisterRequest;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EmailAlreadyExistsException;
import com.app.bankingapi.exception.InvalidCredentialsException;
import com.app.bankingapi.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private MfaService mfaService;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_shouldHashPasswordAndStartMfaEnrollment() {
        when(mfaService.startAuthentication(any())).thenReturn(new AuthFlowResponse("MFA_SETUP_REQUIRED", "challenge"));
        when(passwordEncoder.encode(any())).thenReturn("encoded-password");
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });

        AuthFlowResponse response = authService.register(
                new RegisterRequest("Alice", "alice@example.com", "password123", "password123"));

        assertNotNull(response);
        assertEquals("MFA_SETUP_REQUIRED", response.status());
        assertEquals("challenge", response.challengeId());
        verify(userRepository).save(argThat((ArgumentMatcher<User>) u -> "USER".equals(u.getRole())
                && "encoded-password".equals(u.getPassword()) && "Alice".equals(u.getFullName())));
    }

    @Test
    void register_shouldRejectDuplicateEmail() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> authService.register(new RegisterRequest("Alice", "alice@example.com", "password123", "password123")));
    }

    @Test
    void register_shouldRejectMismatchedPasswords() {
        assertThrows(IllegalArgumentException.class,
                () -> authService.register(new RegisterRequest("Alice", "alice@example.com", "password123", "different")));
    }

    @Test
    void login_shouldStartMfaChallengeWhenCredentialsAreValid() {
        when(mfaService.startAuthentication(any())).thenReturn(new AuthFlowResponse("MFA_REQUIRED", "challenge"));
        User user = new User();
        user.setId(1L);
        user.setEmail("alice@example.com");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken("alice@example.com", null));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(java.util.Optional.of(user));

        AuthFlowResponse response = authService.login(new LoginRequest("alice@example.com", "password123"));

        assertEquals("MFA_REQUIRED", response.status());
        assertEquals("challenge", response.challengeId());
    }

    @Test
    void login_shouldRejectInvalidCredentials() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("alice@example.com", "wrong")));
    }
}
