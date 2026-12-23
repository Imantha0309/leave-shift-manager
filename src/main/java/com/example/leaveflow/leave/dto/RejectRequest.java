package com.example.leaveflow.leave.dto;

import jakarta.validation.constraints.NotBlank;

public record RejectRequest(@NotBlank String comment) {
}
