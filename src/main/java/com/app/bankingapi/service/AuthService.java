package com.app.bankingapi.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.config.JwtUtil;
import com.app.bankingapi.dto.AuthResponse;
import com.app.bankingapi.dto.LoginRequest;
import com.app.bankingapi.dto.RegisterRequest;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EmailAlreadyExistsException;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.exception.InvalidCredentialsException;
import com.app.bankingapi.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository, AuthenticationManager authenticationManager,
            PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException("Email already registered: " + request.email());
        }
        if (!request.password().equals(request.confirmPassword())) {
            throw new IllegalArgumentException("Password and confirmation do not match");
        }
        User user = new User();
        user.setFullName(request.fullName());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("USER");
        user = userRepository.save(user);
        return tokenResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        } catch (AuthenticationException ex) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + request.email()));
        return tokenResponse(user);
    }

    private AuthResponse tokenResponse(User user) {
        UserDetails userDetails = new com.app.bankingapi.config.UserDetailsImpl(user);
        return new AuthResponse(jwtUtil.generateToken(userDetails), "Bearer", user.getId(), user.getEmail());
    }
}
