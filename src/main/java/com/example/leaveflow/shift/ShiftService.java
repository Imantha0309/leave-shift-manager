package com.example.leaveflow.shift;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leaveflow.common.BusinessRuleException;
import com.example.leaveflow.common.NotFoundException;
import com.example.leaveflow.shift.dto.CreateShiftRequest;
import com.example.leaveflow.shift.dto.ShiftResponse;
import com.example.leaveflow.user.Role;
import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

@Service
public class ShiftService {

    private final ShiftRepository shifts;
    private final UserRepository users;

    public ShiftService(ShiftRepository shifts, UserRepository users) {
        this.shifts = shifts;
        this.users = users;
    }

    @Transactional
    public ShiftResponse create(Long actorId, CreateShiftRequest request) {
        User actor = requireUser(actorId);
        User owner = requireUser(request.ownerId());
        boolean managesOwner = actor.getRole() == Role.MANAGER
                && owner.getManager() != null
                && owner.getManager().getId().equals(actor.getId());
        if (actor.getRole() != Role.HR && !managesOwner) {
            throw new AccessDeniedException("You cannot add shifts for this person");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessRuleException("End time must be after start time");
        }
        Shift shift = shifts.save(new Shift(owner, request.date(), request.startTime(), request.endTime()));
        return ShiftResponse.from(shift);
    }

    @Transactional(readOnly = true)
    public List<ShiftResponse> mine(Long userId) {
        return shifts.findByOwnerIdOrderByDateAscStartTimeAsc(userId).stream().map(ShiftResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ShiftResponse> team(Long userId) {
        User user = requireUser(userId);
        if (user.getManager() == null) {
            return List.of();
        }
        return shifts
                .findByOwner_Manager_IdAndOwner_IdNotOrderByDateAscStartTimeAsc(user.getManager().getId(), userId)
                .stream().map(ShiftResponse::from).toList();
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }
}
