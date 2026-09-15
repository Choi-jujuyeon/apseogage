package com.ssafy.apseogage.financial.transaction.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.RedisTestSupport;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * 어느 소스가 공통 이벤트로 변환되고 어느 소스가 아직 아닌가.
 *
 * <p>비어 있는 것을 <b>실패로 만들지 않는다</b> — POS·정산 변환은 이번 범위가 아니고,
 * 미구현을 빨간 테스트로 두면 다음 사람이 그것을 무시하는 법을 배운다.
 *
 * <p>대신 <b>목록을 고정</b>한다. 변환기를 더하거나 {@link SourceRecordType} 에 값을 더하면
 * 여기가 깨지고, 고치는 과정에서 {@code SourceRecordType} 의 값 주석과
 * {@code tx.md} 저장 계약 §1 의 표를 같이 갱신하게 된다. 세 곳이 따로 놀지 않게 하는 장치다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestSupport.class, RedisTestSupport.class})
class CashFlowNormalizerCoverageTest {

	@Autowired
	private List<CashFlowNormalizer<?>> normalizers;

	@Test
	@DisplayName("계좌 거래만 공통 이벤트로 변환된다 (BE-013 이번 범위)")
	void onlyBankTransactionsAreNormalized() {
		Set<SourceRecordType> covered = normalizers.stream()
				.map(CashFlowNormalizer::supports)
				.collect(Collectors.toSet());

		assertThat(covered).containsExactly(SourceRecordType.BANK_TRANSACTION);
	}

	@Test
	@DisplayName("나머지 소스는 아직 변환기가 없다 — 어디를 채워야 하는지가 목록으로 보인다")
	void remainingSourcesAreListed() {
		Set<SourceRecordType> covered = normalizers.stream()
				.map(CashFlowNormalizer::supports)
				.collect(Collectors.toSet());
		Set<SourceRecordType> missing = EnumSet.allOf(SourceRecordType.class);
		missing.removeAll(covered);

		assertThat(missing).containsExactlyInAnyOrder(
				SourceRecordType.POS_SALE,
				SourceRecordType.CARD_SETTLEMENT,
				SourceRecordType.DELIVERY_SETTLEMENT,
				SourceRecordType.LOAN,
				SourceRecordType.USER_INPUT);
	}

	@Test
	@DisplayName("한 종류를 두 변환기가 맡지 않는다")
	void oneNormalizerPerType() {
		assertThat(normalizers.stream().map(CashFlowNormalizer::supports).toList())
				.doesNotHaveDuplicates();
	}
}
