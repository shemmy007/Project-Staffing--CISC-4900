package com.opspacing.backend.engine;

public record AreaState(
        String code,
        String name,
        String category,
        int remainingVolume,
        int actualStaff,
        int targetPph,
        int effectivePph,
        AreaStatus status,
        int jammedMinutes
) {
    public enum AreaStatus {
        RUNNING, JAMMED
    }
}
