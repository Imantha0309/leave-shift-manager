package com.example.leaveflow.auth;

import com.example.leaveflow.user.dto.UserResponse;

public record LoginResponse(String token, long expiresInMinutes, UserResponse user) {
}
