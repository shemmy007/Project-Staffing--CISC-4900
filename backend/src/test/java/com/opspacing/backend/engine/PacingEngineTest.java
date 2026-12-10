package com.opspacing.backend.engine;

import com.opspacing.backend.engine.AreaState.AreaStatus;
import com.opspacing.backend.engine.ShiftEvaluation.AlertLevel;
import com.opspacing.backend.engine.ShiftEvaluation.FacilityStatus;
import com.opspacing.backend.engine.ShiftEvaluation.RecommendationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PacingEngineTest {

    private final PacingEngine engine = new PacingEngine();

    @Test
    void balancedShift_isOnPaceWithNoRecommendations() {
        AreaState belt1 = new AreaState("BELT_1", "Belt 1", "VANLINE", 5000, 10, 250, 250, AreaStatus.RUNNING, 0);

        ShiftEvaluation result = engine.evaluate(120, 120, List.of(belt1));

        assertEquals(FacilityStatus.ON_PACE, result.facilityStatus());
        assertEquals(10, result.areas().get(0).requiredStaff());
        assertEquals(120, result.areas().get(0).projectedFinishMinutes());
        assertEquals(AlertLevel.GREEN, result.areas().get(0).alertLevel());
        assertTrue(result.recommendations().isEmpty());
    }

    @Test
    void surplusAndShortage_recommendsReallocationBeforeCuttingLabor() {
        // 2 hours left @ 250 PPH -> each belt needs 10 PH for 5000 pkgs
        AreaState belt2 = new AreaState("BELT_2", "Belt 2", "VANLINE", 5000, 13, 250, 250, AreaStatus.RUNNING, 0); // +3
        AreaState belt4 = new AreaState("BELT_4", "Belt 4", "VANLINE", 5000, 8, 250, 250, AreaStatus.RUNNING, 0);  // -2

        ShiftEvaluation result = engine.evaluate(120, 120, List.of(belt2, belt4));

        assertEquals(FacilityStatus.LABOR_LEAK, result.facilityStatus());
        assertEquals(1, result.netVariance());
        assertEquals(2, result.recommendations().size());

        // First move 2 PH internally, then cut the remaining 1 PH net surplus
        assertEquals(RecommendationType.REALLOCATE, result.recommendations().get(0).type());
        assertEquals("BELT_2", result.recommendations().get(0).fromArea());
        assertEquals("BELT_4", result.recommendations().get(0).toArea());
        assertEquals(2, result.recommendations().get(0).headcount());

        assertEquals(RecommendationType.CUT_LABOR, result.recommendations().get(1).type());
        assertEquals(1, result.recommendations().get(1).headcount());
    }

    @Test
    void jammedBelt_flagsCriticalAndFlexesIdleStaffAfterFiveMinutes() {
        AreaState belt1 = new AreaState("BELT_1", "Belt 1", "VANLINE", 5000, 10, 250, 0, AreaStatus.JAMMED, 6);
        AreaState belt4 = new AreaState("BELT_4", "Belt 4", "VANLINE", 5000, 8, 250, 250, AreaStatus.RUNNING, 0);

        ShiftEvaluation result = engine.evaluate(120, 120, List.of(belt1, belt4));

        assertEquals(AlertLevel.CRITICAL, result.areas().get(0).alertLevel());
        assertNull(result.areas().get(0).projectedFinishMinutes());
        assertEquals(1, result.recommendations().size());
        assertEquals("BELT_1", result.recommendations().get(0).fromArea());
        assertEquals("BELT_4", result.recommendations().get(0).toArea());
        assertEquals(2, result.recommendations().get(0).headcount());
    }

    @Test
    void throughputDip_flagsAmberPaceDriftEvenWhenHeadcountMatchesTarget() {
        // Headcount is 10 (matches target), but effective PPH dropped to 180 -> finishes late (167 mins > 120 mins)
        AreaState belt3 = new AreaState("BELT_3", "Belt 3", "VANLINE", 5000, 10, 250, 180, AreaStatus.RUNNING, 0);

        ShiftEvaluation result = engine.evaluate(120, 120, List.of(belt3));

        assertEquals(AlertLevel.AMBER, result.areas().get(0).alertLevel());
        assertEquals(167, result.areas().get(0).projectedFinishMinutes());
    }

    @Test
    void zeroRemainingTimeWithVolumeLeft_clampsWithoutDivideByZero() {
        AreaState belt1 = new AreaState("BELT_1", "Belt 1", "VANLINE", 500, 5, 250, 250, AreaStatus.RUNNING, 0);

        ShiftEvaluation result = engine.evaluate(240, 0, List.of(belt1));

        assertEquals(40, result.areas().get(0).requiredStaff());
        assertEquals(AlertLevel.AMBER, result.areas().get(0).alertLevel());
    }
}
