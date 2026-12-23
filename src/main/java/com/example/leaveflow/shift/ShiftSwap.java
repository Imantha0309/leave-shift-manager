package com.example.leaveflow.shift;

import java.time.Instant;

import com.example.leaveflow.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "shift_swap")
public class ShiftSwap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colleague_id", nullable = false)
    private User colleague;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_shift_id", nullable = false)
    private Shift requesterShift;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colleague_shift_id", nullable = false)
    private Shift colleagueShift;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SwapStatus status = SwapStatus.AWAITING_COLLEAGUE;

    @Column(length = 1000)
    private String decisionComment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    private Instant decidedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Version
    private Long version;

    protected ShiftSwap() {
    }

    public ShiftSwap(User requester, User colleague, Shift requesterShift, Shift colleagueShift) {
        this.requester = requester;
        this.colleague = colleague;
        this.requesterShift = requesterShift;
        this.colleagueShift = colleagueShift;
    }

    public void toPending() {
        this.status = SwapStatus.PENDING;
    }

    public void decline() {
        this.status = SwapStatus.DECLINED;
    }

    public void cancel() {
        this.status = SwapStatus.CANCELLED;
    }

    public void decide(SwapStatus status, User decider, String comment, Instant at) {
        this.status = status;
        this.decidedBy = decider;
        this.decisionComment = comment;
        this.decidedAt = at;
    }

    public Long getId() {
        return id;
    }

    public User getRequester() {
        return requester;
    }

    public User getColleague() {
        return colleague;
    }

    public Shift getRequesterShift() {
        return requesterShift;
    }

    public Shift getColleagueShift() {
        return colleagueShift;
    }

    public SwapStatus getStatus() {
        return status;
    }

    public String getDecisionComment() {
        return decisionComment;
    }

    public User getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
