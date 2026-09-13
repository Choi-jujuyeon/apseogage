package com.ssafy.apseogage.simulation.card;

import static org.assertj.core.api.Assertions.*;
import com.ssafy.apseogage.simulation.card.domain.*;
import com.ssafy.apseogage.simulation.card.domain.CardExecutionValidator.InputOrigin;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CardExecutionValidatorTest {
    static final YearMonth BASE = YearMonth.of(2026, 9);

    static CardSnapshot card() { return CardStorageServiceTest.input(); }
    static CardSnapshot.ExecutionMonth month(int year, int month) {
        return new CardSnapshot.ExecutionMonth(YearMonth.of(year, month), "USER_SELECTED", true, null, null, 0, null);
    }
    static List<CardExecutionValidator.Issue> check(CardSnapshot card) {
        return CardExecutionValidator.validate(card, BASE, InputOrigin.CURRENT);
    }
    static void has(List<CardExecutionValidator.Issue> issues, String code, String field) {
        assertThat(issues).anySatisfy(issue -> {
            assertThat(issue.code().name()).isEqualTo(code);
            assertThat(issue.field()).isEqualTo(field);
        });
    }

    @Test void absentAmountBlocksButExplicitConfirmedZeroSurvives() {
        var empty = card().toBuilder().effects(List.of(CardStorageServiceTest.direct().toBuilder().amount(null).build())).build();
        has(check(empty), "INCOMPLETE_CARD_EXISTS", "effects[0].value");
        assertThat(CardInputValidator.prepare(empty).status()).isEqualTo("INCOMPLETE");
        var zero = empty.toBuilder().effects(List.of(empty.effects().getFirst().toBuilder().amount(0L).build())).build();
        assertThat(check(zero)).isEmpty();
        assertThat(zero.effects().getFirst().amount()).isZero();
    }

    @Test void enabledButterflyNeedsRateBasisPeriodAndConfirmation() {
        var incomplete = CardStorageServiceTest.butterfly().toBuilder().enabled(true).rate(null).rateBasis(null)
                .startOffsetMonth(null).durationMonths(null).userConfirmed(false).build();
        var issues = check(card().toBuilder().userConfirmed(false)
                .effects(List.of(CardStorageServiceTest.direct(), incomplete)).build());
        for (String field : List.of("confirmedByUser", "effects[1].value", "effects[1].rateBasis",
                "effects[1].startOffsetMonths", "effects[1].durationMonths", "effects[1].confirmedByUser")) {
            has(issues, "INCOMPLETE_CARD_EXISTS", field);
        }
    }

    @Test void disabledValuesArePreservedAndDoNotBlockOrShiftIssueIndices() {
        var disabled = CardStorageServiceTest.butterfly().toBuilder().enabled(false).rate(null)
                .durationMonths(Integer.MAX_VALUE).build();
        var active = CardStorageServiceTest.direct().toBuilder().amount(null).build();
        var input = card().toBuilder().effects(List.of(disabled, active)).build();
        has(check(input), "INCOMPLETE_CARD_EXISTS", "effects[1].value");
        assertThat(check(input)).noneMatch(issue -> issue.field().startsWith("effects[0]"));
        assertThat(input.effects().getFirst()).isEqualTo(disabled);
        assertThat(check(input.toBuilder().enabled(false).build())).isEmpty();
    }

    @Test void unselectedEffectDoesNotBecomeActiveAndAllDisabledHasNoExecutableEffect() {
        var effect = CardStorageServiceTest.direct().toBuilder().enabled(null).build();
        has(check(card().toBuilder().effects(List.of(effect)).build()), "INCOMPLETE_CARD_EXISTS", "effects[0].enabled");
        has(check(card().toBuilder().effects(List.of(effect.toBuilder().enabled(false).build())).build()),
                "INCOMPLETE_CARD_EXISTS", "effects");
    }

    @Test void missingScheduleIsStillSavedWithoutDefaultingToOneMonth() {
        var input = card().toBuilder().runDurationMonths(null).executionMonths(List.of()).build();
        assertThat(CardInputValidator.prepare(input).runDurationMonths()).isNull();
        has(check(input), "INCOMPLETE_CARD_EXISTS", "runDurationMonths");
        has(check(input), "INCOMPLETE_CARD_EXISTS", "executionMonths");
    }

    @Test void repeatedStartsAndOverlappingRunsAreRejectedWithoutMovingLockedInput() {
        var starts = List.of(month(2026, 10), month(2026, 11));
        var input = card().toBuilder().locked(true).runDurationMonths(2).executionMonths(starts).build();
        has(check(input), "INVALID_EXECUTION_MONTHS", "executionMonths[1].month");
        assertThat(input.executionMonths()).isEqualTo(starts);
        assertThat(input.locked()).isTrue();
        has(check(input.toBuilder().runDurationMonths(1).executionMonths(List.of(starts.getFirst(), starts.getFirst())).build()),
                "INVALID_EXECUTION_MONTHS", "executionMonths[1].month");
    }

    @Test void adjacentAndNonContiguousRunsAcrossYearRemainValidInOriginalOrder() {
        var input = card().toBuilder().runDurationMonths(2)
                .executionMonths(List.of(month(2027, 1), month(2026, 10), month(2026, 12))).build();
        // December-January and January-February overlap even when the input is unsorted.
        has(check(input), "INVALID_EXECUTION_MONTHS", "executionMonths[0].month");
        var valid = input.toBuilder().executionMonths(List.of(month(2027, 1), month(2026, 10))).build();
        assertThat(check(valid)).isEmpty();
        assertThat(valid.executionMonths()).extracting(CardSnapshot.ExecutionMonth::month)
                .containsExactly(YearMonth.of(2027, 1), YearMonth.of(2026, 10));
        assertThat(check(valid.toBuilder().executionMonths(List.of(month(2026, 10), month(2026, 12))).build())).isEmpty();
    }

    @Test void horizonIncludesExactlyTwelveMonthsAndChecksEntireRun() {
        var last = card().toBuilder().executionMonths(List.of(month(2027, 8))).build();
        assertThat(check(last)).isEmpty();
        has(check(last.toBuilder().runDurationMonths(2).build()), "INVALID_EXECUTION_MONTHS", "executionMonths[0].month");
        has(check(last.toBuilder().executionMonths(List.of(month(2027, 9))).build()),
                "INVALID_EXECUTION_MONTHS", "executionMonths[0].month");
        has(check(last.toBuilder().executionMonths(List.of(month(2026, 8))).build()),
                "INVALID_EXECUTION_MONTHS", "executionMonths[0].month");
    }

    @Test void firstExecutionAnchorUsesEarliestStartOnlyAndEffectMustFitHorizon() {
        var effect = CardStorageServiceTest.butterfly().toBuilder().enabled(true).startOffsetMonth(1).durationMonths(3).build();
        var input = card().toBuilder().executionMonths(List.of(month(2027, 8), month(2026, 10)))
                .effects(List.of(CardStorageServiceTest.direct(), effect)).build();
        assertThat(check(input)).isEmpty(); // Earliest October -> November-January once; not September-November 2027.
        var tooLong = effect.toBuilder().durationMonths(11).build();
        has(check(input.toBuilder().effects(List.of(tooLong)).build()), "INVALID_EXECUTION_MONTHS", "effects[0].durationMonths");
    }

    @ParameterizedTest @ValueSource(ints = {1, Integer.MAX_VALUE})
    void eachExecutionEffectOffsetCannotEscapeHorizonOrOverflow(int offset) {
        var effect = CardStorageServiceTest.direct().toBuilder().startOffsetMonth(offset).build();
        var input = card().toBuilder().executionMonths(List.of(month(2026, 10), month(2027, 8)))
                .effects(List.of(effect)).build();
        has(check(input), "INVALID_EXECUTION_MONTHS", "effects[0].startOffsetMonths");
    }

    @Test void automaticPlacementRequiresAllowedStartAndUserConfirmation() {
        var input = card().toBuilder().scheduleMode("AUTO_PLACED")
                .allowedMonths(List.of(new CardSnapshot.AllowedMonth(YearMonth.of(2026, 10), null))).build();
        has(check(input), "INVALID_EXECUTION_MONTHS", "executionMonths[1].month");
        var unconfirmed = new CardSnapshot.ExecutionMonth(YearMonth.of(2026, 10), "AUTO_PLACED", false, null, null, 0, null);
        has(check(input.toBuilder().executionMonths(List.of(unconfirmed)).build()),
                "INCOMPLETE_CARD_EXISTS", "executionMonths[0].confirmed");
    }

    @Test void missingLegacyMetadataIsNotInferredFromCurrentDraft() {
        var effect = CardStorageServiceTest.butterfly().toBuilder().enabled(true).rateBasis(null).periodAnchor(null).build();
        var input = card().toBuilder().effects(List.of(effect)).build();
        has(check(input), "INCOMPLETE_CARD_EXISTS", "effects[0].rateBasis");
        var legacy = CardExecutionValidator.validate(input, BASE, InputOrigin.LEGACY);
        has(legacy, "LEGACY_CARD_RECONFIRMATION_REQUIRED", "effects[0].rateBasis");
        has(legacy, "LEGACY_CARD_RECONFIRMATION_REQUIRED", "effects[0].periodAnchor");
        assertThat(input.effects().getFirst().rateBasis()).isNull();
    }

    @Test void storageNumberRulesStillApplyAndUnresolvedScopesRemainIncomplete() {
        var negative = CardStorageServiceTest.direct().toBuilder().amount(-1L).build();
        has(check(card().toBuilder().effects(List.of(negative)).build()), "VALIDATION_ERROR", "card");
        var unresolved = CardStorageServiceTest.butterfly().toBuilder().enabled(true).scopeType("COST_ITEM")
                .scopeReferenceKey("cost_material").rateBasis("BASELINE_COST_ITEM").build();
        has(check(card().toBuilder().effects(List.of(unresolved)).build()), "INCOMPLETE_CARD_EXISTS", "effects[0].scopeResolutionReview");
    }

    @Test void storedRangeIsNotSilentlyOverriddenByNewAllowedMonthList() {
        var input = card().toBuilder().scheduleMode("AUTO_PLACED")
                .allowedMonthStart(java.time.LocalDate.of(2026, 11, 1))
                .allowedMonthEnd(java.time.LocalDate.of(2026, 11, 30))
                .allowedMonths(List.of(new CardSnapshot.AllowedMonth(YearMonth.of(2026, 10), null),
                        new CardSnapshot.AllowedMonth(YearMonth.of(2026, 12), null))).build();
        has(check(input), "INCOMPLETE_CARD_EXISTS", "allowedMonthRangeReview");
        has(CardExecutionValidator.validate(input, BASE, InputOrigin.LEGACY),
                "LEGACY_CARD_RECONFIRMATION_REQUIRED", "allowedMonthRangeReview");
    }

    @Test void malformedEffectTypeReturnsIssuesInsteadOfCrashingMissingFieldCheck() {
        var input = card().toBuilder().effects(List.of(CardStorageServiceTest.direct().toBuilder().effectType(null).build())).build();
        has(check(input), "VALIDATION_ERROR", "card");
    }
}
