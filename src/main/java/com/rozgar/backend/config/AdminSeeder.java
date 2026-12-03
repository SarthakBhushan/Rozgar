package com.rozgar.backend.config;

import com.rozgar.backend.auth.entity.User;
import com.rozgar.backend.auth.repository.UserRepository;
import com.rozgar.backend.common.enums.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates exactly one admin account on startup, from env vars, if no admin
 * exists yet. There is deliberately no public "become an admin" endpoint —
 * that would be a privilege-escalation bug waiting to happen.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${rozgar.admin.email:}")
    private String adminEmail;

    @Value("${rozgar.admin.password:}")
    private String adminPassword;

    @Value("${rozgar.admin.name:Admin}")
    private String adminName;

    @Override
    public void run(String... args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return; // already have one — never overwrite silently
        }

        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.warn("No ADMIN user exists and ADMIN_EMAIL/ADMIN_PASSWORD are not set — " +
                    "skipping admin seed. Set both env vars and restart to create one.");
            return;
        }

        User admin = User.builder()
                .name(adminName)
                .email(adminEmail)
                .password(passwordEncoder.encode(adminPassword))
                .role(Role.ADMIN)
                .emailVerified(true)
                .build();

        userRepository.save(admin);
        log.info("Seeded initial admin account for {}", adminEmail);
    }
}