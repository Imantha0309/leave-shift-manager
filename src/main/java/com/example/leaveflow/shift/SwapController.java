package com.example.leaveflow.shift;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.leaveflow.auth.UserPrincipal;
import com.example.leaveflow.leave.dto.RejectRequest;
import com.example.leaveflow.shift.dto.CreateSwapRequest;
import com.example.leaveflow.shift.dto.SwapResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/shifts/swaps")
public class SwapController {

    private final SwapService swapService;

    public SwapController(SwapService swapService) {
        this.swapService = swapService;
    }

    @PostMapping
    public SwapResponse create(@AuthenticationPrincipal UserPrincipal principal,
                               @Valid @RequestBody CreateSwapRequest request) {
        return swapService.create(principal.id(), request);
    }

    @GetMapping("/mine")
    public List<SwapResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return swapService.mine(principal.id());
    }

    @PostMapping("/{id}/accept")
    public SwapResponse accept(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return swapService.accept(principal.id(), id);
    }

    @PostMapping("/{id}/decline")
    public SwapResponse decline(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return swapService.decline(principal.id(), id);
    }

    @PostMapping("/{id}/cancel")
    public SwapResponse cancel(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return swapService.cancel(principal.id(), id);
    }

    @GetMapping("/approvals")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public List<SwapResponse> approvals(@AuthenticationPrincipal UserPrincipal principal) {
        return swapService.approvals(principal);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public SwapResponse approve(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return swapService.approve(principal.id(), id);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public SwapResponse reject(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id,
                               @Valid @RequestBody RejectRequest request) {
        return swapService.reject(principal.id(), id, request.comment());
    }
}
