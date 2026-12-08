package com.regreport.txn.config;

import com.regreport.txn.domain.*;
import com.regreport.txn.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap-admin.username:}") String username,
                          @Value("${app.bootstrap-admin.password:}") String password) {
        this.users = users; this.passwordEncoder = passwordEncoder; this.username = username; this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() && password.isBlank()) return;
        if (username.isBlank() || password.isBlank()) throw new IllegalStateException("Both bootstrap admin username and password must be configured");
        if (password.length() < 14) throw new IllegalStateException("Bootstrap admin password must contain at least 14 characters");
        if (!users.existsByUsername(username)) users.save(new AppUser(username, passwordEncoder.encode(password), Role.ADMIN));
    }
}
