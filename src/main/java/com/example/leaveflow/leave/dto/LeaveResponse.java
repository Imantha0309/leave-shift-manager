package com.example.leaveflow.leave.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.example.leaveflow.leave.LeaveRequest;
import com.example.leaveflow.leave.LeaveStatus;
import com.example.leaveflow.leave.LeaveType;

public record LeaveResponse(
        Long id,
        Long employeeId,
        String employeeName,
        LeaveType type,
        LocalDate startDate,
        LocalDate endDate,
        int workingDays,
        LeaveStatus status,
        String decisionComment,
        String decidedByName,
        Instant createdAt) {

    public static LeaveResponse from(LeaveRequest request) {
        return new LeaveResponse(
                request.getId(),
                request.getUser().getId(),
                request.getUser().getName(),
                request.getType(),
                request.getStartDate(),
                request.getEndDate(),
                request.getWorkingDays(),
                request.getStatus(),
                request.getDecisionComment(),
                request.getDecidedBy() == null ? null : request.getDecidedBy().getName(),
                request.getCreatedAt());
    }
}
