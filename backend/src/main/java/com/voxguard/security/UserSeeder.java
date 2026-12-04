package com.voxguard.security;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class UserSeeder implements CommandLineRunner {

    private final VoxGuardUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserSeeder(VoxGuardUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedIfAbsent("admin", "Admin@VoxGuard2026!", "Elena Vance (Platform Admin)", Role.ADMIN);
        seedIfAbsent("analyst", "Analyst@VoxGuard2026!", "Marcus Chen (Safety Analyst)", Role.ANALYST);
        seedIfAbsent("viewer", "Viewer@VoxGuard2026!", "Priya Nair (Compliance Viewer)", Role.VIEWER);
    }

    private void seedIfAbsent(String username, String rawPassword, String displayName, Role role) {
        if (userRepository.findByUsername(username).isEmpty()) {
            VoxGuardUser user = new VoxGuardUser();
            user.setUsername(username);
            user.setPasswordHash(passwordEncoder.encode(rawPassword));
            user.setDisplayName(displayName);
            user.setRole(role);
            user.setEnabled(true);
            userRepository.save(user);
        }
    }
}
