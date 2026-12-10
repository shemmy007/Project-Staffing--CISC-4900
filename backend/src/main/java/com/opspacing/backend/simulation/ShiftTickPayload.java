package com.opspacing.backend.simulation;

import com.opspacing.backend.engine.ShiftEvaluation;

public record ShiftTickPayload(
        Long shiftId,
        String shiftStatus,
        int ticksPerSecond,
        ShiftEvaluation evaluation
) {}
