package com.example.leaveflow.shift;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leaveflow.auth.UserPrincipal;
import com.example.leaveflow.common.BusinessRuleException;
import com.example.leaveflow.common.NotFoundException;
import com.example.leaveflow.leave.LeaveRequestRepository;
import com.example.leaveflow.notification.MailEvent;
import com.example.leaveflow.shift.dto.CreateSwapRequest;
import com.example.leaveflow.shift.dto.SwapResponse;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

@Service
public class SwapService {

    private static final List<SwapStatus> OPEN_STATUSES = List.of(SwapStatus.AWAITING_COLLEAGUE, SwapStatus.PENDING);

    private final ShiftSwapRepository swaps;
    private final ShiftRepository shifts;
    private final LeaveRequestRepository leaveRequests;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public SwapService(ShiftSwapRepository swaps, ShiftRepository shifts,
                       LeaveRequestRepository leaveRequests, UserRepository users,
                       ApplicationEventPublisher events) {
        this.swaps = swaps;
        this.shifts = shifts;
        this.leaveRequests = leaveRequests;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public SwapResponse create(Long requesterId, CreateSwapRequest request) {
        User requester = requireUser(requesterId);
        Shift requesterShift = requireShift(request.requesterShiftId());
        Shift colleagueShift = requireShift(request.colleagueShiftId());
        if (!requesterShift.getOwner().getId().equals(requesterId)) {
            throw new AccessDeniedException("You can only offer your own shift");
        }
        if (colleagueShift.getOwner().getId().equals(requesterId)) {
            throw new BusinessRuleException("Choose a colleague's shift");
        }
        User colleague = colleagueShift.getOwner();
        if (swaps.isShiftInOpenSwap(requesterShift.getId(), OPEN_STATUSES)
                || swaps.isShiftInOpenSwap(colleagueShift.getId(), OPEN_STATUSES)) {
            throw new BusinessRuleException("A shift can be in only one open swap");
        }
        validate(requester, colleague, requesterShift, colleagueShift);
        ShiftSwap swap = swaps.save(new ShiftSwap(requester, colleague, requesterShift, colleagueShift));
        events.publishEvent(new MailEvent(
                colleague.getEmail(),
                "Shift swap proposed",
                requester.getName() + " offers their shift on " + requesterShift.getDate()
                        + " for your shift on " + colleagueShift.getDate() + "."));
        return SwapResponse.from(swap);
    }

    @Transactional
    public SwapResponse accept(Long actorId, Long swapId) {
        ShiftSwap swap = require(swapId);
        if (!swap.getColleague().getId().equals(actorId)) {
            throw new AccessDeniedException("Only the colleague can answer this swap");
        }
        if (swap.getStatus() != SwapStatus.AWAITING_COLLEAGUE) {
            throw new BusinessRuleException("This swap is not waiting for the colleague");
        }
        swap.toPending();
        User manager = swap.getRequester().getManager();
        if (manager != null) {
            events.publishEvent(new MailEvent(
                    manager.getEmail(),
                    "Shift swap waiting for approval",
                    swap.getRequester().getName() + " and " + swap.getColleague().getName()
                            + " agreed on a shift swap. Please approve or reject it."));
        }
        return SwapResponse.from(swap);
    }

    @Transactional
    public SwapResponse decline(Long actorId, Long swapId) {
        ShiftSwap swap = require(swapId);
        if (!swap.getColleague().getId().equals(actorId)) {
            throw new AccessDeniedException("Only the colleague can answer this swap");
        }
        if (swap.getStatus() != SwapStatus.AWAITING_COLLEAGUE) {
            throw new BusinessRuleException("This swap is not waiting for the colleague");
        }
        swap.decline();
        return SwapResponse.from(swap);
    }

    @Transactional
    public SwapResponse approve(Long actorId, Long swapId) {
        return decide(actorId, swapId, SwapStatus.APPROVED, null);
    }

    @Transactional
    public SwapResponse reject(Long actorId, Long swapId, String comment) {
        return decide(actorId, swapId, SwapStatus.REJECTED, comment);
    }

    @Transactional
    public SwapResponse cancel(Long actorId, Long swapId) {
        ShiftSwap swap = require(swapId);
        if (!swap.getRequester().getId().equals(actorId)) {
            throw new AccessDeniedException("Only the requester can cancel this swap");
        }
        if (!OPEN_STATUSES.contains(swap.getStatus())) {
            throw new BusinessRuleException("This swap is no longer open");
        }
        swap.cancel();
        return SwapResponse.from(swap);
    }

    @Transactional(readOnly = true)
    public List<SwapResponse> mine(Long userId) {
        return swaps.findByRequesterIdOrColleagueIdOrderByCreatedAtDesc(userId, userId)
                .stream().map(SwapResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SwapResponse> approvals(UserPrincipal principal) {
        List<ShiftSwap> pending = principal.role() == Role.HR
                ? swaps.findByStatusOrderByCreatedAtAsc(SwapStatus.PENDING)
                : swaps.findByStatusAndRequester_Manager_IdOrderByCreatedAtAsc(SwapStatus.PENDING, principal.id());
        return pending.stream().map(SwapResponse::from).toList();
    }

    private SwapResponse decide(Long actorId, Long swapId, SwapStatus decision, String comment) {
        ShiftSwap swap = require(swapId);
        User actor = requireUser(actorId);
        if (!canDecide(actor, swap.getRequester())) {
            throw new AccessDeniedException("You cannot decide this swap");
        }
        if (swap.getStatus() != SwapStatus.PENDING) {
            throw new BusinessRuleException("This swap is not waiting for a decision");
        }
        if (decision == SwapStatus.APPROVED) {
            validate(swap.getRequester(), swap.getColleague(), swap.getRequesterShift(), swap.getColleagueShift());
            swap.getRequesterShift().setOwner(swap.getColleague());
            swap.getColleagueShift().setOwner(swap.getRequester());
        }
        swap.decide(decision, actor, comment, Instant.now());
        String verdict = decision == SwapStatus.APPROVED ? "approved" : "rejected";
        String body = "The shift swap between " + swap.getRequester().getName() + " and "
                + swap.getColleague().getName() + " was " + verdict + "."
                + (comment == null ? "" : " Comment: " + comment);
        events.publishEvent(new MailEvent(swap.getRequester().getEmail(), "Shift swap " + verdict, body));
        events.publishEvent(new MailEvent(swap.getColleague().getEmail(), "Shift swap " + verdict, body));
        return SwapResponse.from(swap);
    }

    private static boolean canDecide(User actor, User requester) {
        if (actor.getId().equals(requester.getId())) {
            return false;
        }
        if (actor.getRole() == Role.HR) {
            return true;
        }
        return actor.getRole() == Role.MANAGER
                && requester.getManager() != null
                && requester.getManager().getId().equals(actor.getId());
    }

    private void validate(User requester, User colleague, Shift requesterShift, Shift colleagueShift) {
        LocalDate today = LocalDate.now();
        if (requesterShift.getDate().isBefore(today) || colleagueShift.getDate().isBefore(today)) {
            throw new BusinessRuleException("Both shifts must be in the future");
        }
        User requesterManager = requester.getManager();
        User colleagueManager = colleague.getManager();
        if (requesterManager == null || colleagueManager == null
                || !requesterManager.getId().equals(colleagueManager.getId())) {
            throw new BusinessRuleException("Both people must have the same manager");
        }
        List<Long> involved = List.of(requesterShift.getId(), colleagueShift.getId());
        if (shifts.existsByOwnerIdAndDateAndIdNotIn(requester.getId(), colleagueShift.getDate(), involved)) {
            throw new BusinessRuleException("You already have another shift on " + colleagueShift.getDate());
        }
        if (shifts.existsByOwnerIdAndDateAndIdNotIn(colleague.getId(), requesterShift.getDate(), involved)) {
            throw new BusinessRuleException("The colleague already has another shift on " + requesterShift.getDate());
        }
        if (leaveRequests.existsApprovedLeaveOn(requester.getId(), colleagueShift.getDate())) {
            throw new BusinessRuleException("You have approved leave on " + colleagueShift.getDate());
        }
        if (leaveRequests.existsApprovedLeaveOn(colleague.getId(), requesterShift.getDate())) {
            throw new BusinessRuleException("The colleague has approved leave on " + requesterShift.getDate());
        }
    }

    private ShiftSwap require(Long id) {
        return swaps.findById(id).orElseThrow(() -> new NotFoundException("Swap " + id + " not found"));
    }

    private Shift requireShift(Long id) {
        return shifts.findById(id).orElseThrow(() -> new NotFoundException("Shift " + id + " not found"));
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }
}
