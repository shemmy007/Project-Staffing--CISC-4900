package com.opspacing.backend.persistence.repository;

import com.opspacing.backend.persistence.entity.WorkArea;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkAreaRepository extends JpaRepository<WorkArea, Long> {
    Optional<WorkArea> findByCode(String code);
    List<WorkArea> findAllByOrderByIdAsc();
}
