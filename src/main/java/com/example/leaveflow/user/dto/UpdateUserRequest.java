package com.example.leaveflow.user.dto;

import com.example.leaveflow.user.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        String name,
        @Email String email,
        Role role,
        Long managerId,
        Integer annualAllowance,
        Integer sickAllowance,
        Boolean active,
        @Size(min = 8) String password) {
}
