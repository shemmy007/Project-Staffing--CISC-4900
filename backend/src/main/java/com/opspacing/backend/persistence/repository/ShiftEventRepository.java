package com.opspacing.backend.persistence.repository;

import com.opspacing.backend.persistence.entity.ShiftEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShiftEventRepository extends JpaRepository<ShiftEvent, Long> {
    List<ShiftEvent> findByShiftIdOrderBySimMinuteAscIdAsc(Long shiftId);
}
