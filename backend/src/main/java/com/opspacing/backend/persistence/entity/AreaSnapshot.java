package com.opspacing.backend.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "area_snapshots")
public class AreaSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_area_id", nullable = false)
    private WorkArea workArea;

    @Column(name = "sim_minute", nullable = false)
    private int simMinute;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "remaining_volume", nullable = false)
    private int remainingVolume;

    @Column(name = "actual_staff", nullable = false)
    private int actualStaff;

    @Column(name = "required_staff", nullable = false)
    private int requiredStaff;

    @Column(name = "effective_pph", nullable = false)
    private int effectivePph;

    @Column(name = "area_status", nullable = false, length = 16)
    private String areaStatus;

    @Column(name = "jammed_mins", nullable = false)
    private int jammedMins;

    protected AreaSnapshot() {
    }

    public AreaSnapshot(
            Shift shift,
            WorkArea workArea,
            int simMinute,
            int remainingVolume,
            int actualStaff,
            int requiredStaff,
            int effectivePph,
            String areaStatus,
            int jammedMins
    ) {
        this.shift = shift;
        this.workArea = workArea;
        this.simMinute = simMinute;
        this.recordedAt = Instant.now();
        this.remainingVolume = remainingVolume;
        this.actualStaff = actualStaff;
        this.requiredStaff = requiredStaff;
        this.effectivePph = effectivePph;
        this.areaStatus = areaStatus;
        this.jammedMins = jammedMins;
    }

    public Long getId() { return id; }
    public Shift getShift() { return shift; }
    public WorkArea getWorkArea() { return workArea; }
    public int getSimMinute() { return simMinute; }
    public Instant getRecordedAt() { return recordedAt; }
    public int getRemainingVolume() { return remainingVolume; }
    public int getActualStaff() { return actualStaff; }
    public int getRequiredStaff() { return requiredStaff; }
    public int getEffectivePph() { return effectivePph; }
    public String getAreaStatus() { return areaStatus; }
    public int getJammedMins() { return jammedMins; }
}
