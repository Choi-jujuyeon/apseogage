package com.ssafy.apseogage.simulation.card;

import static org.assertj.core.api.Assertions.*;
import com.ssafy.apseogage.simulation.card.domain.*;
import com.ssafy.apseogage.simulation.common.error.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class CardInputValidatorTest {
    static CardSnapshot card(CardEffectSnapshot effect) {
        return CardStorageServiceTest.input().toBuilder().effects(List.of(effect)).build();
    }
    static Stream<UnaryOperator<CardEffectSnapshot>> invalidInputs() {
        return Stream.of(
            e -> e.toBuilder().amount(-1L).build(),
            e -> e.toBuilder().durationMonths(0).build(),
            e -> e.toBuilder().startOffsetMonth(-1).build(),
            e -> e.toBuilder().rate(new BigDecimal("0.1")).build(),
            e -> e.toBuilder().inputMode("RANGE").valueType("RANGE").amount(null)
                    .minimumValue(new BigDecimal("1.5")).maximumValue(new BigDecimal("2")).build(),
            e -> e.toBuilder().inputMode("RANGE").valueType("RANGE").amount(null)
                    .minimumValue(new BigDecimal("20")).maximumValue(new BigDecimal("10")).build(),
            e -> e.toBuilder().effectType("RECURRING").recurrence("NONE").build(),
            e -> e.toBuilder().paymentTerms("{\"mode\":\"INSTALLMENT\",\"installmentMonths\":1,\"upfrontRate\":0}").build(),
            e -> e.toBuilder().paymentTerms("{\"mode\":\"LUMP_SUM\",\"installmentMonths\":1,\"upfrontRate\":0.5}").build(),
            e -> e.toBuilder().paymentTerms("{\"mode\":\"INSTALLMENT\",\"installmentMonths\":3,\"upfrontRate\":1}").build()
        );
    }
    @ParameterizedTest @MethodSource("invalidInputs")
    void rejectsInvalidNumbersAndPaymentCombinations(UnaryOperator<CardEffectSnapshot> mutation) {
        assertThatThrownBy(() -> CardInputValidator.prepare(card(mutation.apply(CardStorageServiceTest.direct()))))
                .isInstanceOfSatisfying(BusinessException.class,e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }
    @Test void incompletePaymentCannotBecomeReady() {
        var input=card(CardStorageServiceTest.direct().toBuilder().paymentTerms("{}").build());
        assertThat(CardInputValidator.prepare(input).status()).isEqualTo("INCOMPLETE");
        assertThat(CardInputValidator.missingFields(input)).contains("effects[0].paymentTerms");
    }
    @Test void disabledEffectRetainsUnconfirmedValuesWithoutBlockingOtherEffect() {
        var direct=CardStorageServiceTest.direct();
        var disabled=CardStorageServiceTest.butterfly().toBuilder().rate(null).durationMonths(null).build();
        var prepared=CardInputValidator.prepare(card(direct).toBuilder().effects(List.of(direct,disabled)).build());
        assertThat(prepared.status()).isEqualTo("READY");
        assertThat(prepared.effects().get(1).rate()).isNull();
    }
    @Test void enabledButterflyRequiresCorrectBasisAndSingleExecutionAnchor() {
        var invalid=CardStorageServiceTest.butterfly().toBuilder().enabled(true).periodAnchor("EACH_EXECUTION").build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(invalid))).isInstanceOf(BusinessException.class);
        var invalidBasis=CardStorageServiceTest.butterfly().toBuilder().enabled(true).effectType("SALES_RATE")
                .rateBasis("BASELINE_OPERATING_EXPENSE").build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(invalidBasis))).isInstanceOf(BusinessException.class);
    }
    @Test void advancedRangeStaysExplicitAndIncomplete() {
        var effect=CardStorageServiceTest.direct().toBuilder().inputMode("RANGE").valueType("RANGE").amount(null)
                .minimumValue(new BigDecimal("15000")).maximumValue(new BigDecimal("25000")).build();
        var result=CardInputValidator.prepare(card(effect));
        assertThat(result.status()).isEqualTo("INCOMPLETE");
        assertThat(result.effects().getFirst().amount()).isNull();
        assertThat(result.effects().getFirst().minimumValue()).isEqualByComparingTo("15000");
    }
    @Test void precisionCannotBeSilentlyRoundedByNumericColumn() {
        var effect=CardStorageServiceTest.butterfly().toBuilder().rate(new BigDecimal("0.1234567")).build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(effect))).isInstanceOf(BusinessException.class);
    }
    @Test void automaticPlacementMustStayInsideAllowedMonths() {
        var input=card(CardStorageServiceTest.direct()).toBuilder().scheduleMode("AUTO_PLACED")
                .allowedMonths(List.of(new CardSnapshot.AllowedMonth(java.time.YearMonth.of(2026,11),null))).build();
        assertThatThrownBy(() -> CardInputValidator.prepare(input)).isInstanceOf(BusinessException.class);
    }
    @Test void rateEffectCannotCarryMoneyAndMoneyEffectCannotCarryRate() {
        var moneyAsRate=CardStorageServiceTest.direct().toBuilder().effectType("COST_RATE").build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(moneyAsRate))).isInstanceOf(BusinessException.class);
        var rateAsMoney=CardStorageServiceTest.direct().toBuilder().amount(null).unit("RATE").valueType("RATE")
                .rate(new BigDecimal("0.10")).rateBasis("BASELINE_REVENUE").build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(rateAsMoney))).isInstanceOf(BusinessException.class);
    }
    @Test void oneTimeAndRateEffectsCannotRepeatAgainThroughRecurrence() {
        var oneTime=CardStorageServiceTest.direct().toBuilder().recurrence("MONTHLY").build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(oneTime))).isInstanceOf(BusinessException.class);
        var rate=CardStorageServiceTest.butterfly().toBuilder().enabled(true).recurrence("WEEKLY").build();
        assertThatThrownBy(() -> CardInputValidator.prepare(card(rate))).isInstanceOf(BusinessException.class);
    }
}
