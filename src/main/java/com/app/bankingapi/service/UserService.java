package com.app.bankingapi.service;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.dto.UserProfileResponse;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.EntityNotFoundException;
import com.app.bankingapi.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new EntityNotFoundException("No authenticated user");
        }
        Object principal = authentication.getPrincipal();
        String email = principal instanceof UserDetails details ? details.getUsername() : principal.toString();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        return new UserProfileResponse(user.getId(), user.getFullName(), user.getEmail());
    }
}
