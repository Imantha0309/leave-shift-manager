package com.example.leaveflow.leave.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateHolidayRequest(@NotNull LocalDate date, @NotBlank String name) {
}
