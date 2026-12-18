package com.example.usermgmt.config;

import com.example.usermgmt.entity.Role;
import com.example.usermgmt.entity.User;
import com.example.usermgmt.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first SUPER_ADMIN on startup if none exists. */
@Component
public class SuperAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminInitializer.class);

    private final UserRepository repo;
    private final PasswordEncoder encoder;

    @Value("${app.super-admin.username}")
    private String username;
    @Value("${app.super-admin.email}")
    private String email;
    @Value("${app.super-admin.password}")
    private String password;

    public SuperAdminInitializer(UserRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repo.countByRole(Role.SUPER_ADMIN) > 0) {
            return;
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setPassword(encoder.encode(password));
        admin.setRole(Role.SUPER_ADMIN);
        repo.save(admin);
        log.info("Bootstrap SUPER_ADMIN created: username={}", username);
    }
}
