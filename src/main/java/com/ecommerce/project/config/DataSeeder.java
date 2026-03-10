package com.ecommerce.project.config;

import com.ecommerce.project.model.User;
import com.ecommerce.project.repositories.UserRepository;
import com.ecommerce.project.security.Role;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Seeds admin and user in the database on first run (passwords from env/config).
 * After this, all users (including these) are loaded from DB by DbUserDetailsService.
 */
@Configuration
public class DataSeeder {

    @Bean
    public ApplicationRunner seedUsersIfEmpty(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Environment environment) {
        return args -> {
            if (userRepository.count() > 0) return;

            String adminPassword = getEnvOrProperty(environment, "APP_ADMIN_PASSWORD", "app.admin.password", "admin123");
            String userPassword = getEnvOrProperty(environment, "APP_USER_PASSWORD", "app.user.password", "user123");

            User admin = new User();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN.name());
            userRepository.save(admin);

            User user = new User();
            user.setUsername("user");
            user.setPassword(passwordEncoder.encode(userPassword));
            user.setRole(Role.USER.name());
            userRepository.save(user);
        };
    }

    private String getEnvOrProperty(Environment env, String envKey, String propKey, String defaultVal) {
        String v = System.getenv(envKey);
        if (v != null && !v.isBlank()) return v;
        if (env != null) {
            v = env.getProperty(propKey);
            if (v != null && !v.isBlank()) return v;
        }
        return defaultVal;
    }
}
