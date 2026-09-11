package com.ssafy.apseogage.financial.datasource.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link CollectionGap} 유도 고정. */
class CollectionGapTest {

	/** 수집 기준일 2026-09-10 의 36개월 하한. */
	private static final LocalDate LOWER_BOUND = LocalDate.of(2023, 9, 10);

	@Test
	@DisplayName("자료가 하한보다 늦게 시작하면 그 앞이 PROVIDER_LIMIT 이다")
	void providerLimitCoversTheMissingHead() {
		CollectionGap gap = CollectionGap.providerLimit(LOWER_BOUND, LocalDate.of(2025, 9, 1));

		assertThat(gap).isNotNull();
		assertThat(gap.from()).isEqualTo(LOWER_BOUND);
		// 실제 시작일 자체는 확보한 날이므로 gap 에 포함하지 않는다.
		assertThat(gap.to()).isEqualTo(LocalDate.of(2025, 8, 31));
		assertThat(gap.reason()).isEqualTo(GapReason.PROVIDER_LIMIT);
	}

	@Test
	@DisplayName("하한부터 자료가 있으면 gap 이 없다")
	void noGapWhenCoverageStartsAtLowerBound() {
		assertThat(CollectionGap.providerLimit(LOWER_BOUND, LOWER_BOUND)).isNull();
	}

	@Test
	@DisplayName("자료가 하한보다 이르면 gap 이 없다")
	void noGapWhenCoverageStartsEarlier() {
		assertThat(CollectionGap.providerLimit(LOWER_BOUND, LocalDate.of(2022, 1, 1))).isNull();
	}

	@Test
	@DisplayName("자료가 0건이면 PROVIDER_LIMIT 을 만들지 않는다 — 실패인지 무거래인지 모른다")
	void noProviderLimitWhenCoverageUnknown() {
		assertThat(CollectionGap.providerLimit(LOWER_BOUND, null)).isNull();
	}

	@Test
	@DisplayName("실패 구간은 CONNECTION_FAILED 다")
	void connectionFailedGap() {
		CollectionGap gap = CollectionGap.connectionFailed(
				LocalDate.of(2025, 9, 1), LocalDate.of(2026, 9, 4));

		assertThat(gap.reason()).isEqualTo(GapReason.CONNECTION_FAILED);
	}

	@Test
	@DisplayName("하루짜리 구간은 from 과 to 가 같다 — 양끝 포함이다")
	void singleDayGap() {
		LocalDate day = LocalDate.of(2026, 3, 2);

		assertThat(CollectionGap.connectionFailed(day, day).to()).isEqualTo(day);
	}

	@Test
	@DisplayName("뒤집힌 구간은 만들 수 없다 — 유도 버그를 값 생성 시점에 잡는다")
	void invertedRangeIsRejected() {
		assertThatThrownBy(() -> CollectionGap.connectionFailed(
				LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 1)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("GapReason 에는 NO_SOURCE_DATA 가 없다 — opened_at 이 없어 판정할 수 없다 (OI-029)")
	void noSourceDataIsNotAvailableYet() {
		assertThat(GapReason.values())
				.containsExactlyInAnyOrder(GapReason.PROVIDER_LIMIT, GapReason.CONNECTION_FAILED);
	}
}
