package com.opspacing.backend.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public final class ShiftDtos {

    private ShiftDtos() {
    }

    public record StartShiftRequest(
            @Min(6) @Max(500) int initialStaff,
            @Min(100) int totalVolume
    ) {}

    public record ControlShiftRequest(
            @NotBlank String command, // PAUSE, RESUME, COMPLETE, SET_SPEED
            Integer ticksPerSecond
    ) {}

    public record ChaosRequest(
            @NotBlank String type,    // BELT_JAM, CLEAR_JAM, VOLUME_DROP, VOLUME_SPIKE, THROUGHPUT_DIP, STAFF_DECREASE
            String areaCode,          // Optional for facility-wide VOLUME_DROP
            Integer magnitude         // Optional percentage or count
    ) {}

    public record ApplyActionRequest(
            @NotBlank String action,  // REALLOCATE or CUT_LABOR
            String fromArea,
            String toArea,
            @NotNull @Min(1) Integer count
    ) {}

    public record SnapshotDto(
            int simMinute,
            String areaCode,
            String areaName,
            int remainingVolume,
            int actualStaff,
            int requiredStaff,
            int effectivePph,
            String areaStatus,
            int jammedMins
    ) {}

    public record EventDto(
            Long id,
            int simMinute,
            String areaCode,
            String eventType,
            String summary,
            Instant createdAt
    ) {}

    public record ShiftHistoryResponse(
            Long shiftId,
            List<SnapshotDto> snapshots,
            List<EventDto> events
    ) {}
}
