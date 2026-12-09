CREATE TABLE work_areas (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code               VARCHAR(32)  NOT NULL UNIQUE,
    display_name       VARCHAR(64)  NOT NULL,
    category           VARCHAR(16)  NOT NULL CHECK (category IN ('VANLINE', 'SMALLS')),
    default_target_pph INT          NOT NULL CHECK (default_target_pph > 0)
);

CREATE TABLE shifts (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    started_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    planned_duration_mins  INT         NOT NULL DEFAULT 240,
    elapsed_sim_mins       INT         NOT NULL DEFAULT 0,
    status                 VARCHAR(16) NOT NULL CHECK (status IN ('RUNNING', 'PAUSED', 'COMPLETED'))
);

CREATE TABLE area_snapshots (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    shift_id          BIGINT      NOT NULL REFERENCES shifts(id) ON DELETE CASCADE,
    work_area_id      BIGINT      NOT NULL REFERENCES work_areas(id),
    sim_minute        INT         NOT NULL,
    recorded_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    remaining_volume  INT         NOT NULL CHECK (remaining_volume >= 0),
    actual_staff      INT         NOT NULL CHECK (actual_staff >= 0),
    required_staff    INT         NOT NULL CHECK (required_staff >= 0),
    effective_pph     INT         NOT NULL CHECK (effective_pph >= 0),
    area_status       VARCHAR(16) NOT NULL CHECK (area_status IN ('RUNNING', 'JAMMED')),
    jammed_mins       INT         NOT NULL DEFAULT 0
);

CREATE INDEX idx_snapshots_shift_minute ON area_snapshots (shift_id, sim_minute);

CREATE TABLE shift_events (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    shift_id          BIGINT       NOT NULL REFERENCES shifts(id) ON DELETE CASCADE,
    work_area_id      BIGINT       REFERENCES work_areas(id),
    sim_minute        INT          NOT NULL,
    event_type        VARCHAR(32)  NOT NULL,
    summary           VARCHAR(255) NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE shift_debriefs (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    shift_id          BIGINT       NOT NULL UNIQUE REFERENCES shifts(id) ON DELETE CASCADE,
    summary_markdown  TEXT         NOT NULL,
    generated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO work_areas (code, display_name, category, default_target_pph) VALUES
    ('BELT_1',      'Belt 1',      'VANLINE', 250),
    ('BELT_2',      'Belt 2',      'VANLINE', 250),
    ('BELT_3',      'Belt 3',      'VANLINE', 250),
    ('BELT_4',      'Belt 4',      'VANLINE', 250),
    ('BELT_5',      'Belt 5',      'VANLINE', 250),
    ('SMALLS_SORT', 'Smalls Sort', 'SMALLS',  450);
