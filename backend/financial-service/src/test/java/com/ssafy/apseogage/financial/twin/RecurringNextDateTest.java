package com.ssafy.apseogage.financial.twin;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.twin.domain.RecurringNextDate;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** S15P21A308-492 — 반복 패턴의 다음 발생일은 조회 안내용이며 당일을 포함한다. */
class RecurringNextDateTest {
	/** 2026-09-16 00:00 KST. UTC 로는 전날 15시라 KST 변환을 빠뜨리면 하루가 어긋난다. */
	private static final Instant AS_OF = Instant.parse("2026-09-15T15:00:00Z");

	@Test
	@DisplayName("이번 달 발생일이 아직 안 지났으면 이번 달, 지났으면 다음 달")
	void monthlyPicksThisOrNextMonth() {
		assertThat(RecurringNextDate.next("MONTHLY", 1, 25, null, null, AS_OF)).isEqualTo(LocalDate.of(2026, 9, 25));
		assertThat(RecurringNextDate.next("MONTHLY", 1, 5, null, null, AS_OF)).isEqualTo(LocalDate.of(2026, 10, 5));
	}

	@Test
	@DisplayName("기준일 당일은 아직 예정이므로 포함한다 (PlannedCashProjector 와 같은 규칙)")
	void todayCountsAsUpcoming() {
		assertThat(RecurringNextDate.next("MONTHLY", 1, 16, null, null, AS_OF)).isEqualTo(LocalDate.of(2026, 9, 16));
	}

	@Test
	@DisplayName("말일 초과 일자는 그 달의 마지막 날로 당긴다")
	void clampsDayToMonthLength() {
		var november = Instant.parse("2026-11-09T15:00:00Z");
		assertThat(RecurringNextDate.next("MONTHLY", 1, 31, null, null, november)).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	@DisplayName("2개월 간격은 시작 월에 맞춰 건너뛴다")
	void honoursIntervalFromEffectiveFrom() {
		var from = LocalDate.of(2026, 8, 10);
		// 8월 시작 · 2개월 간격 → 8, 10, 12월. 9월 16일 기준 다음은 10월 10일.
		assertThat(RecurringNextDate.next("MONTHLY", 2, 10, from, null, AS_OF)).isEqualTo(LocalDate.of(2026, 10, 10));
	}

	@Test
	@DisplayName("시작 전·종료 후는 내지 않는다")
	void respectsEffectiveRange() {
		assertThat(RecurringNextDate.next("MONTHLY", 1, 25, LocalDate.of(2026, 11, 1), null, AS_OF))
				.isEqualTo(LocalDate.of(2026, 11, 25));
		assertThat(RecurringNextDate.next("MONTHLY", 1, 25, null, LocalDate.of(2026, 9, 20), AS_OF)).isNull();
	}

	@Test
	@DisplayName("월 주기가 아니거나 발생일이 없으면 지어내지 않고 null")
	void unknownShapesStayNull() {
		assertThat(RecurringNextDate.next("WEEKLY", 1, 25, null, null, AS_OF)).isNull();
		assertThat(RecurringNextDate.next("BUSINESS_DAY", 1, null, null, null, AS_OF)).isNull();
		assertThat(RecurringNextDate.next("MONTHLY", 1, null, null, null, AS_OF)).isNull();
		assertThat(RecurringNextDate.next("MONTHLY", 0, 25, null, null, AS_OF)).isNull();
		assertThat(RecurringNextDate.next("MONTHLY", 1, 25, null, null, null)).isNull();
	}
}
