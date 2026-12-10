package com.opspacing.backend.persistence.repository;

import com.opspacing.backend.persistence.entity.AreaSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AreaSnapshotRepository extends JpaRepository<AreaSnapshot, Long> {
    List<AreaSnapshot> findByShiftIdOrderBySimMinuteAscWorkAreaIdAsc(Long shiftId);
}
