package com.example.leaveflow.shift.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.example.leaveflow.shift.Shift;

public record ShiftResponse(
        Long id,
        Long ownerId,
        String ownerName,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime) {

    public static ShiftResponse from(Shift shift) {
        return new ShiftResponse(
                shift.getId(),
                shift.getOwner().getId(),
                shift.getOwner().getName(),
                shift.getDate(),
                shift.getStartTime(),
                shift.getEndTime());
    }
}
