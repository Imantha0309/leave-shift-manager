package com.example.leaveflow.leave.dto;

import java.time.LocalDate;

import com.example.leaveflow.leave.Holiday;

public record HolidayResponse(Long id, LocalDate date, String name) {

    public static HolidayResponse from(Holiday holiday) {
        return new HolidayResponse(holiday.getId(), holiday.getDate(), holiday.getName());
    }
}
