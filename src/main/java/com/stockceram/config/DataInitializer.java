package com.stockceram.config;

import com.stockceram.entity.User;
import com.stockceram.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds initial admin user on first startup.
 * Only runs if no users exist.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            log.info("Initializing default users...");
            createDefaultUsers();
        } else {
            log.info("Users already exist, skipping initialization.");
        }
    }

    private void createDefaultUsers() {
        // Default Admin
        User admin = User.builder()
                .username("admin")
                .password(passwordEncoder.encode("Admin@2024"))
                .fullName("Administrateur Système")
                .email("admin@stockceram.ma")
                .phone("+212 600-000-001")
                .role(User.Role.ADMIN)
                .enabled(true)
                .build();

        userRepository.save(admin);
        log.info("✅ Admin user created: username='admin', password='Admin@2024'");

        // Default Cashier
        User cashier = User.builder()
                .username("caissier")
                .password(passwordEncoder.encode("Caissier@2024"))
                .fullName("Caissier Principal")
                .email("caissier@stockceram.ma")
                .phone("+212 600-000-002")
                .role(User.Role.CASHIER)
                .enabled(true)
                .build();

        userRepository.save(cashier);
        log.info("✅ Cashier user created: username='caissier', password='Caissier@2024'");
        log.warn("⚠ IMPORTANT: Please change default passwords immediately after first login!");
    }
}
