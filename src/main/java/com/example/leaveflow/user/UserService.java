package com.example.leaveflow.user;

import java.util.List;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leaveflow.common.ConflictException;
import com.example.leaveflow.common.NotFoundException;
import com.example.leaveflow.user.dto.CreateUserRequest;
import com.example.leaveflow.user.dto.UpdateUserRequest;
import com.example.leaveflow.user.dto.UserResponse;

@Service
@Transactional
public class UserService {

    private static final int DEFAULT_ANNUAL_ALLOWANCE = 20;
    private static final int DEFAULT_SICK_ALLOWANCE = 10;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(CreateUserRequest request) {
        if (users.existsByEmail(request.email())) {
            throw new ConflictException("Email already in use: " + request.email());
        }
        User user = new User(
                request.name(),
                request.email(),
                passwordEncoder.encode(request.password()),
                request.role(),
                manager(request.managerId()),
                allowance(request.annualAllowance(), DEFAULT_ANNUAL_ALLOWANCE),
                allowance(request.sickAllowance(), DEFAULT_SICK_ALLOWANCE));
        return UserResponse.from(users.save(user));
    }

    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = require(id);
        if (request.name() != null) {
            user.setName(request.name());
        }
        if (request.email() != null && !request.email().equals(user.getEmail())) {
            if (users.existsByEmail(request.email())) {
                throw new ConflictException("Email already in use: " + request.email());
            }
            user.setEmail(request.email());
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.managerId() != null) {
            user.setManager(manager(request.managerId()));
        }
        if (request.annualAllowance() != null) {
            user.setAnnualAllowance(request.annualAllowance());
        }
        if (request.sickAllowance() != null) {
            user.setSickAllowance(request.sickAllowance());
        }
        if (request.active() != null) {
            user.setActive(request.active());
        }
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return users.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(Long id) {
        return UserResponse.from(require(id));
    }

    @Transactional(readOnly = true)
    public User require(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser authenticate(String email, String password) {
        User user = users.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        if (!user.isActive()) {
            throw new DisabledException("Account is disabled");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole(), UserResponse.from(user));
    }

    private User manager(Long managerId) {
        return managerId == null ? null : require(managerId);
    }

    private static int allowance(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    public record AuthenticatedUser(Long id, String email, Role role, UserResponse profile) {
    }
}
