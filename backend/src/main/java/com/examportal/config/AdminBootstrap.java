package com.examportal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.user.User;
import com.examportal.user.UserRepository;
import com.examportal.user.UserRole;

/** Creates the first admin account from configuration; there is no endpoint that can create one. */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties.Admin admin;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder, AppProperties properties) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.admin = properties.admin();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(UserRole.ADMIN)) {
            return;
        }
        users.save(new User(admin.email().toLowerCase(), passwordEncoder.encode(admin.password()),
                admin.firstName(), admin.lastName(), UserRole.ADMIN));
        log.info("Created initial admin account {}", admin.email());
    }
}
