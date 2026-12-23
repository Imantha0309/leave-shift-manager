package com.example.leaveflow.shift;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShiftSwapRepository extends JpaRepository<ShiftSwap, Long> {

    List<ShiftSwap> findByRequesterIdOrColleagueIdOrderByCreatedAtDesc(Long requesterId, Long colleagueId);

    List<ShiftSwap> findByStatusOrderByCreatedAtAsc(SwapStatus status);

    List<ShiftSwap> findByStatusAndRequester_Manager_IdOrderByCreatedAtAsc(SwapStatus status, Long managerId);

    @Query("""
            select count(s) > 0 from ShiftSwap s
            where (s.requesterShift.id = :shiftId or s.colleagueShift.id = :shiftId)
              and s.status in :statuses
            """)
    boolean isShiftInOpenSwap(@Param("shiftId") Long shiftId, @Param("statuses") Collection<SwapStatus> statuses);
}
