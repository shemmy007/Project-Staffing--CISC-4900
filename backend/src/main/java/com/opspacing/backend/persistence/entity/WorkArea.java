package com.opspacing.backend.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "work_areas")
public class WorkArea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "display_name", nullable = false, length = 64)
    private String displayName;

    @Column(nullable = false, length = 16)
    private String category;

    @Column(name = "default_target_pph", nullable = false)
    private int defaultTargetPph;

    protected WorkArea() {
        // Required by JPA
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
    public String getCategory() { return category; }
    public int getDefaultTargetPph() { return defaultTargetPph; }
}
