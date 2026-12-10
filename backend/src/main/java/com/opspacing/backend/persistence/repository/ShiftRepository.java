package com.opspacing.backend.persistence.repository;

import com.opspacing.backend.persistence.entity.Shift;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepository extends JpaRepository<Shift, Long> {
}
