package com.example.leaveflow.leave.dto;

import java.time.LocalDate;

import com.example.leaveflow.leave.LeaveType;

import jakarta.validation.constraints.NotNull;

public record CreateLeaveRequest(
        @NotNull LeaveType type,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate) {
}
