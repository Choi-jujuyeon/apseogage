package com.ssafy.apseogage.simulation.card.domain;

import java.time.*;
import java.util.List;
import lombok.Builder;

/** Internal storage snapshot, using explicit database codes. Never a public HTTP DTO. */
@Builder(toBuilder = true)
public record CardSnapshot(
        String cardId,
        String presetId,
        String category,
        String kind,
        String actionType,
        String title,
        String status,
        String source,
        boolean locked,
        boolean enabled,
        boolean userConfirmed,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String scheduleMode,
        String creationMethod,
        String aiImpactSummary,
        String aiSummaryStatus,
        LocalDate allowedMonthStart,
        LocalDate allowedMonthEnd,
        String guidanceSnapshot,
        Integer runDurationMonths,
        List<CardEffectSnapshot> effects, List<ExecutionMonth> executionMonths, List<AllowedMonth> allowedMonths) {
    public CardSnapshot {
        effects = effects == null ? List.of() : List.copyOf(effects);
        executionMonths = executionMonths == null ? List.of() : List.copyOf(executionMonths);
        allowedMonths = allowedMonths == null ? List.of() : List.copyOf(allowedMonths);
    }
    public record ExecutionMonth(YearMonth month, String selectionSource, boolean confirmed,
            OffsetDateTime confirmedAt, String placementReason, int displayOrder, OffsetDateTime createdAt) {}
    public record AllowedMonth(YearMonth month, OffsetDateTime createdAt) {}
}
