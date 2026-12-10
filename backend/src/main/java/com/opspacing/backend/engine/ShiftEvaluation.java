package com.opspacing.backend.engine;

import java.util.List;

public record ShiftEvaluation(
        int simMinute,
        int remainingMinutes,
        int totalRemainingVolume,
        int totalActualStaff,
        int totalRequiredStaff,
        int netVariance,
        FacilityStatus facilityStatus,
        List<AreaEvaluation> areas,
        List<Recommendation> recommendations
) {
    public enum AlertLevel {
        GREEN, AMBER, CRITICAL
    }

    public enum FacilityStatus {
        ON_PACE, LABOR_LEAK, UNDERSTAFFED
    }

    public enum RecommendationType {
        REALLOCATE, CUT_LABOR
    }

    public record AreaEvaluation(
            String code,
            String name,
            String category,
            int remainingVolume,
            int actualStaff,
            int requiredStaff,
            int variance,
            int targetPph,
            int effectivePph,
            AreaState.AreaStatus status,
            int jammedMinutes,
            Integer projectedFinishMinutes, // null when stalled or zero throughput
            AlertLevel alertLevel
    ) {}

    public record Recommendation(
            RecommendationType type,
            String fromArea,
            String toArea,
            int headcount,
            String reason
    ) {}
}
