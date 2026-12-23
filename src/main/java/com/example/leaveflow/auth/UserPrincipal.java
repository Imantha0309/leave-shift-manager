package com.example.leaveflow.auth;

import com.example.leaveflow.user.Role;

public record UserPrincipal(Long id, String email, Role role) {
}
