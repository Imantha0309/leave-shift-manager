package com.example.leaveflow.user.dto;

import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;

public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        Long managerId,
        String managerName,
        int annualAllowance,
        int sickAllowance,
        boolean active) {

    public static UserResponse from(User user) {
        User manager = user.getManager();
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                manager == null ? null : manager.getId(),
                manager == null ? null : manager.getName(),
                user.getAnnualAllowance(),
                user.getSickAllowance(),
                user.isActive());
    }
}
