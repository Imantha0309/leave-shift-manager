package com.example.leaveflow.shift.dto;

import java.time.Instant;

import com.example.leaveflow.shift.ShiftSwap;
import com.example.leaveflow.shift.SwapStatus;

public record SwapResponse(
        Long id,
        String requesterName,
        String colleagueName,
        ShiftResponse requesterShift,
        ShiftResponse colleagueShift,
        SwapStatus status,
        String decisionComment,
        String decidedByName,
        Instant createdAt) {

    public static SwapResponse from(ShiftSwap swap) {
        return new SwapResponse(
                swap.getId(),
                swap.getRequester().getName(),
                swap.getColleague().getName(),
                ShiftResponse.from(swap.getRequesterShift()),
                ShiftResponse.from(swap.getColleagueShift()),
                swap.getStatus(),
                swap.getDecisionComment(),
                swap.getDecidedBy() == null ? null : swap.getDecidedBy().getName(),
                swap.getCreatedAt());
    }
}
