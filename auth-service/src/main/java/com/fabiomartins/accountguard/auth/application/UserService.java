package com.fabiomartins.accountguard.auth.application;

import com.fabiomartins.accountguard.auth.application.exception.EmailAlreadyRegisteredException;
import com.fabiomartins.accountguard.auth.application.exception.UserNotFoundException;
import com.fabiomartins.accountguard.auth.domain.User;
import com.fabiomartins.accountguard.auth.infrastructure.persistence.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(RegisterCommand command) {
        String email = User.normalizeEmail(command.email());
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        User user = User.register(email, passwordEncoder.encode(command.password()), command.displayName());
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException concurrentRegistration) {
            throw new EmailAlreadyRegisteredException(email);
        }
    }

    @Transactional(readOnly = true)
    public User getById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }
}
