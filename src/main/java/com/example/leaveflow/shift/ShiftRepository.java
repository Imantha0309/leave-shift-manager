package com.example.leaveflow.shift;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepository extends JpaRepository<Shift, Long> {

    List<Shift> findByOwnerIdOrderByDateAscStartTimeAsc(Long ownerId);

    List<Shift> findByOwner_Manager_IdAndOwner_IdNotOrderByDateAscStartTimeAsc(Long managerId, Long ownerId);

    boolean existsByOwnerIdAndDateAndIdNotIn(Long ownerId, LocalDate date, Collection<Long> ids);
}
