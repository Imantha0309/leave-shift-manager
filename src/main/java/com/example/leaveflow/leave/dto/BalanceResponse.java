package com.example.leaveflow.leave.dto;

import com.example.leaveflow.leave.LeaveType;

public record BalanceResponse(
        LeaveType type,
        Integer allowance,
        int approved,
        int pending,
        Integer available) {
}
