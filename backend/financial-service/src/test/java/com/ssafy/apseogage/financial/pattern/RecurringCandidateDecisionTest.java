package com.ssafy.apseogage.financial.pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.financial.PostgresTestSupport;
import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.pattern.application.RecurringCandidateDecision;
import com.ssafy.apseogage.financial.pattern.domain.CandidateKey;
import com.ssafy.apseogage.financial.pattern.domain.CandidateReview;
import com.ssafy.apseogage.financial.pattern.domain.CategoryJudgement;
import com.ssafy.apseogage.financial.pattern.domain.ClassificationSource;
import com.ssafy.apseogage.financial.pattern.domain.DetectedCandidate;
import com.ssafy.apseogage.financial.pattern.domain.Direction;
import com.ssafy.apseogage.financial.pattern.domain.Frequency;
import com.ssafy.apseogage.financial.pattern.domain.MerchantGroup;
import com.ssafy.apseogage.financial.pattern.domain.PatternStatus;
import com.ssafy.apseogage.financial.pattern.domain.Periodicity;
import com.ssafy.apseogage.financial.pattern.domain.RecurringCategory;
import com.ssafy.apseogage.financial.pattern.infrastructure.RecurringPatternEntity;
import com.ssafy.apseogage.financial.pattern.infrastructure.RecurringPatternRepository;
import com.ssafy.apseogage.financial.pattern.presentation.RecurringCandidateDecisionResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * {@code REC-02} 확인·수정·제외 (FR-NORM-006, FR-NORM-008, FR-NORM-010, BR-029).
 *
 * <p>확인하는 것:
 * <ul>
 *   <li>세 전이가 저장되고 <b>추정값이 남는다</b> — 되돌리기의 원본
 *   <li>이미 처리한 후보는 {@code 409}, 남의 후보는 {@code 404}
 *   <li>사업자 공용 후보({@code store_id IS NULL})를 매장 경로로 확정할 수 있다 —
 *       {@code REC-01} 이 목록에 넣으므로 누를 수도 있어야 한다
 *   <li>{@code PATCH} 라 보내지 않은 필드는 바뀌지 않는다
 * </ul>
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestSupport.class)
class RecurringCandidateDecisionTest {

	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;
	private static final Instant DETECTED_AT = Instant.parse("2026-09-08T00:00:00Z");

	@Autowired
	private RecurringCandidateDecision decision;

	@Autowired
	private RecurringPatternRepository patterns;

	@Autowired
	private TransactionTemplate tx;

	@BeforeEach
	void reset() {
		patterns.deleteAll();
	}

	@Nested
	@DisplayName("전이")
	class Transitions {

		@Test
		@DisplayName("CONFIRMED — 제시된 내용 그대로 확정한다")
		void confirm() {
			save("rp_A", STORE_ID);

			RecurringPatternEntity after = apply("rp_A", PatternStatus.CONFIRMED, null, null, null, null);

			assertThat(after.getPatternStatus()).isEqualTo(PatternStatus.CONFIRMED);
			assertThat(after.getConfirmedCategory()).as("고친 것이 없으면 확정 분류도 없다").isNull();
			assertThat(after.getConfirmedAmount()).isNull();
			assertThat(after.getUpdatedAt()).isAfter(DETECTED_AT);
		}

		@Test
		@DisplayName("MODIFIED — 확정값을 쓰고 추정값은 남긴다 (FR-NORM-010)")
		void modifyKeepsEstimates() {
			save("rp_A", STORE_ID);

			RecurringPatternEntity after = apply("rp_A", PatternStatus.MODIFIED,
					RecurringCategory.LEASE, 743_200L, "커피머신 리스료", LocalDate.of(2027, 6, 30));

			assertThat(after.getPatternStatus()).isEqualTo(PatternStatus.MODIFIED);
			assertThat(after.getConfirmedCategory()).isEqualTo(RecurringCategory.LEASE);
			assertThat(after.getConfirmedAmount()).isEqualTo(743_200L);
			assertThat(after.getLabel()).isEqualTo("커피머신 리스료");
			assertThat(after.getEndsAt()).isEqualTo(LocalDate.of(2027, 6, 30));

			assertThat(after.getSuggestedCategory())
					.as("Rule 은 임대료라 했는데 사용자가 리스로 고쳤다 — 그 이력이 남는다")
					.isEqualTo(RecurringCategory.RENT);
			assertThat(after.getAverageAmount()).isEqualTo(2_500_000L);
			assertThat(after.getCategorySource())
					.as("추정 출처는 그대로. 확정 여부는 confirmed_category 가 말한다")
					.isEqualTo(ClassificationSource.MERCHANT_RULE);
			assertThat(after.effectiveSource()).isEqualTo(ClassificationSource.USER_INPUT);
			assertThat(after.effectiveAmount()).isEqualTo(743_200L);
		}

		@Test
		@DisplayName("EXCLUDED — 분류 없이도 되고 과거 거래를 지우지 않는다 (BR-029)")
		void excludeWithoutCategory() {
			save("rp_A", STORE_ID);

			RecurringPatternEntity after = apply("rp_A", PatternStatus.EXCLUDED, null, null, null, null);

			assertThat(after.getPatternStatus()).isEqualTo(PatternStatus.EXCLUDED);
			assertThat(after.getSuggestedCategory()).isEqualTo(RecurringCategory.RENT);
			assertThat(after.getOccurrenceCount()).as("근거 수도 남는다").isEqualTo(3);
			assertThat(patterns.findByPublicId("rp_A")).as("행을 삭제하지 않는다").isPresent();
		}

		@Test
		@DisplayName("보내지 않은 필드는 바뀌지 않는다 — PATCH 의미론")
		void absentFieldsStayUnchanged() {
			save("rp_A", STORE_ID);
			apply("rp_A", PatternStatus.MODIFIED, RecurringCategory.LEASE, 743_200L, "리스료", null);

			RecurringPatternEntity after = patterns.findByPublicId("rp_A").orElseThrow();
			assertThat(after.getEndsAt()).as("보내지 않았으므로 그대로 비어 있다").isNull();
			assertThat(after.getLabel()).isEqualTo("리스료");
		}
	}

	@Nested
	@DisplayName("거절")
	class Rejection {

		@Test
		@DisplayName("이미 처리한 후보는 409 다 — 두 번 확정할 수 없다")
		void alreadyProcessed() {
			save("rp_A", STORE_ID);
			apply("rp_A", PatternStatus.CONFIRMED, null, null, null, null);

			assertThatThrownBy(() -> apply("rp_A", PatternStatus.EXCLUDED, null, null, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.CANDIDATE_ALREADY_PROCESSED));
		}

		@ParameterizedTest
		@EnumSource(value = PatternStatus.class, names = {"CONFIRMED", "MODIFIED", "EXCLUDED"})
		@DisplayName("어떤 상태로 처리했든 재처리는 막힌다")
		void anyProcessedStateBlocksRetry(PatternStatus first) {
			save("rp_A", STORE_ID);
			apply("rp_A", first, RecurringCategory.LEASE, null, null, null);

			assertThatThrownBy(() -> apply("rp_A", PatternStatus.CONFIRMED, null, null, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.CANDIDATE_ALREADY_PROCESSED));
		}

		@Test
		@DisplayName("없는 후보는 404 CANDIDATE_NOT_FOUND 다")
		void missingCandidate() {
			assertThatThrownBy(() -> apply("rp_NONE", PatternStatus.CONFIRMED, null, null, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.CANDIDATE_NOT_FOUND));
		}

		@Test
		@DisplayName("다른 사업장의 후보는 404 다 — 403 이면 존재를 알려준다")
		void otherBusinessIsNotFound() {
			saveForBusiness(BUSINESS_ID + 1, "rp_THEIRS", STORE_ID);

			assertThatThrownBy(() -> apply("rp_THEIRS", PatternStatus.CONFIRMED, null, null, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.CANDIDATE_NOT_FOUND));
			assertThat(patterns.findByPublicId("rp_THEIRS").orElseThrow().getPatternStatus())
					.as("남의 행이 바뀌지 않았다")
					.isEqualTo(PatternStatus.DETECTED);
		}

		@Test
		@DisplayName("다른 매장의 후보는 404 다")
		void otherStoreIsNotFound() {
			save("rp_OTHER", STORE_ID + 1);

			assertThatThrownBy(() -> apply("rp_OTHER", PatternStatus.CONFIRMED, null, null, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.CANDIDATE_NOT_FOUND));
		}

		@Test
		@DisplayName("MODIFIED 인데 분류가 없으면 400 이다")
		void modifyWithoutCategory() {
			save("rp_A", STORE_ID);

			assertThatThrownBy(() -> apply("rp_A", PatternStatus.MODIFIED, null, 743_200L, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
			assertThat(patterns.findByPublicId("rp_A").orElseThrow().getPatternStatus())
					.as("거절됐으면 아무것도 바뀌지 않는다")
					.isEqualTo(PatternStatus.DETECTED);
		}

		@Test
		@DisplayName("DETECTED 로 되돌리는 것은 사용자의 결정이 아니다 — 400")
		void cannotDecideDetected() {
			save("rp_A", STORE_ID);

			assertThatThrownBy(() -> apply("rp_A", PatternStatus.DETECTED, null, null, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
		}

		@Test
		@DisplayName("음수 금액은 400 이다 — DB CHECK 와 같은 규칙")
		void negativeAmount() {
			save("rp_A", STORE_ID);

			assertThatThrownBy(() -> apply("rp_A", PatternStatus.MODIFIED, RecurringCategory.LEASE, -1L, null, null))
					.isInstanceOfSatisfying(BusinessException.class,
							e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
		}
	}

	@Nested
	@DisplayName("사업자 공용 후보")
	class BusinessWide {

		@Test
		@DisplayName("store_id 가 NULL 인 후보를 매장 경로로 확정할 수 있다 — 목록에 보이므로 누를 수도 있어야 한다")
		void sharedCandidateIsDecidableFromAnyStore() {
			save("rp_SHARED", null);

			RecurringPatternEntity after = apply("rp_SHARED", PatternStatus.CONFIRMED, null, null, null, null);

			assertThat(after.getPatternStatus()).isEqualTo(PatternStatus.CONFIRMED);
			assertThat(after.getStoreId()).as("확정한다고 매장에 매이지 않는다").isNull();
		}
	}

	@Nested
	@DisplayName("응답 변환")
	class Response {

		@Test
		@DisplayName("확정 분류·금액이 없으면 추정값으로 채운다 — 계약이 필수로 둔 필드다")
		void fallsBackToEstimates() {
			save("rp_A", STORE_ID);
			RecurringCandidateDecisionResponse response = RecurringCandidateDecisionResponse.from(
					apply("rp_A", PatternStatus.EXCLUDED, null, null, null, null));

			assertThat(response.candidateId()).isEqualTo("rp_A");
			assertThat(response.status()).isEqualTo(PatternStatus.EXCLUDED);
			assertThat(response.category())
					.as("제외했어도 '임대료로 추정했다' 가 남는다")
					.isEqualTo(RecurringCategory.RENT);
			assertThat(response.amount()).isEqualTo(2_500_000L);
			assertThat(response.label()).isNull();
			assertThat(response.twinRebuildRequired())
					.as("확정이 일어났으면 Twin 의 입력이 바뀐 것이다")
					.isTrue();
		}

		@Test
		@DisplayName("확정값이 있으면 그것을 내린다")
		void prefersConfirmedValues() {
			save("rp_A", STORE_ID);
			RecurringCandidateDecisionResponse response = RecurringCandidateDecisionResponse.from(
					apply("rp_A", PatternStatus.MODIFIED, RecurringCategory.LEASE, 743_200L, "커피머신 리스료", null));

			assertThat(response.category()).isEqualTo(RecurringCategory.LEASE);
			assertThat(response.amount()).isEqualTo(743_200L);
			assertThat(response.label()).isEqualTo("커피머신 리스료");
		}
	}

	// ────────────────────────────────────────────────────────────

	/** 트랜잭션 밖에서 부르면 잠금이 걸리지 않으므로 하나로 감싼다. */
	private RecurringPatternEntity apply(String publicId, PatternStatus status,
			RecurringCategory category, Long amount, String label, LocalDate endsAt) {

		return tx.execute(ignored -> {
			RecurringPatternEntity updated = decision.apply(
					BUSINESS_ID, STORE_ID, publicId, status, category, amount, label, endsAt);
			// 트랜잭션 안에서 값을 꺼내 읽는다 — 밖으로 준영속 엔티티를 들고 나가지 않는다.
			return patterns.saveAndFlush(updated);
		});
	}

	private void save(String publicId, Long storeId) {
		saveForBusiness(BUSINESS_ID, publicId, storeId);
	}

	private void saveForBusiness(long businessId, String publicId, Long storeId) {
		DetectedCandidate candidate = new DetectedCandidate(
				new CandidateKey(new MerchantGroup(businessId, storeId, Direction.OUT, "가나부동산"), Frequency.MONTHLY),
				new Periodicity(Frequency.MONTHLY, 30, 5, 9_500),
				2_500_000L, 1_000L, 3,
				LocalDate.of(2026, 6, 5), LocalDate.of(2026, 8, 5), LocalDate.of(2026, 9, 5), 9_200,
				List.of(901L, 902L, 903L));
		CategoryJudgement judgement = new CategoryJudgement(
				RecurringCategory.RENT, ClassificationSource.MERCHANT_RULE, 9_400,
				"상대방명이 임대료 규칙과 일치한다", false, null, List.of(), null);
		patterns.saveAndFlush(RecurringPatternEntity.detected(
				publicId, candidate, judgement, CandidateReview.of(candidate, judgement), null, DETECTED_AT));
	}
}
