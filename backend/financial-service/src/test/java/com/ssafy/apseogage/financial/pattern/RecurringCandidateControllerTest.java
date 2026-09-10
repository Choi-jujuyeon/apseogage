package com.ssafy.apseogage.financial.pattern;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.apseogage.financial.common.error.GlobalExceptionHandler;
import com.ssafy.apseogage.financial.common.web.InternalContextResolver;
import com.ssafy.apseogage.financial.common.web.RequestIdFilter;
import com.ssafy.apseogage.financial.pattern.application.RecurringCandidateQuery;
import com.ssafy.apseogage.financial.pattern.application.RecurringCandidateView;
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
import com.ssafy.apseogage.financial.pattern.infrastructure.RecurringPatternEvidenceReader.EvidenceRow;
import com.ssafy.apseogage.financial.pattern.presentation.RecurringCandidateController;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * {@code FIN-I04} — {@code REC-01} 의 HTTP 경계.
 *
 * <p><b>Docker 가 필요하지 않다.</b> 유스케이스를 mock 으로 두고 헤더·경로·상태 코드·응답 모양만
 * 본다. 정렬·필터·조립은 {@code RecurringCandidateQueryTest} 가 실제 DB 로 덮는다.
 *
 * <p>{@code standaloneSetup} 을 쓴다 — {@code FIN-I03} 의 {@code DiagnosticsSummaryControllerTest}
 * 와 같은 구조다.
 */
class RecurringCandidateControllerTest {

	private static final long USER_ID = 10L;
	private static final long BUSINESS_ID = 77L;
	private static final long STORE_ID = 42L;
	private static final String PATH = "/internal/stores/{storeId}/recurring-candidates";

	private RecurringCandidateQuery query;
	private MockMvc mvc;

	@AfterEach
	void cleanUpMdc() {
		MDC.remove(RequestIdFilter.MDC_KEY);
	}

	@BeforeEach
	void setUp() {
		MDC.remove(RequestIdFilter.MDC_KEY);
		query = Mockito.mock(RecurringCandidateQuery.class);
		Clock clock = Clock.fixed(Instant.parse("2026-09-09T03:00:00Z"), ZoneId.of("Asia/Seoul"));
		mvc = MockMvcBuilders
				.standaloneSetup(new RecurringCandidateController(query))
				.setCustomArgumentResolvers(new InternalContextResolver())
				.setControllerAdvice(new GlobalExceptionHandler(clock))
				.addFilters(new RequestIdFilter())
				.build();
	}

	/** 규약이 요구하는 필수 헤더를 모두 붙인 요청. */
	private MockHttpServletRequestBuilder ok() {
		return get(PATH, STORE_ID)
				.header(InternalContextResolver.USER_ID, USER_ID)
				.header(InternalContextResolver.BUSINESS_ID, BUSINESS_ID)
				.header(InternalContextResolver.STORE_ID, STORE_ID)
				.header(InternalContextResolver.CALLER, "gateway");
	}

	@Nested
	@DisplayName("정상 응답")
	class Success {

		@Test
		@DisplayName("계약 필드가 페이지 정보와 함께 온다")
		void returnsPageOfCandidates() throws Exception {
			when(query.list(eq(BUSINESS_ID), eq(STORE_ID), isNull(), eq(0), eq(20)))
					// PageImpl 은 첫 페이지 내용이 페이지 크기보다 작으면 total 을 내용 수로 보정한다.
					// 크기 1 로 두면 "9 건 중 1 건" 이 그대로 남아 페이지 정보 변환을 검증할 수 있다.
					.thenReturn(new PageImpl<>(List.of(rentView()), PageRequest.of(0, 1), 9));

			mvc.perform(ok())
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.content.length()").value(1))
					.andExpect(jsonPath("$.content[0].candidateId").value("rp_01J0000000000000000000RENT"))
					.andExpect(jsonPath("$.content[0].status").value("DETECTED"))
					.andExpect(jsonPath("$.content[0].suggestedCategory").value("RENT"))
					.andExpect(jsonPath("$.content[0].classificationSource").value("MERCHANT_RULE"))
					.andExpect(jsonPath("$.content[0].categoryConfidence").value(0.94))
					.andExpect(jsonPath("$.content[0].needsReview").value(false))
					.andExpect(jsonPath("$.content[0].alternativeCategories.length()").value(0))
					.andExpect(jsonPath("$.content[0].frequency.type").value("MONTHLY"))
					.andExpect(jsonPath("$.content[0].frequency.dayOfMonth").value(5))
					.andExpect(jsonPath("$.content[0].averageAmount").value(2500000))
					.andExpect(jsonPath("$.content[0].amountVariance").value(30000))
					.andExpect(jsonPath("$.content[0].counterparty").value("가나부동산"))
					.andExpect(jsonPath("$.content[0].occurrenceCount").value(3))
					.andExpect(jsonPath("$.content[0].detectionConfidence").value(0.92))
					.andExpect(jsonPath("$.content[0].evidenceTransactions.length()").value(1))
					.andExpect(jsonPath("$.content[0].evidenceTransactions[0].transactionId").value("cfe_01J00000000000000000000001"))
					.andExpect(jsonPath("$.content[0].evidenceTransactions[0].occurredAt").value("2026-08-05T09:12:00+09:00"))
					.andExpect(jsonPath("$.content[0].evidenceTransactions[0].amount").value(2500000))
					.andExpect(jsonPath("$.content[0].expectedNextAt").value("2026-10-05"))
					.andExpect(jsonPath("$.content[0].reflectedTwinVersionNo").value(7))
					.andExpect(jsonPath("$.page.number").value(0))
					.andExpect(jsonPath("$.page.size").value(1))
					.andExpect(jsonPath("$.page.totalElements").value(9))
					.andExpect(jsonPath("$.page.totalPages").value(9))
					.andExpect(jsonPath("$.page.hasNext").value(true));
		}

		@Test
		@DisplayName("status·page·size 가 유스케이스에 그대로 전달된다")
		void passesFilterAndPaging() throws Exception {
			when(query.list(anyLong(), anyLong(), any(), anyInt(), anyInt()))
					.thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 50), 0));

			mvc.perform(ok().param("status", "CONFIRMED").param("page", "2").param("size", "50"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.content.length()").value(0))
					.andExpect(jsonPath("$.page.number").value(2));

			verify(query).list(BUSINESS_ID, STORE_ID, PatternStatus.CONFIRMED, 2, 50);
		}

		@Test
		@DisplayName("sort 쿼리는 무시된다 — 정렬은 서버가 고정한다 (FR-NORM-013)")
		void ignoresSortParameter() throws Exception {
			when(query.list(anyLong(), anyLong(), any(), anyInt(), anyInt()))
					.thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

			mvc.perform(ok().param("sort", "averageAmount,desc"))
					.andExpect(status().isOk());

			verify(query).list(BUSINESS_ID, STORE_ID, null, 0, 20);
		}
	}

	@Nested
	@DisplayName("거절")
	class Rejection {

		@Test
		@DisplayName("경로와 X-Store-Id 가 다르면 404 다 — 403 이 아니다")
		void storeMismatchIsNotFound() throws Exception {
			mvc.perform(get(PATH, STORE_ID + 1)
							.header(InternalContextResolver.USER_ID, USER_ID)
							.header(InternalContextResolver.BUSINESS_ID, BUSINESS_ID)
							.header(InternalContextResolver.STORE_ID, STORE_ID)
							.header(InternalContextResolver.CALLER, "gateway"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

			verify(query, never()).list(anyLong(), anyLong(), any(), anyInt(), anyInt());
		}

		@Test
		@DisplayName("필수 헤더가 없으면 401 이다 — fail-closed")
		void missingHeadersIsUnauthorized() throws Exception {
			mvc.perform(get(PATH, STORE_ID))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}

		@Test
		@DisplayName("모르는 상태 필터는 400 이다 — 500 으로 흘리지 않는다")
		void unknownStatusIsBadRequest() throws Exception {
			mvc.perform(ok().param("status", "PENDING"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

			verify(query, never()).list(anyLong(), anyLong(), any(), anyInt(), anyInt());
		}
	}

	// ────────────────────────────────────────────────────────────

	private static RecurringCandidateView rentView() {
		DetectedCandidate candidate = new DetectedCandidate(
				new CandidateKey(new MerchantGroup(BUSINESS_ID, STORE_ID, Direction.OUT, "가나부동산"), Frequency.MONTHLY),
				new Periodicity(Frequency.MONTHLY, 30, 5, 9_500),
				2_500_000L, 30_000L, 3,
				LocalDate.of(2026, 6, 5), LocalDate.of(2026, 8, 5), LocalDate.of(2026, 9, 5), 9_200,
				List.of(901L, 902L, 903L));
		CategoryJudgement judgement = new CategoryJudgement(
				RecurringCategory.RENT, ClassificationSource.MERCHANT_RULE, 9_400,
				"상대방명이 임대료 규칙과 일치한다", false, null, List.of(), null);
		RecurringPatternEntity entity = RecurringPatternEntity.detected(
				"rp_01J0000000000000000000RENT", candidate, judgement,
				CandidateReview.of(candidate, judgement), null, Instant.parse("2026-09-09T00:00:00Z"));

		EvidenceRow evidence = new EvidenceRow(
				0L, "cfe_01J00000000000000000000001",
				OffsetDateTime.of(2026, 8, 5, 9, 12, 0, 0, ZoneOffset.ofHours(9)), 2_500_000L);
		return new RecurringCandidateView(entity, List.of(evidence), 7L, LocalDate.of(2026, 10, 5));
	}
}
