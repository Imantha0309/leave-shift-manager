package com.example.leaveflow.leave;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leaveflow.auth.UserPrincipal;
import com.example.leaveflow.common.BusinessRuleException;
import com.example.leaveflow.common.NotFoundException;
import com.example.leaveflow.leave.dto.BalanceResponse;
import com.example.leaveflow.leave.dto.CreateLeaveRequest;
import com.example.leaveflow.leave.dto.LeaveResponse;
import com.example.leaveflow.notification.MailEvent;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

@Service
public class LeaveService {

    private static final List<LeaveStatus> BOOKED_STATUSES = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository requests;
    private final HolidayRepository holidays;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public LeaveService(LeaveRequestRepository requests, HolidayRepository holidays, UserRepository users,
                        ApplicationEventPublisher events) {
        this.requests = requests;
        this.holidays = holidays;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public int previewWorkingDays(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new BusinessRuleException("End date must not be before start date");
        }
        return workingDays(start, end);
    }

    @Transactional
    public LeaveResponse create(Long userId, CreateLeaveRequest request) {
        // Lock the user row so two requests at the same moment cannot spend the same balance.
        User user = users.lockById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();
        validateDates(start, end, request.type());

        int days = workingDays(start, end);
        if (days == 0) {
            throw new BusinessRuleException("The range has no working days");
        }
        if (requests.existsOverlap(userId, BOOKED_STATUSES, start, end)) {
            throw new BusinessRuleException("This range overlaps another pending or approved request");
        }
        Integer allowance = allowanceFor(user, request.type());
        if (allowance != null && booked(userId, request.type(), start.getYear(), -1L) + days > allowance) {
            throw new BusinessRuleException("Not enough " + request.type() + " leave left");
        }
        LeaveRequest entity = new LeaveRequest(user, request.type(), start, end, days);
        LeaveResponse response = LeaveResponse.from(requests.save(entity));
        User manager = user.getManager();
        if (manager != null) {
            events.publishEvent(new MailEvent(
                    manager.getEmail(),
                    "Leave request from " + user.getName(),
                    user.getName() + " requested " + days + " day(s) of " + request.type()
                            + " leave from " + start + " to " + end + "."));
        }
        return response;
    }

    @Transactional
    public LeaveResponse cancel(Long userId, Long requestId) {
        LeaveRequest request = require(requestId);
        if (!request.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Not your request");
        }
        boolean pending = request.getStatus() == LeaveStatus.PENDING;
        boolean approvedNotStarted = request.getStatus() == LeaveStatus.APPROVED
                && request.getStartDate().isAfter(LocalDate.now());
        if (!pending && !approvedNotStarted) {
            throw new BusinessRuleException("This request cannot be cancelled");
        }
        request.cancel();
        return LeaveResponse.from(request);
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> mine(Long userId) {
        return requests.findByUserIdOrderByCreatedAtDesc(userId).stream().map(LeaveResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BalanceResponse> balances(Long userId, Integer year) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        int targetYear = year == null ? LocalDate.now().getYear() : year;
        List<BalanceResponse> result = new ArrayList<>();
        for (LeaveType type : LeaveType.values()) {
            int approved = sum(userId, type, LeaveStatus.APPROVED, targetYear);
            int pending = sum(userId, type, LeaveStatus.PENDING, targetYear);
            Integer allowance = allowanceFor(user, type);
            Integer available = allowance == null ? null : allowance - approved - pending;
            result.add(new BalanceResponse(type, allowance, approved, pending, available));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> approvals(UserPrincipal principal) {
        List<LeaveRequest> pending = principal.role() == Role.HR
                ? requests.findByStatusOrderByCreatedAtAsc(LeaveStatus.PENDING)
                : requests.findByStatusAndUser_Manager_IdOrderByCreatedAtAsc(LeaveStatus.PENDING, principal.id());
        return pending.stream().map(LeaveResponse::from).toList();
    }

    @Transactional
    public LeaveResponse approve(Long deciderId, Long requestId) {
        return decide(deciderId, requestId, LeaveStatus.APPROVED, null);
    }

    @Transactional
    public LeaveResponse reject(Long deciderId, Long requestId, String comment) {
        return decide(deciderId, requestId, LeaveStatus.REJECTED, comment);
    }

    private LeaveResponse decide(Long deciderId, Long requestId, LeaveStatus decision, String comment) {
        LeaveRequest request = require(requestId);
        User decider = users.findById(deciderId).orElseThrow(() -> new NotFoundException("User not found"));
        if (!canDecide(decider, request.getUser())) {
            throw new AccessDeniedException("You cannot decide this request");
        }
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessRuleException("This request has already been decided");
        }
        if (decision == LeaveStatus.APPROVED) {
            Integer allowance = allowanceFor(request.getUser(), request.getType());
            int year = request.getStartDate().getYear();
            if (allowance != null && booked(request.getUser().getId(), request.getType(), year, request.getId())
                    + request.getWorkingDays() > allowance) {
                throw new BusinessRuleException("Not enough " + request.getType() + " leave left");
            }
        }
        request.decide(decision, decider, comment, Instant.now());
        String verdict = decision == LeaveStatus.APPROVED ? "approved" : "rejected";
        events.publishEvent(new MailEvent(
                request.getUser().getEmail(),
                "Leave request " + verdict,
                "Your " + request.getType() + " leave from " + request.getStartDate() + " to "
                        + request.getEndDate() + " was " + verdict + "."
                        + (comment == null ? "" : " Comment: " + comment)));
        return LeaveResponse.from(request);
    }

    private static boolean canDecide(User decider, User requester) {
        if (decider.getId().equals(requester.getId())) {
            return false;
        }
        if (decider.getRole() == Role.HR) {
            return true;
        }
        return decider.getRole() == Role.MANAGER
                && requester.getManager() != null
                && requester.getManager().getId().equals(decider.getId());
    }

    private int workingDays(LocalDate start, LocalDate end) {
        Set<LocalDate> holidayDates = holidays.findByDateBetween(start, end).stream()
                .map(Holiday::getDate)
                .collect(Collectors.toSet());
        return WorkingDays.count(start, end, holidayDates);
    }

    private int booked(Long userId, LeaveType type, int year, Long excludedId) {
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);
        return requests.sumDays(userId, type, LeaveStatus.APPROVED, from, to, excludedId)
                + requests.sumDays(userId, type, LeaveStatus.PENDING, from, to, excludedId);
    }

    private int sum(Long userId, LeaveType type, LeaveStatus status, int year) {
        return requests.sumDays(userId, type, status,
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), -1L);
    }

    private static Integer allowanceFor(User user, LeaveType type) {
        return switch (type) {
            case ANNUAL -> user.getAnnualAllowance();
            case SICK -> user.getSickAllowance();
            case UNPAID -> null;
        };
    }

    private void validateDates(LocalDate start, LocalDate end, LeaveType type) {
        if (end.isBefore(start)) {
            throw new BusinessRuleException("End date must not be before start date");
        }
        if (start.getYear() != end.getYear()) {
            throw new BusinessRuleException("Leave cannot cross two years");
        }
        if (start.isBefore(LocalDate.now()) && type != LeaveType.SICK) {
            throw new BusinessRuleException("Only sick leave can start in the past");
        }
    }

    private LeaveRequest require(Long id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("Leave request " + id + " not found"));
    }
}
