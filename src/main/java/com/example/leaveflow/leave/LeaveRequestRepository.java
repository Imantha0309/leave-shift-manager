package com.example.leaveflow.leave;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<LeaveRequest> findByStatusOrderByCreatedAtAsc(LeaveStatus status);

    List<LeaveRequest> findByStatusAndUser_Manager_IdOrderByCreatedAtAsc(LeaveStatus status, Long managerId);

    @Query("""
            select count(l) > 0 from LeaveRequest l
            where l.user.id = :userId
              and l.status in :statuses
              and l.startDate <= :end
              and l.endDate >= :start
            """)
    boolean existsOverlap(@Param("userId") Long userId,
                          @Param("statuses") Collection<LeaveStatus> statuses,
                          @Param("start") LocalDate start,
                          @Param("end") LocalDate end);

    @Query("""
            select coalesce(sum(l.workingDays), 0) from LeaveRequest l
            where l.user.id = :userId
              and l.type = :type
              and l.status = :status
              and l.startDate >= :from
              and l.endDate <= :to
              and l.id <> :excludedId
            """)
    int sumDays(@Param("userId") Long userId,
                @Param("type") LeaveType type,
                @Param("status") LeaveStatus status,
                @Param("from") LocalDate from,
                @Param("to") LocalDate to,
                @Param("excludedId") Long excludedId);

    @Query("""
            select count(l) > 0 from LeaveRequest l
            where l.user.id = :userId
              and l.status = com.example.leaveflow.leave.LeaveStatus.APPROVED
              and l.startDate <= :date
              and l.endDate >= :date
            """)
    boolean existsApprovedLeaveOn(@Param("userId") Long userId, @Param("date") LocalDate date);
}
