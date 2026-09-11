package com.ssafy.apseogage.financial.pattern.presentation;

import com.ssafy.apseogage.financial.integration.domain.MaskingRules;
import com.ssafy.apseogage.financial.pattern.application.RecurringCandidateView;
import com.ssafy.apseogage.financial.pattern.domain.ClassificationSource;
import com.ssafy.apseogage.financial.pattern.domain.Frequency;
import com.ssafy.apseogage.financial.pattern.domain.PatternStatus;
import com.ssafy.apseogage.financial.pattern.domain.RecurringCategory;
import com.ssafy.apseogage.financial.pattern.domain.ReviewReason;
import com.ssafy.apseogage.financial.pattern.infrastructure.RecurringPatternEntity;
import com.ssafy.apseogage.financial.pattern.infrastructure.RecurringPatternEvidenceReader.EvidenceRow;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Pattern;

/**
 * {@code REC-01} 응답의 후보 한 건 ({@code rec.md} §2).
 *
 * <p>저장 모양을 그대로 직렬화하지 않는다. 저장은 추정과 확정을 나눠 두고, 응답은 그 둘을
 * 계약이 정한 필드에 각각 담는다 — {@code suggestedCategory} · {@code averageAmount} 는
 * 탐지값 그대로, {@code confirmedCategory} · {@code confirmedAmount} · {@code label} 은 사용자
 * 수정값, {@code classificationSource} 는 둘에서 파생한다 (FR-NORM-008, FR-NORM-010).
 *
 * <p>{@code null} 필드는 직렬화되지 않는다 ({@code default-property-inclusion: non_null}).
 * 계약의 "필수 X" 필드가 그것이다.
 */
public record RecurringCandidateResponse(
		String candidateId,
		PatternStatus status,
		RecurringCategory suggestedCategory,
		RecurringCategory confirmedCategory,
		ClassificationSource classificationSource,
		BigDecimal categoryConfidence,
		String categoryReason,
		boolean needsReview,
		ReviewReason reviewReason,
		List<RecurringCategory> alternativeCategories,
		FrequencyInfo frequency,
		long averageAmount,
		Long confirmedAmount,
		Long amountVariance,
		String counterparty,
		String label,
		int occurrenceCount,
		Integer payeeCount,
		BigDecimal detectionConfidence,
		List<EvidenceTransaction> evidenceTransactions,
		LocalDate expectedNextAt,
		LocalDate endsAt,
		Long reflectedTwinVersionNo,
		String note) {

	/** 전 구간 KST 다 (컬럼 TIMESTAMPTZ · PostgreSQL · JVM · 컨테이너가 일치). */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	/** 근거 문장이 규칙 낱말을 감싸는 방식. {@code 사용자 규칙 '김철수' 일치} */
	private static final Pattern QUOTED = Pattern.compile("'([^']*)'");

	public record FrequencyInfo(Frequency type, Integer dayOfMonth) {
	}

	/** 근거 거래. 시각은 offset 포함 ({@code +09:00}) — 없으면 클라이언트가 자기 타임존으로 해석한다. */
	public record EvidenceTransaction(String transactionId, OffsetDateTime occurredAt, long amount) {
	}

	public static RecurringCandidateResponse from(RecurringCandidateView view) {
		RecurringPatternEntity p = view.pattern();
		return new RecurringCandidateResponse(
				p.getPublicId(),
				p.getPatternStatus(),
				suggestedCategoryOf(p),
				p.getConfirmedCategory(),
				p.effectiveSource(),
				p.getCategoryConfidence(),
				categoryReasonOf(p),
				p.isNeedsReview(),
				p.getReviewReason(),
				alternativeCategoriesOf(p),
				new FrequencyInfo(p.getFrequency(), p.getExpectedDay()),
				p.getAverageAmount(),
				p.getConfirmedAmount(),
				p.getAmountVariance(),
				counterpartyOf(p),
				p.getLabel(),
				p.getOccurrenceCount(),
				p.getPayeeCount(),
				p.getConfidence(),
				view.evidence().stream().map(RecurringCandidateResponse::evidenceOf).toList(),
				view.expectedNextAt(),
				p.getEndsAt(),
				view.reflectedTwinVersionNo(),
				noteOf(p));
	}

	/**
	 * {@code V1} 시절 행은 {@code suggested_category} 가 {@code NULL} 이다. 계약은 이 필드를
	 * 필수로 두고 미분류를 {@code UNCLASSIFIED} 로 내리라 하므로 그렇게 옮긴다 — 정렬 규칙의
	 * {@code COALESCE} 와 같은 해석이다 (FR-NORM-009).
	 */
	private static RecurringCategory suggestedCategoryOf(RecurringPatternEntity p) {
		return p.getSuggestedCategory() != null ? p.getSuggestedCategory() : RecurringCategory.UNCLASSIFIED;
	}

	/**
	 * 상대방. <b>급여성 후보만 가린다.</b>
	 *
	 * <p>급여성 반복의 상대방은 수취인, 즉 사람이다 (FR-NORM-007). 이름 원문을 응답에 두지
	 * 않는다 (CLAUDE.md §9). 임대료·공과금·구독 같은 나머지 분류의 상대방은 정의상
	 * 사업체라 그대로 둔다 — 가리면 "가○○○" 가 되어 어느 거래처인지 알 수 없다.
	 *
	 * <p>확정 분류가 있으면 그것으로 판단한다 — 사용자가 급여로 고쳤으면 그 순간부터 가린다.
	 */
	private static String counterpartyOf(RecurringPatternEntity p) {
		String name = p.getMerchantNameNormalized();
		return p.effectiveCategory() == RecurringCategory.PAYROLL ? MaskingRules.personName(name) : name;
	}

	/**
	 * 분류 근거. <b>급여 후보는 따옴표 안을 가린다.</b>
	 *
	 * <p>{@code CategoryClassifier} 는 사용자 규칙이 걸리면 근거를 <i>"사용자 규칙
	 * '김철수' 일치"</i> 로 만든다. 급여 규칙의 낱말은 사람 이름일 가능성이 높고,
	 * 그러면 {@link #counterpartyOf} 가 상대방을 가려도 <b>같은 응답의 다른 필드로
	 * 원문이 새어 나간다</b> (NFR-006). 2026-09-11 리뷰 지적이다.
	 *
	 * <p>이름을 치환하지 않고 <b>따옴표 안</b>을 가리는 이유는, 규칙 낱말이 상대방명의
	 * 일부일 수 있기 때문이다 — {@code 김철} 규칙이 {@code 김철수} 에 걸리면 이름
	 * 치환으로는 잡히지 않는다.
	 *
	 * <p><b>저장된 근거는 그대로 둔다.</b> 왜 그렇게 판정했는지는 감사에 필요하다 —
	 * 가리는 것은 화면으로 나가는 값이다.
	 */
	private static String categoryReasonOf(RecurringPatternEntity p) {
		String reason = p.getCategoryReason();
		if (reason == null || p.effectiveCategory() != RecurringCategory.PAYROLL) {
			return reason;
		}
		return QUOTED.matcher(reason)
				.replaceAll(match -> "'" + MaskingRules.personName(match.group(1)) + "'");
	}

	/**
	 * 엔진이 함께 걸었던 분류. <b>사용자가 결정한 뒤에는 내리지 않는다.</b>
	 *
	 * <p>계약이 <i>"분류를 확정한 후보의 alternativeCategories 는 빈 배열"</i> 을
	 * 요구한다 ({@code rec.md} §6). 확정한 뒤에도 옛 후보를 내리면 화면이 아직 고를
	 * 것이 남은 것처럼 보인다.
	 *
	 * <p>저장은 지우지 않는다 — 엔진이 무엇을 의심했는지는 남겨 둔다.
	 */
	private static List<RecurringCategory> alternativeCategoriesOf(RecurringPatternEntity p) {
		return p.isProcessed() ? List.of() : p.alternativeCategories();
	}

	/**
	 * 사용자 확인 요청 문구 (FR-NORM-007). 수취인 수는 <b>직원 수가 아니라 추정</b>이므로
	 * 값이 있을 때 항상 확인을 청한다. 저장하지 않고 만든다 — 저장하면 표현을 고칠 때
	 * 기존 행이 옛 문구를 유지한다.
	 */
	private static String noteOf(RecurringPatternEntity p) {
		if (p.getPayeeCount() == null) {
			return null;
		}
		return "급여성 반복 수취인 " + p.getPayeeCount() + "명으로 추정됩니다.";
	}

	private static EvidenceTransaction evidenceOf(EvidenceRow row) {
		OffsetDateTime occurredAt = row.occurredAt() == null
				? null
				: row.occurredAt().atZoneSameInstant(KST).toOffsetDateTime();
		return new EvidenceTransaction(row.transactionId(), occurredAt, row.amount());
	}
}
