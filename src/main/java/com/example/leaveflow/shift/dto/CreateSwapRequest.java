package com.example.leaveflow.shift.dto;

import jakarta.validation.constraints.NotNull;

public record CreateSwapRequest(@NotNull Long requesterShiftId, @NotNull Long colleagueShiftId) {
}
