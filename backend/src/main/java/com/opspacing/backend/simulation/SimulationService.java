package com.opspacing.backend.simulation;

import com.opspacing.backend.engine.AreaState;
import com.opspacing.backend.engine.AreaState.AreaStatus;
import com.opspacing.backend.engine.PacingEngine;
import com.opspacing.backend.engine.ShiftEvaluation;
import com.opspacing.backend.engine.ShiftEvaluation.AreaEvaluation;
import com.opspacing.backend.persistence.entity.AreaSnapshot;
import com.opspacing.backend.persistence.entity.Shift;
import com.opspacing.backend.persistence.entity.ShiftEvent;
import com.opspacing.backend.persistence.entity.WorkArea;
import com.opspacing.backend.persistence.repository.AreaSnapshotRepository;
import com.opspacing.backend.persistence.repository.ShiftEventRepository;
import com.opspacing.backend.persistence.repository.ShiftRepository;
import com.opspacing.backend.persistence.repository.WorkAreaRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class SimulationService {

    private static final int DEFAULT_SHIFT_DURATION_MINS = 240; // 4-hour sort
    private static final int SNAPSHOT_INTERVAL_MINS = 5;

    private final WorkAreaRepository workAreaRepository;
    private final ShiftRepository shiftRepository;
    private final AreaSnapshotRepository snapshotRepository;
    private final ShiftEventRepository eventRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final PacingEngine pacingEngine = new PacingEngine();

    private final Object lock = new Object();

    private Shift activeShift;
    private int ticksPerSecond = 1;
    private int lastSnapshotMinute = -1;
    private final Map<String, LiveArea> liveAreas = new LinkedHashMap<>();
    private ShiftTickPayload latestPayload;

    public SimulationService(
            WorkAreaRepository workAreaRepository,
            ShiftRepository shiftRepository,
            AreaSnapshotRepository snapshotRepository,
            ShiftEventRepository eventRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.workAreaRepository = workAreaRepository;
        this.shiftRepository = shiftRepository;
        this.snapshotRepository = snapshotRepository;
        this.eventRepository = eventRepository;
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Starts a new 4-hour simulated sort, distributes staff & volume proportionally
     * so all 6 zones start balanced (GREEN), saves to Postgres, and broadcasts tick 0.
     */
    public ShiftTickPayload startNewShift(int initialStaff, int totalVolume) {
        synchronized (lock) {
            List<WorkArea> areas = workAreaRepository.findAllByOrderByIdAsc();
            if (areas.isEmpty()) {
                throw new IllegalStateException("No work areas found in database.");
            }

            Shift shift = shiftRepository.save(new Shift(DEFAULT_SHIFT_DURATION_MINS, "RUNNING"));
            this.activeShift = shift;
            this.ticksPerSecond = 1;
            this.lastSnapshotMinute = 0;
            this.liveAreas.clear();

            // Split staff evenly across zones, assigning any remainder to the first zones
            int baseStaff = initialStaff / areas.size();
            int remainder = initialStaff % areas.size();

            Map<String, Integer> staffByCode = new LinkedHashMap<>();
            double totalHourlyCapacity = 0;

            for (int i = 0; i < areas.size(); i++) {
                WorkArea area = areas.get(i);
                int assigned = baseStaff + (i < remainder ? 1 : 0);
                staffByCode.put(area.getCode(), assigned);
                totalHourlyCapacity += (double) Math.max(assigned, 1) * area.getDefaultTargetPph();
            }

            // Distribute volume proportional to each zone's hourly capacity
            int allocatedVolume = 0;
            for (int i = 0; i < areas.size(); i++) {
                WorkArea area = areas.get(i);
                int staff = staffByCode.get(area.getCode());
                int areaVolume;

                if (i == areas.size() - 1) {
                    areaVolume = Math.max(totalVolume - allocatedVolume, 0);
                } else {
                    double share = ((double) Math.max(staff, 1) * area.getDefaultTargetPph()) / totalHourlyCapacity;
                    areaVolume = (int) Math.round(totalVolume * share);
                    allocatedVolume += areaVolume;
                }

                liveAreas.put(area.getCode(), new LiveArea(area, areaVolume, staff));
            }

            logEvent(null, "SHIFT_STARTED",
                    String.format("Started 4h sort with %d PH and %,d packages.", initialStaff, totalVolume));

            return evaluatePersistAndBroadcast(true);
        }
    }

    /**
     * Runs once every real second. Advances the shift clock when RUNNING.
     */
    @Scheduled(fixedRate = 1000)
    public void tick() {
        synchronized (lock) {
            if (activeShift == null || !"RUNNING".equals(activeShift.getStatus())) {
                return;
            }

            int nextMinute = Math.min(
                    activeShift.getElapsedSimMins() + ticksPerSecond,
                    activeShift.getPlannedDurationMins()
            );
            int deltaMins = nextMinute - activeShift.getElapsedSimMins();
            if (deltaMins <= 0) {
                return;
            }

            activeShift.setElapsedSimMins(nextMinute);

            // Simulate floor work for every zone over deltaMins
            double totalLeft = 0;
            for (LiveArea area : liveAreas.values()) {
                if (area.status == AreaStatus.JAMMED) {
                    area.jammedMinutes += deltaMins;
                } else if (area.remainingVolume > 0 && area.actualStaff > 0 && area.effectivePph > 0) {
                    double processed = (area.actualStaff * area.effectivePph / 60.0) * deltaMins;
                    area.remainingVolume = Math.max(0.0, area.remainingVolume - processed);
                }
                totalLeft += area.remainingVolume;
            }

            boolean completed = nextMinute >= activeShift.getPlannedDurationMins() || totalLeft <= 0.0;
            if (completed) {
                activeShift.setStatus("COMPLETED");
                logEvent(null, "SHIFT_COMPLETED",
                        String.format("Sort completed at minute %d with %,d packages remaining.",
                                nextMinute, (int) Math.ceil(totalLeft)));
            }

            activeShift = shiftRepository.save(activeShift);

            boolean shouldSnapshot = completed || (nextMinute - lastSnapshotMinute >= SNAPSHOT_INTERVAL_MINS);
            if (shouldSnapshot) {
                lastSnapshotMinute = nextMinute;
            }

            evaluatePersistAndBroadcast(shouldSnapshot);
        }
    }

    public ShiftTickPayload controlShift(Long shiftId, String command, Integer speed) {
        synchronized (lock) {
            requireActiveShift(shiftId);

            switch (command.toUpperCase()) {
                case "PAUSE" -> {
                    activeShift.setStatus("PAUSED");
                    logEvent(null, "SHIFT_PAUSED", "Simulation paused.");
                }
                case "RESUME" -> {
                    if (!"COMPLETED".equals(activeShift.getStatus())) {
                        activeShift.setStatus("RUNNING");
                        logEvent(null, "SHIFT_RESUMED", "Simulation resumed.");
                    }
                }
                case "COMPLETE" -> {
                    activeShift.setStatus("COMPLETED");
                    logEvent(null, "SHIFT_COMPLETED", "Shift manually ended by manager.");
                }
                case "SET_SPEED" -> {
                    int clamped = Math.max(1, Math.min(speed == null ? 1 : speed, 10));
                    this.ticksPerSecond = clamped;
                }
                default -> throw new IllegalArgumentException("Unknown control command: " + command);
            }

            activeShift = shiftRepository.save(activeShift);
            return evaluatePersistAndBroadcast("COMPLETE".equalsIgnoreCase(command));
        }
    }

    /**
     * Injects or clears a live floor disruption from the Chaos Panel.
     */
    public ShiftTickPayload injectChaos(Long shiftId, String type, String areaCode, Integer magnitude) {
        synchronized (lock) {
            requireActiveShift(shiftId);

            switch (type.toUpperCase()) {
                case "BELT_JAM" -> {
                    LiveArea area = requireArea(areaCode);
                    area.status = AreaStatus.JAMMED;
                    area.effectivePph = 0;
                    logEvent(area.workArea, "BELT_JAM", area.workArea.getDisplayName() + " jammed — throughput stalled.");
                }
                case "CLEAR_JAM" -> {
                    LiveArea area = requireArea(areaCode);
                    area.status = AreaStatus.RUNNING;
                    area.effectivePph = area.workArea.getDefaultTargetPph();
                    area.jammedMinutes = 0;
                    logEvent(area.workArea, "JAM_CLEARED", area.workArea.getDisplayName() + " jam cleared — back to target PPH.");
                }
                case "VOLUME_DROP" -> {
                    int pct = magnitude != null ? Math.max(1, Math.min(magnitude, 90)) : 15;
                    double multiplier = (100.0 - pct) / 100.0;
                    if (areaCode != null && !areaCode.isBlank()) {
                        LiveArea area = requireArea(areaCode);
                        area.remainingVolume *= multiplier;
                        logEvent(area.workArea, "VOLUME_DROP",
                                String.format("%s volume dropped by %d%%.", area.workArea.getDisplayName(), pct));
                    } else {
                        for (LiveArea area : liveAreas.values()) {
                            area.remainingVolume *= multiplier;
                        }
                        logEvent(null, "VOLUME_DROP", String.format("Facility-wide volume dropped by %d%%.", pct));
                    }
                }
                case "VOLUME_SPIKE" -> {
                    LiveArea area = requireArea(areaCode);
                    int extraPkgs = magnitude != null && magnitude > 0 ? magnitude : 1500;
                    area.remainingVolume += extraPkgs;
                    logEvent(area.workArea, "VOLUME_SPIKE",
                            String.format("%s received volume spike (+%,d pkgs).", area.workArea.getDisplayName(), extraPkgs));
                }
                case "THROUGHPUT_DIP" -> {
                    LiveArea area = requireArea(areaCode);
                    int dipPct = magnitude != null ? Math.max(5, Math.min(magnitude, 80)) : 30;
                    area.effectivePph = Math.max(10, (int) Math.round(area.effectivePph * (100.0 - dipPct) / 100.0));
                    logEvent(area.workArea, "THROUGHPUT_DIP",
                            String.format("%s PPH dipped %d%% to %d PPH.", area.workArea.getDisplayName(), dipPct, area.effectivePph));
                }
                case "STAFF_DECREASE" -> {
                    LiveArea area = requireArea(areaCode);
                    int lost = magnitude != null && magnitude > 0 ? magnitude : 2;
                    int actualLost = Math.min(lost, area.actualStaff);
                    area.actualStaff -= actualLost;
                    logEvent(area.workArea, "STAFF_DECREASE",
                            String.format("%s lost %d PH (now %d PH).", area.workArea.getDisplayName(), actualLost, area.actualStaff));
                }
                default -> throw new IllegalArgumentException("Unknown chaos event: " + type);
            }

            return evaluatePersistAndBroadcast(true);
        }
    }

    /**
     * Closed-loop manager action: executes a Reallocate or Cut Labor button click.
     */
    public ShiftTickPayload applyAction(Long shiftId, String action, String fromAreaCode, String toAreaCode, int count) {
        synchronized (lock) {
            requireActiveShift(shiftId);
            if (count <= 0) {
                throw new IllegalArgumentException("Headcount must be positive.");
            }

            switch (action.toUpperCase()) {
                case "REALLOCATE" -> {
                    LiveArea from = requireArea(fromAreaCode);
                    LiveArea to = requireArea(toAreaCode);
                    int moved = Math.min(count, from.actualStaff);
                    from.actualStaff -= moved;
                    to.actualStaff += moved;
                    logEvent(to.workArea, "REALLOCATION_APPLIED",
                            String.format("Moved %d PH from %s to %s.", moved, from.workArea.getDisplayName(), to.workArea.getDisplayName()));
                }
                case "CUT_LABOR" -> {
                    ShiftEvaluation current = evaluateCurrentState();
                    List<AreaEvaluation> surplusAreas = current.areas().stream()
                            .filter(a -> a.variance() > 0)
                            .sorted(Comparator.comparingInt(AreaEvaluation::variance).reversed())
                            .toList();

                    int remainingToCut = count;
                    for (AreaEvaluation eval : surplusAreas) {
                        if (remainingToCut <= 0) break;
                        LiveArea area = liveAreas.get(eval.code());
                        int cutHere = Math.min(remainingToCut, Math.min(eval.variance(), area.actualStaff));
                        area.actualStaff -= cutHere;
                        remainingToCut -= cutHere;
                    }

                    int actualCut = count - remainingToCut;
                    logEvent(null, "LABOR_CUT_APPLIED",
                            String.format("Cut %d surplus PH to protect TLH.", actualCut));
                }
                default -> throw new IllegalArgumentException("Unknown manager action: " + action);
            }

            return evaluatePersistAndBroadcast(true);
        }
    }

    public Optional<ShiftTickPayload> getCurrentState() {
        synchronized (lock) {
            return Optional.ofNullable(latestPayload);
        }
    }

    private ShiftEvaluation evaluateCurrentState() {
        int elapsed = activeShift.getElapsedSimMins();
        int remaining = Math.max(0, activeShift.getPlannedDurationMins() - elapsed);

        List<AreaState> areaStates = liveAreas.values().stream()
                .map(LiveArea::toAreaState)
                .toList();

        return pacingEngine.evaluate(elapsed, remaining, areaStates);
    }

    private ShiftTickPayload evaluatePersistAndBroadcast(boolean persistSnapshot) {
        ShiftEvaluation evaluation = evaluateCurrentState();

        if (persistSnapshot) {
            List<AreaSnapshot> snapshots = new ArrayList<>();
            for (AreaEvaluation eval : evaluation.areas()) {
                WorkArea workArea = liveAreas.get(eval.code()).workArea;
                snapshots.add(new AreaSnapshot(
                        activeShift,
                        workArea,
                        evaluation.simMinute(),
                        eval.remainingVolume(),
                        eval.actualStaff(),
                        eval.requiredStaff(),
                        eval.effectivePph(),
                        eval.status().name(),
                        eval.jammedMinutes()
                ));
            }
            snapshotRepository.saveAll(snapshots);
        }

        ShiftTickPayload payload = new ShiftTickPayload(
                activeShift.getId(),
                activeShift.getStatus(),
                ticksPerSecond,
                evaluation
        );
        this.latestPayload = payload;

        // Broadcast to both shift-specific and active topics
        messagingTemplate.convertAndSend("/topic/shifts/" + activeShift.getId(), payload);
        messagingTemplate.convertAndSend("/topic/shifts/active", payload);
        return payload;
    }

    private void logEvent(WorkArea workArea, String eventType, String summary) {
        eventRepository.save(new ShiftEvent(
                activeShift,
                workArea,
                activeShift.getElapsedSimMins(),
                eventType,
                summary
        ));
    }

    private void requireActiveShift(Long shiftId) {
        if (activeShift == null || !activeShift.getId().equals(shiftId)) {
            throw new IllegalArgumentException("Shift " + shiftId + " is not the active shift.");
        }
    }

    private LiveArea requireArea(String areaCode) {
        LiveArea area = liveAreas.get(areaCode);
        if (area == null) {
            throw new IllegalArgumentException("Unknown work area: " + areaCode);
        }
        return area;
    }

    private static class LiveArea {
        final WorkArea workArea;
        double remainingVolume;
        int actualStaff;
        int effectivePph;
        AreaStatus status;
        int jammedMinutes;

        LiveArea(WorkArea workArea, int initialVolume, int initialStaff) {
            this.workArea = workArea;
            this.remainingVolume = initialVolume;
            this.actualStaff = initialStaff;
            this.effectivePph = workArea.getDefaultTargetPph();
            this.status = AreaStatus.RUNNING;
            this.jammedMinutes = 0;
        }

        AreaState toAreaState() {
            return new AreaState(
                    workArea.getCode(),
                    workArea.getDisplayName(),
                    workArea.getCategory(),
                    (int) Math.ceil(remainingVolume),
                    actualStaff,
                    workArea.getDefaultTargetPph(),
                    effectivePph,
                    status,
                    jammedMinutes
            );
        }
    }
}
