package com.ssafy.apseogage.simulation.card.domain;

import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import static com.ssafy.apseogage.simulation.common.error.ErrorCode.*;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Input checks only: an empty issue list does not establish Twin/cost/Engine eligibility. */
public final class CardExecutionValidator {
    private CardExecutionValidator() {}

    /** Supplied by the trusted snapshot reader, never inferred from a draft's missing fields. */
    public enum InputOrigin { CURRENT, LEGACY }
    public record Issue(ErrorCode code, String field) {}

    public static List<Issue> validate(CardSnapshot card, YearMonth baseMonth, InputOrigin origin) {
        Objects.requireNonNull(card, "card");
        Objects.requireNonNull(baseMonth, "fixed Twin baseMonth");
        Objects.requireNonNull(origin, "verified input origin");
        if (!card.enabled()) return List.of();

        var issues = new LinkedHashSet<Issue>();
        var active = card.effects().stream().filter(e -> !Boolean.FALSE.equals(e.enabled())).toList();
        if (active.isEmpty()) issues.add(new Issue(INCOMPLETE_CARD_EXISTS, "effects"));
        else {
            try {
                // Validate a copy so disabled legacy values do not block execution; never rewrite the stored list.
                CardInputValidator.validateValues(card.toBuilder().effects(active).build());
            } catch (BusinessException ex) {
                issues.add(new Issue(ex.errorCode(), "card"));
            }
        }
        for (String field : CardInputValidator.missingFields(card)) {
            var code = origin == InputOrigin.LEGACY && legacyMetadata(field)
                    ? LEGACY_CARD_RECONFIRMATION_REQUIRED : INCOMPLETE_CARD_EXISTS;
            issues.add(new Issue(code, field));
        }
        if (card.allowedMonthStart() != null || card.allowedMonthEnd() != null) {
            // Legacy range/list precedence is unresolved. Do not silently discard a stored constraint.
            issues.add(new Issue(origin == InputOrigin.LEGACY ? LEGACY_CARD_RECONFIRMATION_REQUIRED
                    : INCOMPLETE_CARD_EXISTS, "allowedMonthRangeReview"));
        }
        var starts = checkRuns(card, baseMonth, issues);
        for (int i = 0; i < card.effects().size(); i++) {
            var effect = card.effects().get(i);
            if (!Boolean.FALSE.equals(effect.enabled())) checkPeriod(effect, i, starts, issues);
        }
        return List.copyOf(issues);
    }

    private static boolean legacyMetadata(String field) {
        if (Set.of("runDurationMonths", "scheduleMode").contains(field)) return true;
        int dot = field.indexOf('.');
        return field.startsWith("effects[") && dot >= 0 && Set.of("enabled", "effectRole", "direction",
                "valueOperation", "scope", "changeCause", "periodAnchor", "startOffsetMonths", "durationMonths",
                "rateBasis", "effectTypeReview", "unitReview").contains(field.substring(dot + 1));
    }

    private record Start(long offset, int index) {}

    private static List<Start> checkRuns(CardSnapshot card, YearMonth baseMonth, Set<Issue> issues) {
        var starts = new ArrayList<Start>();
        var seen = new HashSet<YearMonth>();
        var allowed = new HashSet<YearMonth>();
        for (var month : card.allowedMonths()) if (month.month() != null) allowed.add(month.month());
        Integer duration = card.runDurationMonths();
        boolean validDuration = duration != null && duration >= 1 && duration <= 12;
        if (duration != null && !validDuration) issues.add(new Issue(INVALID_EXECUTION_MONTHS, "runDurationMonths"));
        for (int i = 0; i < card.executionMonths().size(); i++) {
            var month = card.executionMonths().get(i).month();
            String field = "executionMonths[" + i + "].month";
            if (month == null) {
                issues.add(new Issue(INCOMPLETE_CARD_EXISTS, field));
                continue;
            }
            long offset = ChronoUnit.MONTHS.between(baseMonth, month);
            starts.add(new Start(offset, i));
            if (!seen.add(month) || offset < 0 || offset >= 12
                    || (validDuration && offset + duration > 12)
                    || ("AUTO_PLACED".equals(card.scheduleMode()) && !allowed.isEmpty() && !allowed.contains(month))) {
                issues.add(new Issue(INVALID_EXECUTION_MONTHS, field));
            }
        }
        starts.sort(Comparator.comparingLong(Start::offset));
        if (validDuration) {
            for (int i = 1; i < starts.size(); i++) {
                if (starts.get(i).offset() < starts.get(i - 1).offset() + duration) {
                    issues.add(new Issue(INVALID_EXECUTION_MONTHS, "executionMonths[" + starts.get(i).index() + "].month"));
                }
            }
        }
        return starts;
    }

    private static void checkPeriod(CardEffectSnapshot effect, int index, List<Start> starts, Set<Issue> issues) {
        Integer offset = effect.startOffsetMonth(), duration = effect.durationMonths();
        if (offset == null || duration == null || offset < 0 || duration < 1 || starts.isEmpty()) return;
        if (!"FIRST_EXECUTION".equals(effect.periodAnchor()) && !"EACH_EXECUTION".equals(effect.periodAnchor())) return;
        int count = "FIRST_EXECUTION".equals(effect.periodAnchor()) ? 1 : starts.size();
        for (int i = 0; i < count; i++) {
            // Long arithmetic avoids integer wraparound; no huge YearMonth.plusMonths or generated month lists.
            long from = starts.get(i).offset() + offset;
            if (from < 0 || from >= 12) {
                issues.add(new Issue(INVALID_EXECUTION_MONTHS, "effects[" + index + "].startOffsetMonths"));
            } else if (from + duration > 12) {
                issues.add(new Issue(INVALID_EXECUTION_MONTHS, "effects[" + index + "].durationMonths"));
            }
        }
    }
}
