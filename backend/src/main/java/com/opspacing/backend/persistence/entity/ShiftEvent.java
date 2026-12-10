package com.opspacing.backend.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "shift_events")
public class ShiftEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_area_id") // Nullable for facility-wide events (e.g., global labor cut)
    private WorkArea workArea;

    @Column(name = "sim_minute", nullable = false)
    private int simMinute;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(nullable = false, length = 255)
    private String summary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ShiftEvent() {
    }

    public ShiftEvent(Shift shift, WorkArea workArea, int simMinute, String eventType, String summary) {
        this.shift = shift;
        this.workArea = workArea;
        this.simMinute = simMinute;
        this.eventType = eventType;
        this.summary = summary;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Shift getShift() { return shift; }
    public WorkArea getWorkArea() { return workArea; }
    public int getSimMinute() { return simMinute; }
    public String getEventType() { return eventType; }
    public String getSummary() { return summary; }
    public Instant getCreatedAt() { return createdAt; }
}
