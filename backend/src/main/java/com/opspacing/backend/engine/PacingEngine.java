package com.opspacing.backend.engine;

import com.opspacing.backend.engine.AreaState.AreaStatus;
import com.opspacing.backend.engine.ShiftEvaluation.AlertLevel;
import com.opspacing.backend.engine.ShiftEvaluation.AreaEvaluation;
import com.opspacing.backend.engine.ShiftEvaluation.FacilityStatus;
import com.opspacing.backend.engine.ShiftEvaluation.Recommendation;
import com.opspacing.backend.engine.ShiftEvaluation.RecommendationType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PacingEngine {

    private static final double MIN_REMAINING_HOURS = 0.05; // 3-min floor to prevent divide-by-zero
    private static final int JAM_FLEX_THRESHOLD_MINS = 5;   // Flex idle staff if jam lasts >= 5m

    public ShiftEvaluation evaluate(int simMinute, int remainingMinutes, List<AreaState> areaStates) {
        double remainingHours = Math.max(remainingMinutes / 60.0, MIN_REMAINING_HOURS);

        List<AreaEvaluation> evaluatedAreas = new ArrayList<>();
        int totalRemainingVolume = 0;
        int totalActualStaff = 0;
        int totalRequiredStaff = 0;

        for (AreaState area : areaStates) {
            int requiredStaff = calculateRequiredStaff(area, remainingHours);
            int variance = area.actualStaff() - requiredStaff;
            Integer projectedFinish = calculateProjectedFinishMinutes(area);
            AlertLevel alertLevel = determineAlertLevel(area, variance, projectedFinish, remainingMinutes);

            evaluatedAreas.add(new AreaEvaluation(
                    area.code(),
                    area.name(),
                    area.category(),
                    area.remainingVolume(),
                    area.actualStaff(),
                    requiredStaff,
                    variance,
                    area.targetPph(),
                    area.effectivePph(),
                    area.status(),
                    area.jammedMinutes(),
                    projectedFinish,
                    alertLevel
            ));

            totalRemainingVolume += area.remainingVolume();
            totalActualStaff += area.actualStaff();
            totalRequiredStaff += requiredStaff;
        }

        int netVariance = totalActualStaff - totalRequiredStaff;
        FacilityStatus facilityStatus = determineFacilityStatus(netVariance);
        List<Recommendation> recommendations = buildRecommendations(evaluatedAreas, netVariance);

        return new ShiftEvaluation(
                simMinute,
                remainingMinutes,
                totalRemainingVolume,
                totalActualStaff,
                totalRequiredStaff,
                netVariance,
                facilityStatus,
                evaluatedAreas,
                recommendations
        );
    }

    private int calculateRequiredStaff(AreaState area, double remainingHours) {
        if (area.remainingVolume() <= 0) {
            return 0;
        }
        int safeTargetPph = Math.max(area.targetPph(), 1);
        return (int) Math.ceil(area.remainingVolume() / (safeTargetPph * remainingHours));
    }

    private Integer calculateProjectedFinishMinutes(AreaState area) {
        if (area.remainingVolume() <= 0) {
            return 0;
        }
        if (area.status() == AreaStatus.JAMMED || area.actualStaff() <= 0 || area.effectivePph() <= 0) {
            return null;
        }
        double packagesPerHour = (double) area.actualStaff() * area.effectivePph();
        return (int) Math.ceil((area.remainingVolume() / packagesPerHour) * 60.0);
    }

    private AlertLevel determineAlertLevel(
            AreaState area,
            int variance,
            Integer projectedFinish,
            int remainingMinutes
    ) {
        if (area.status() == AreaStatus.JAMMED) {
            return AlertLevel.CRITICAL;
        }
        if (area.remainingVolume() > 0 && projectedFinish == null) {
            return AlertLevel.CRITICAL;
        }
        if (variance < 0 || (projectedFinish != null && projectedFinish > remainingMinutes)) {
            return AlertLevel.AMBER;
        }
        return AlertLevel.GREEN;
    }

    private FacilityStatus determineFacilityStatus(int netVariance) {
        if (netVariance > 0) {
            return FacilityStatus.LABOR_LEAK;
        }
        if (netVariance < 0) {
            return FacilityStatus.UNDERSTAFFED;
        }
        return FacilityStatus.ON_PACE;
    }

    /**
     * Greedy matching:
     * 1. Collect donors (jammed belts stalled >= 5 mins with idle staff, plus running belts with surplus).
     * 2. Collect receivers (running belts with a headcount shortage).
     * 3. Match largest donors to largest shortages first, then flag any net facility labor leak.
     */
    private List<Recommendation> buildRecommendations(List<AreaEvaluation> areas, int netVariance) {
        List<Recommendation> recommendations = new ArrayList<>();

        record PoolEntry(String code, String name, boolean jammed, int jammedMins, int count) {}

        List<PoolEntry> donors = new ArrayList<>();
        List<PoolEntry> receivers = new ArrayList<>();

        for (AreaEvaluation area : areas) {
            if (area.status() == AreaStatus.JAMMED
                    && area.jammedMinutes() >= JAM_FLEX_THRESHOLD_MINS
                    && area.actualStaff() > 0) {
                donors.add(new PoolEntry(area.code(), area.name(), true, area.jammedMinutes(), area.actualStaff()));
            } else if (area.status() == AreaStatus.RUNNING && area.variance() > 0) {
                donors.add(new PoolEntry(area.code(), area.name(), false, 0, area.variance()));
            } else if (area.status() == AreaStatus.RUNNING && area.variance() < 0) {
                receivers.add(new PoolEntry(area.code(), area.name(), false, 0, Math.abs(area.variance())));
            }
        }

        // Prioritize jammed idle staff and largest pools first
        donors.sort(Comparator.comparing(PoolEntry::jammed).reversed()
                .thenComparing(Comparator.comparingInt(PoolEntry::count).reversed()));
        receivers.sort(Comparator.comparingInt(PoolEntry::count).reversed());

        int d = 0;
        int r = 0;
        int donorLeft = donors.isEmpty() ? 0 : donors.get(0).count();
        int receiverNeed = receivers.isEmpty() ? 0 : receivers.get(0).count();

        while (d < donors.size() && r < receivers.size()) {
            PoolEntry donor = donors.get(d);
            PoolEntry receiver = receivers.get(r);
            int moveCount = Math.min(donorLeft, receiverNeed);

            String reason = donor.jammed()
                    ? String.format("%s is jammed (%dm) — flex %d idle PH to %s.",
                    donor.name(), donor.jammedMins(), moveCount, receiver.name())
                    : String.format("%s is short %d PH; %s has a surplus.",
                    receiver.name(), receiverNeed, donor.name());

            recommendations.add(new Recommendation(
                    RecommendationType.REALLOCATE,
                    donor.code(),
                    receiver.code(),
                    moveCount,
                    reason
            ));

            donorLeft -= moveCount;
            receiverNeed -= moveCount;

            if (donorLeft == 0 && ++d < donors.size()) {
                donorLeft = donors.get(d).count();
            }
            if (receiverNeed == 0 && ++r < receivers.size()) {
                receiverNeed = receivers.get(r).count();
            }
        }

        if (netVariance > 0) {
            recommendations.add(new Recommendation(
                    RecommendationType.CUT_LABOR,
                    "FACILITY",
                    null,
                    netVariance,
                    String.format("Facility surplus of %d PH after internal balancing — cut to protect TLH.", netVariance)
            ));
        }

        return recommendations;
    }
}
