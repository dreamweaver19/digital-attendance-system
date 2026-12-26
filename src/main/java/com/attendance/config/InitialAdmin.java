package com.attendance.config;

import com.attendance.model.Role;
import com.attendance.model.User;
import com.attendance.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration
public class InitialAdmin {
    // Explicit operator configuration only. Never promote or reset an existing account.
    @Bean
    ApplicationRunner provisionAdmin(UserRepository users, PasswordEncoder encoder,
            @Value("${INITIAL_ADMIN_EMAIL:}") String configuredEmail,
            @Value("${INITIAL_ADMIN_PASSWORD:}") String password) {
        return args -> {
            String email = configuredEmail.trim().toLowerCase(Locale.ROOT);
            if (email.isBlank() || password.length() < 16 || users.existsByRoleAndEnabledTrue(Role.ADMIN)
                    || users.existsByEmail(email)) return;
            User owner = new User();
            owner.setEmail(email);
            owner.setName("AttendIQ Admin");
            owner.setRole(Role.ADMIN);
            owner.setPassword(encoder.encode(password));
            users.save(owner);
        };
    }
}
