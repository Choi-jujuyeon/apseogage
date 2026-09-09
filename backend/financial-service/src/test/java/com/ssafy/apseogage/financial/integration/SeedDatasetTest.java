package com.ssafy.apseogage.financial.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.integration.domain.Direction;
import com.ssafy.apseogage.financial.integration.domain.NormalizedPosDailySales;
import com.ssafy.apseogage.financial.integration.domain.NormalizedSettlementExpectation;
import com.ssafy.apseogage.financial.integration.domain.NormalizedTransaction;
import com.ssafy.apseogage.financial.integration.domain.PaymentChannel;
import com.ssafy.apseogage.financial.integration.infrastructure.seed.SeedDataset;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 12개월 Seed 픽스처 (FR-DATA-021, FR-DATA-022). */
class SeedDatasetTest {

	private static final LocalDate ANCHOR = LocalDate.of(2026, 8, 31);

	private final SeedDataset seed = SeedDataset.of(7L, ANCHOR);

	@Test
	@DisplayName("12개월을 덮는다")
	void coversTwelveMonths() {
		assertThat(seed.firstDay()).isEqualTo(LocalDate.of(2025, 9, 1));
		assertThat(seed.lastDay()).isEqualTo(ANCHOR);
		assertThat(ChronoUnit.MONTHS.between(seed.firstDay(), seed.lastDay().plusDays(1))).isEqualTo(12);
	}

	@Test
	@DisplayName("같은 사업장·같은 기준월이면 항상 같은 데이터다 — 같은 Seed 버전으로 같은 시연 결과를 재현한다")
	void deterministic() {
		SeedDataset again = SeedDataset.of(7L, ANCHOR);

		assertThat(again.transactions(seed.firstDay(), seed.lastDay()))
				.isEqualTo(seed.transactions(seed.firstDay(), seed.lastDay()));
		assertThat(again.dailySales(seed.firstDay(), seed.lastDay()))
				.isEqualTo(seed.dailySales(seed.firstDay(), seed.lastDay()));
		assertThat(again.account()).isEqualTo(seed.account());
	}

	@Test
	@DisplayName("사업장이 다르면 데이터도 다르다 — businessId 격리가 눈에 보인다")
	void isolatedByBusiness() {
		SeedDataset other = SeedDataset.of(8L, ANCHOR);

		assertThat(other.transactions(other.firstDay(), other.lastDay()))
				.isNotEqualTo(seed.transactions(seed.firstDay(), seed.lastDay()));
	}

	@Test
	@DisplayName("FR-DATA-022 가 요구하는 다섯 가지가 모두 들어 있다")
	void containsEverythingRequired() {
		List<NormalizedTransaction> transactions = seed.transactions(seed.firstDay(), seed.lastDay());
		Set<String> categories = transactions.stream()
				.map(t -> String.valueOf(t.metadata().get("seedCategory")))
				.collect(Collectors.toSet());

		// 매출
		assertThat(seed.dailySales(seed.firstDay(), seed.lastDay())).isNotEmpty();
		// 정산
		assertThat(seed.settlements(PaymentChannel.CARD)).isNotEmpty();
		assertThat(seed.settlements(PaymentChannel.DELIVERY)).isNotEmpty();
		// 계좌 입출금
		assertThat(transactions).anyMatch(t -> t.direction() == Direction.IN);
		assertThat(transactions).anyMatch(t -> t.direction() == Direction.OUT);
		// 반복비
		assertThat(categories).contains("임대료", "인건비", "공과금");
		// 일회성 지출
		assertThat(categories).contains("설비");
	}

	@Test
	@DisplayName("모든 금액이 원 단위 정수이고 음수가 없다 (FR-NORM-003)")
	void amountsArePositiveWholeWon() {
		assertThat(seed.transactions(seed.firstDay(), seed.lastDay()))
				.allSatisfy(t -> assertThat(t.amount()).isPositive());
		assertThat(seed.dailySales(seed.firstDay(), seed.lastDay()))
				.allSatisfy(s -> {
					assertThat(s.grossSalesAmount()).isNotNegative();
					assertThat(s.netSalesAmount())
							.isEqualTo(s.grossSalesAmount() - s.cancelAmount() - s.refundAmount());
				});
	}

	@Test
	@DisplayName("정산 금액이 총액 - 공제 = 실정산액 을 만족한다 (FR-DATA-008, FR-DATA-009)")
	void settlementAmountsAreConsistent() {
		assertThat(seed.settlements(PaymentChannel.CARD))
				.allSatisfy(s -> assertThat(s.amountsConsistent()).isTrue());
		assertThat(seed.settlements(PaymentChannel.DELIVERY))
				.allSatisfy(s -> assertThat(s.amountsConsistent()).isTrue());
	}

	@Test
	@DisplayName("배달 정산은 공제 성분을 원본 이름 그대로 보존한다 — 합계로 뭉개면 근거를 볼 수 없다")
	void keepsDeductionBreakdown() {
		NormalizedSettlementExpectation row = seed.settlements(PaymentChannel.DELIVERY).get(0);

		assertThat(row.deductionBreakdown()).containsKeys("중개이용료", "결제정산이용료", "배달비");
		assertThat(row.deductionBreakdown().values().stream().mapToLong(Long::longValue).sum())
				.isEqualTo(row.deductionAmount());
	}

	@Test
	@DisplayName("거래 후 잔액 누적이 계좌 잔액과 일치한다 (PoC 5번과 같은 검증)")
	void runningBalanceMatchesAccountBalance() {
		List<NormalizedTransaction> transactions = seed.transactions(seed.firstDay(), seed.lastDay());

		long last = transactions.get(transactions.size() - 1).balanceAfter();

		assertThat(seed.account().currentBalance()).isEqualTo(last);
	}

	@Test
	@DisplayName("잔액 누적이 방향·금액과 어긋나지 않는다")
	void runningBalanceIsConsistent() {
		List<NormalizedTransaction> transactions = seed.transactions(seed.firstDay(), seed.lastDay());

		for (int i = 1; i < transactions.size(); i++) {
			NormalizedTransaction previous = transactions.get(i - 1);
			NormalizedTransaction current = transactions.get(i);
			long delta = current.direction() == Direction.IN ? current.amount() : -current.amount();

			assertThat(current.balanceAfter()).isEqualTo(previous.balanceAfter() + delta);
		}
	}

	@Test
	@DisplayName("매장·일자·결제수단이 중복되지 않는다 — UNIQUE(store_id, sales_date, payment_method)")
	void dailySalesHaveNoDuplicateKey() {
		List<String> keys = seed.dailySales(seed.firstDay(), seed.lastDay()).stream()
				.map(s -> s.storeCode() + "|" + s.salesDate() + "|" + s.paymentMethod())
				.toList();

		assertThat(keys).doesNotHaveDuplicates();
	}

	@Test
	@DisplayName("휴무일이 있고 그날 매출은 0이다 — 요일 패턴이 평평하면 백테스트가 의미를 잃는다")
	void hasClosedDays() {
		List<NormalizedPosDailySales> closed = seed.dailySales(seed.firstDay(), seed.lastDay()).stream()
				.filter(s -> !s.businessDay())
				.toList();

		assertThat(closed).isNotEmpty();
		assertThat(closed).allSatisfy(s -> assertThat(s.grossSalesAmount()).isZero());
	}

	@Test
	@DisplayName("부채 계정이 현금성 계좌와 따로 있다 (FR-DATA-020)")
	void debtIsSeparate() {
		assertThat(seed.loanAccount().outstandingBalance()).isPositive();
		assertThat(seed.account().currentBalance()).isNotEqualTo(seed.loanAccount().outstandingBalance());
	}
}
