package com.grapheditor.config;

import com.grapheditor.user.Role;
import com.grapheditor.user.UserRepository;
import com.grapheditor.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserRepository users;
    private final UserService userService;
    private final String username;
    private final String password;

    public AdminInitializer(UserRepository users,
                            UserService userService,
                            @Value("${app.admin.username}") String username,
                            @Value("${app.admin.password}") String password) {
        this.users = users;
        this.userService = userService;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("ADMIN_USERNAME and ADMIN_PASSWORD must not be blank");
        }
        if (users.existsByUsername(username)) {
            return;
        }
        userService.create(username, password, Role.ADMIN);
        if ("changeme".equals(password)) {
            log.warn("Created initial admin '{}'. The password is still the default; set ADMIN_PASSWORD before a shared deployment.", username);
        } else {
            log.info("Created initial admin '{}'.", username);
        }
    }
}
