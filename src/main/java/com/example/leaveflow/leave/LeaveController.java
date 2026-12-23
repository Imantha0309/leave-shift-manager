package com.example.leaveflow.leave;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.leaveflow.auth.UserPrincipal;
import com.example.leaveflow.leave.dto.BalanceResponse;
import com.example.leaveflow.leave.dto.CreateLeaveRequest;
import com.example.leaveflow.leave.dto.LeaveResponse;
import com.example.leaveflow.leave.dto.RejectRequest;
import com.example.leaveflow.leave.dto.WorkingDaysResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/leave")
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping("/preview")
    public WorkingDaysResponse preview(@RequestParam LocalDate startDate, @RequestParam LocalDate endDate) {
        return new WorkingDaysResponse(leaveService.previewWorkingDays(startDate, endDate));
    }

    @PostMapping
    public LeaveResponse create(@AuthenticationPrincipal UserPrincipal principal,
                                @Valid @RequestBody CreateLeaveRequest request) {
        return leaveService.create(principal.id(), request);
    }

    @GetMapping("/mine")
    public List<LeaveResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return leaveService.mine(principal.id());
    }

    @PostMapping("/{id}/cancel")
    public LeaveResponse cancel(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return leaveService.cancel(principal.id(), id);
    }

    @GetMapping("/balances")
    public List<BalanceResponse> balances(@AuthenticationPrincipal UserPrincipal principal,
                                          @RequestParam(required = false) Integer year) {
        return leaveService.balances(principal.id(), year);
    }

    @GetMapping("/approvals")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public List<LeaveResponse> approvals(@AuthenticationPrincipal UserPrincipal principal) {
        return leaveService.approvals(principal);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public LeaveResponse approve(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return leaveService.approve(principal.id(), id);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public LeaveResponse reject(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id,
                                @Valid @RequestBody RejectRequest request) {
        return leaveService.reject(principal.id(), id, request.comment());
    }
}
