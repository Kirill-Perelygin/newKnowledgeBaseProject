package org.example.knowledgebase.config;

import org.example.knowledgebase.model.Role;
import org.example.knowledgebase.model.User;
import org.example.knowledgebase.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
public class DataInitializer {
    @Bean
    @Order(0)
    public CommandLineRunner initUsers(UserRepository userRepository, PasswordEncoder encoder) {
        return args -> {
            ensureUser(userRepository, encoder, "admin", "admin", "admin", Set.of(Role.ADMIN));
            ensureUser(userRepository, encoder, "user", "user", "user", Set.of(Role.USER));
        };
    }

    private void ensureUser(
            UserRepository userRepository,
            PasswordEncoder encoder,
            String userId,
            String username,
            String rawPassword,
            Set<Role> roles) {
        if (userRepository.findByUsername(username).isPresent()) {
            return;
        }
        userRepository.save(new User(userId, username, encoder.encode(rawPassword), roles));
    }
}


