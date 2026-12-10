package com.opspacing.backend.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "shifts")
public class Shift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "planned_duration_mins", nullable = false)
    private int plannedDurationMins;

    @Column(name = "elapsed_sim_mins", nullable = false)
    private int elapsedSimMins;

    @Column(nullable = false, length = 16)
    private String status;

    protected Shift() {
    }

    public Shift(int plannedDurationMins, String status) {
        this.startedAt = Instant.now();
        this.plannedDurationMins = plannedDurationMins;
        this.elapsedSimMins = 0;
        this.status = status;
    }

    public Long getId() { return id; }
    public Instant getStartedAt() { return startedAt; }
    public int getPlannedDurationMins() { return plannedDurationMins; }
    public int getElapsedSimMins() { return elapsedSimMins; }
    public String getStatus() { return status; }

    public void setElapsedSimMins(int elapsedSimMins) { this.elapsedSimMins = elapsedSimMins; }
    public void setStatus(String status) { this.status = status; }
}
