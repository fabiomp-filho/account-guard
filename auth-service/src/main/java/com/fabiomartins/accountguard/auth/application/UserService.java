package com.fabiomartins.accountguard.auth.application;

import com.fabiomartins.accountguard.auth.application.exception.UserNotFoundException;
import com.fabiomartins.accountguard.auth.domain.User;
import com.fabiomartins.accountguard.auth.infrastructure.persistence.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Registers the account, or does nothing if the email is taken. Both cases look the
     * same to the caller (same response, password always hashed for similar timing),
     * so registration cannot be used to find out which emails have an account.
     */
    @Transactional
    public void register(RegisterCommand command) {
        String email = User.normalizeEmail(command.email());
        String passwordHash = passwordEncoder.encode(command.password());
        if (userRepository.existsByEmail(email)) {
            log.info("Registration ignored: email already in use");
            return;
        }
        try {
            userRepository.saveAndFlush(User.register(email, passwordHash, command.displayName()));
        } catch (DataIntegrityViolationException concurrentRegistration) {
            log.info("Registration ignored: email registered concurrently");
        }
    }

    @Transactional(readOnly = true)
    public User getById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }
}
