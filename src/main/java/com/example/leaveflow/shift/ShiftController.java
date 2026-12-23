package com.example.leaveflow.shift;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.leaveflow.auth.UserPrincipal;
import com.example.leaveflow.shift.dto.CreateShiftRequest;
import com.example.leaveflow.shift.dto.ShiftResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/shifts")
public class ShiftController {

    private final ShiftService shiftService;

    public ShiftController(ShiftService shiftService) {
        this.shiftService = shiftService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse create(@AuthenticationPrincipal UserPrincipal principal,
                                @Valid @RequestBody CreateShiftRequest request) {
        return shiftService.create(principal.id(), request);
    }

    @GetMapping("/mine")
    public List<ShiftResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return shiftService.mine(principal.id());
    }

    @GetMapping("/team")
    public List<ShiftResponse> team(@AuthenticationPrincipal UserPrincipal principal) {
        return shiftService.team(principal.id());
    }
}
