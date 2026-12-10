package com.opspacing.backend.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public final class DebriefDtos {

    private DebriefDtos() {}

    public record SnapshotInput(
            int simMinute,
            String areaCode,
            String areaName,
            int remainingVolume,
            int actualStaff,
            int requiredStaff,
            int effectivePph,
            String areaStatus,
            int jammedMins
    ) {}

    public record EventInput(
            int simMinute,
            String areaCode,
            String eventType,
            String summary
    ) {}

    public record DebriefInput(
            Long shiftId,
            List<SnapshotInput> snapshots,
            List<EventInput> events
    ) {}

    public record ShiftDebriefResponse(
            Long shiftId,
            String source,
            String model,
            String generatedAt,
            String performanceGrade,
            String headline,
            String executiveSummary,
            List<String> keyBottlenecks,
            List<String> staffingOpportunities,
            List<String> nextShiftActions
    ) {}

    public record ClaudeMessage(String role, String content) {}

    public record ClaudeApiRequest(
            String model,
            @JsonProperty("max_tokens") int maxTokens,
            String system,
            List<ClaudeMessage> messages
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ContentBlock(String type, String text) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ClaudeApiResponse(List<ContentBlock> content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ClaudeStructuredOutput(
            String performanceGrade,
            String headline,
            String executiveSummary,
            List<String> keyBottlenecks,
            List<String> staffingOpportunities,
            List<String> nextShiftActions
    ) {}
}
