package com.opspacing.backend.api;

import com.opspacing.backend.ai.ClaudeDebriefService;
import com.opspacing.backend.ai.DebriefDtos.DebriefInput;
import com.opspacing.backend.ai.DebriefDtos.EventInput;
import com.opspacing.backend.ai.DebriefDtos.ShiftDebriefResponse;
import com.opspacing.backend.ai.DebriefDtos.SnapshotInput;
import com.opspacing.backend.api.ShiftDtos.*;
import com.opspacing.backend.persistence.repository.AreaSnapshotRepository;
import com.opspacing.backend.persistence.repository.ShiftEventRepository;
import com.opspacing.backend.persistence.repository.ShiftRepository;
import com.opspacing.backend.simulation.ShiftTickPayload;
import com.opspacing.backend.simulation.SimulationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shifts")
@CrossOrigin(originPatterns = "*")
public class ShiftController {

    private final SimulationService simulationService;
    private final ShiftRepository shiftRepository;
    private final AreaSnapshotRepository snapshotRepository;
    private final ShiftEventRepository eventRepository;
    private final ClaudeDebriefService claudeDebriefService;

    public ShiftController(
            SimulationService simulationService,
            ShiftRepository shiftRepository,
            AreaSnapshotRepository snapshotRepository,
            ShiftEventRepository eventRepository,
            ClaudeDebriefService claudeDebriefService
    ) {
        this.simulationService = simulationService;
        this.shiftRepository = shiftRepository;
        this.snapshotRepository = snapshotRepository;
        this.eventRepository = eventRepository;
        this.claudeDebriefService = claudeDebriefService;
    }

    @PostMapping
    public ShiftTickPayload startShift(@Valid @RequestBody StartShiftRequest request) {
        return simulationService.startNewShift(request.initialStaff(), request.totalVolume());
    }

    @GetMapping("/active")
    public ResponseEntity<ShiftTickPayload> getActiveShift() {
        return simulationService.getCurrentState()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{id}/control")
    public ShiftTickPayload controlShift(
            @PathVariable Long id,
            @Valid @RequestBody ControlShiftRequest request
    ) {
        return simulationService.controlShift(id, request.command(), request.ticksPerSecond());
    }

    @PostMapping("/{id}/chaos")
    public ShiftTickPayload injectChaos(
            @PathVariable Long id,
            @Valid @RequestBody ChaosRequest request
    ) {
        return simulationService.injectChaos(id, request.type(), request.areaCode(), request.magnitude());
    }

    @PostMapping("/{id}/actions/apply")
    public ShiftTickPayload applyAction(
            @PathVariable Long id,
            @Valid @RequestBody ApplyActionRequest request
    ) {
        return simulationService.applyAction(
                id,
                request.action(),
                request.fromArea(),
                request.toArea(),
                request.count()
        );
    }

    @GetMapping("/{id}/history")
    @Transactional(readOnly = true)
    public ShiftHistoryResponse getHistory(@PathVariable Long id) {
        if (!shiftRepository.existsById(id)) {
            throw new IllegalArgumentException("Shift " + id + " not found.");
        }

        List<SnapshotDto> snapshots = snapshotRepository
                .findByShiftIdOrderBySimMinuteAscWorkAreaIdAsc(id)
                .stream()
                .map(s -> new SnapshotDto(
                        s.getSimMinute(),
                        s.getWorkArea().getCode(),
                        s.getWorkArea().getDisplayName(),
                        s.getRemainingVolume(),
                        s.getActualStaff(),
                        s.getRequiredStaff(),
                        s.getEffectivePph(),
                        s.getAreaStatus(),
                        s.getJammedMins()
                ))
                .toList();

        List<EventDto> events = eventRepository
                .findByShiftIdOrderBySimMinuteAscIdAsc(id)
                .stream()
                .map(e -> new EventDto(
                        e.getId(),
                        e.getSimMinute(),
                        e.getWorkArea() != null ? e.getWorkArea().getCode() : null,
                        e.getEventType(),
                        e.getSummary(),
                        e.getCreatedAt()
                ))
                .toList();

        return new ShiftHistoryResponse(id, snapshots, events);
    }

    @PostMapping("/{id}/debrief")
    @Transactional(readOnly = true)
    public ShiftDebriefResponse generateDebrief(@PathVariable Long id) {
        var history = getHistory(id);

        var snapshots = history.snapshots().stream()
                .map(s -> new SnapshotInput(
                        s.simMinute(),
                        s.areaCode(),
                        s.areaName(),
                        s.remainingVolume(),
                        s.actualStaff(),
                        s.requiredStaff(),
                        s.effectivePph(),
                        s.areaStatus(),
                        s.jammedMins()
                ))
                .toList();

        var events = history.events().stream()
                .map(e -> new EventInput(
                        e.simMinute(),
                        e.areaCode(),
                        e.eventType(),
                        e.summary()
                ))
                .toList();

        return claudeDebriefService.generateDebrief(
                new DebriefInput(id, snapshots, events)
        );
    }
}
