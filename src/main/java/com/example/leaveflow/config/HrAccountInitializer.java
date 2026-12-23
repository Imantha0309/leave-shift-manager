package com.example.leaveflow.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

@Component
public class HrAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(HrAccountInitializer.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public HrAccountInitializer(UserRepository users, PasswordEncoder passwordEncoder,
                                @Value("${app.hr.email:}") String email,
                                @Value("${app.hr.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank() || users.existsByEmail(email)) {
            return;
        }
        users.save(new User("HR", email, passwordEncoder.encode(password), Role.HR, null, 20, 10));
        log.info("Created the first HR account for {}", email);
    }
}
