package com.ssafy.apseogage.simulation.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.apseogage.simulation.ai.chat.application.ChatMetricAssembler;
import com.ssafy.apseogage.simulation.ai.chat.domain.AnswerSource;
import com.ssafy.apseogage.simulation.ai.summary.domain.MetricUnit;
import com.ssafy.apseogage.simulation.ai.summary.domain.SummaryMetric;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.SourceType;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolBasis;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolCode;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.ToolResult;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 외부 상권 근거의 조립 (AI-010-2, {@code S15P21A308-392}).
 *
 * <p><b>파생 지표가 이 작업의 핵심이다.</b> "상권 평균 대비 1.4배" 를 Backend 가 만들지
 * 않으면 AI 가 나누게 되고, 그 숫자는 {@code metrics} 에 없어 {@code SummaryVerifier} 가
 * 답변 전체를 폐기한다 — 비교 질문이 구조적으로 실패한다 (Spec §핵심 설계 3).
 *
 * <p>그래서 여기서 확인하는 것은 "값이 나오는가" 보다 <b>만들면 안 될 때 안 만드는가</b>다.
 */
class ChatMetricAssemblerCommercialAreaTest {

	private final ChatMetricAssembler assembler = new ChatMetricAssembler();

	private static final ToolBasis BASIS = new ToolBasis(14L, null);

	private static final OffsetDateTime UPDATED =
			OffsetDateTime.of(2026, 8, 1, 0, 0, 0, 0, ZoneOffset.ofHours(9));
	private static final OffsetDateTime RETRIEVED =
			OffsetDateTime.of(2026, 9, 16, 10, 5, 3, 0, ZoneOffset.ofHours(9));

	private static ToolResult ok(ToolCode code, Map<String, Object> payload) {
		return ToolResult.succeeded(code, payload, BASIS, 12L);
	}

	/** {@code CommercialAreaReadTool} 이 실제로 담는 키. 어긋나면 조용히 증적이 빈다. */
	private static Map<String, Object> areaPayload() {
		Map<String, Object> row = new LinkedHashMap<>();
		row.put("adminDongCode", "11440700");
		row.put("adminDongName", "성수2가3동");
		row.put("serviceIndustryCode", "CS100001");
		row.put("serviceIndustryName", "한식음식점");
		row.put("baseYearQuarter", "20262");
		row.put("periodFrom", "2026-04-01");
		row.put("periodTo", "2026-06-30");
		row.put("totalSalesAmount", 9_000_000_000L);
		row.put("totalSalesCount", 300_000L);
		row.put("storeCount", 300);
		// 9,000,000,000 / 300 / 3 = 10,000,000
		row.put("averageMonthlySales", 10_000_000L);
		row.put("storeCountQuarterMismatch", false);
		row.put("provider", "서울열린데이터광장");
		row.put("dataset", "서울시 상권분석서비스(추정매출-행정동)");
		row.put("datasetUrl", "https://data.seoul.go.kr/dataList/OA-22175/S/1/datasetView.do");
		row.put("sourceUpdatedAt", UPDATED);
		row.put("retrievedAt", RETRIEVED);
		row.put("freshness", "CURRENT");
		return row;
	}

	/** {@code StoreFinancialReadTool} payload. 지정한 달의 매출만 채운다. */
	private static Map<String, Object> storePayload(Map<String, Long> salesByMonth) {
		List<Map<String, Object>> monthly = new ArrayList<>();
		salesByMonth.forEach((month, sales) -> {
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("month", month);
			row.put("sales", sales);
			monthly.add(row);
		});

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("from", "2026-04-01");
		payload.put("to", "2026-06-30");
		payload.put("twinVersion", 14L);
		payload.put("monthly", monthly);
		return payload;
	}

	private static SummaryMetric metric(ChatMetricAssembler.Assembled result, String code) {
		return result.metrics().stream()
				.filter(m -> m.code().equals(code))
				.findFirst()
				.orElse(null);
	}

	// ────────────────────────────────────────────────────────────

	@Nested
	@DisplayName("상권 지표와 증적")
	class AreaMetrics {

		@Test
		@DisplayName("월평균 매출과 점포 수가 확정 수치로 올라온다")
		void mapsAreaMetrics() {
			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(metric(result, "AREA_AVG_MONTHLY_SALES")).satisfies(m -> {
				assertThat(m.value()).isEqualByComparingTo(BigDecimal.valueOf(10_000_000L));
				assertThat(m.unit()).isEqualTo(MetricUnit.KRW);
				assertThat(m.from()).isEqualTo(LocalDate.of(2026, 4, 1));
				assertThat(m.to()).isEqualTo(LocalDate.of(2026, 6, 30));
			});

			assertThat(metric(result, "AREA_STORE_COUNT")).satisfies(m -> {
				assertThat(m.value()).isEqualByComparingTo(BigDecimal.valueOf(300));
				assertThat(m.unit()).isEqualTo(MetricUnit.COUNT);
			});
		}

		@Test
		@DisplayName("EXTERNAL 출처에 제공 기관·지역·기간·갱신 시점이 모두 채워진다")
		void fillsEveryRequiredEvidenceField() {
			// 계약이 EXTERNAL 일 때 필수로 정의하는 필드들이다 (ai.md §AI-11).
			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(result.sources()).singleElement().satisfies(s -> {
				assertThat(s.type()).isEqualTo(SourceType.EXTERNAL);
				assertThat(s.label()).isEqualTo("성수2가3동 한식음식점");
				assertThat(s.referenceId()).as("EXTERNAL 이면 reference 는 null 이다").isNull();

				AnswerSource.External e = s.external();
				assertThat(e.provider()).isEqualTo("서울열린데이터광장");
				assertThat(e.dataset()).isEqualTo("서울시 상권분석서비스(추정매출-행정동)");
				assertThat(e.regionCode()).isEqualTo("11440700");
				assertThat(e.regionName()).isEqualTo("성수2가3동");
				assertThat(e.periodFrom()).isEqualTo(LocalDate.of(2026, 4, 1));
				assertThat(e.periodTo()).isEqualTo(LocalDate.of(2026, 6, 30));
				assertThat(e.updatedAt()).isEqualTo(UPDATED);
				assertThat(e.retrievedAt()).isEqualTo(RETRIEVED);
				assertThat(e.freshness()).isEqualTo("CURRENT");
				assertThat(e.navigationHref())
						.as("적재 시 고정한 URL 이다. LLM 이 만든 값이 아니다")
						.isEqualTo("https://data.seoul.go.kr/dataList/OA-22175/S/1/datasetView.do");
			});
		}

		@Test
		@DisplayName("STORE 출처에는 외부 증적이 붙지 않는다")
		void internalSourcesCarryNoEvidence() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-05", 14_000_000L)))));

			assertThat(result.sources()).singleElement().satisfies(s -> {
				assertThat(s.type()).isEqualTo(SourceType.STORE);
				assertThat(s.external()).isNull();
				assertThat(s.resourceType()).isEqualTo("FINANCIAL_TWIN");
			});
		}

		@Test
		@DisplayName("자료가 오래되면 freshness 가 STALE 로 전달된다")
		void marksStaleEvidence() {
			Map<String, Object> payload = areaPayload();
			payload.put("freshness", "STALE");

			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, payload)));

			assertThat(result.sources()).singleElement()
					.extracting(s -> s.external().freshness())
					.isEqualTo("STALE");
		}

		@Test
		@DisplayName("점포수가 없으면 평균 지표를 만들지 않는다 — 0으로 나누지 않는다")
		void noAverageWithoutDenominator() {
			Map<String, Object> payload = areaPayload();
			payload.put("storeCount", null);
			payload.put("averageMonthlySales", null);

			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, payload)));

			assertThat(metric(result, "AREA_AVG_MONTHLY_SALES")).isNull();
			assertThat(metric(result, "AREA_STORE_COUNT")).isNull();
			assertThat(result.sources())
					.as("평균을 못 내도 출처는 남는다 — 총매출은 답할 수 있다")
					.hasSize(1);
		}
	}

	// ────────────────────────────────────────────────────────────

	@Nested
	@DisplayName("분류 근거 부재 (S15P21A308-447)")
	class Unclassified {

		/** 분류된 거래가 없을 때 FIN-I02 가 보내는 모양 — 키는 있고 값이 null 이다. */
		private static Map<String, Object> unclassifiedStorePayload() {
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("month", "2026-05");
			row.put("cashIn", 14_000_000L);
			row.put("cashOut", 9_000_000L);
			row.put("netCashFlow", 5_000_000L);
			row.put("sales", null);
			row.put("materialCost", null);
			row.put("laborCost", null);
			row.put("rent", null);
			row.put("materialCostRatio", null);

			Map<String, Object> payload = new LinkedHashMap<>();
			payload.put("from", "2026-05-01");
			payload.put("to", "2026-05-31");
			payload.put("twinVersion", 14L);
			payload.put("monthly", List.of(row));
			return payload;
		}

		@Test
		@DisplayName("항목별 금액이 null 이면 확정 수치로 싣지 않는다")
		void nullItemsAreNotCitable() {
			// 0 으로 실으면 AI 가 "매출은 0원입니다" 라고 말해도 교차검증을 통과한다.
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, unclassifiedStorePayload())));

			assertThat(result.metrics())
					.extracting(SummaryMetric::code)
					.doesNotContain("SALES_2026_05", "MATERIAL_COST_2026_05",
							"LABOR_COST_2026_05", "RENT_2026_05");
		}

		@Test
		@DisplayName("방향 기준 집계는 그대로 나간다 — 분류와 무관하다")
		void directionBasedMetricsSurvive() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, unclassifiedStorePayload())));

			assertThat(result.metrics())
					.extracting(SummaryMetric::code)
					.contains("CASH_IN_2026_05", "CASH_OUT_2026_05", "NET_CASH_FLOW_2026_05");
		}

		@Test
		@DisplayName("항목이 빠진 이유를 한계로 알린다 — 구획을 조용히 지우지 않는다")
		void reasonIsShown() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, unclassifiedStorePayload())));

			assertThat(result.limitations())
					.anySatisfy(l -> assertThat(l).contains("거래가 아직 분류되지 않아"));
		}

		@Test
		@DisplayName("분류가 돼 있으면 한계를 붙이지 않는다")
		void noNoticeWhenClassified() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-05", 14_000_000L)))));

			assertThat(result.limitations()).isEmpty();
		}
	}

	@Nested
	@DisplayName("한계 문구 — Backend 가 주입한다")
	class Limitations {

		@Test
		@DisplayName("외부 근거를 쓰면 백분위 불가가 항상 붙는다")
		void alwaysStatesPercentileIsUnavailable() {
			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(result.limitations())
					.anySatisfy(l -> assertThat(l).contains("상위 몇 퍼센트"));
		}

		@Test
		@DisplayName("내부 근거만 쓴 답변에는 붙지 않는다")
		void internalOnlyAnswerHasNoAreaLimitation() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-05", 14_000_000L)))));

			assertThat(result.limitations()).isEmpty();
		}

		@Test
		@DisplayName("매출과 점포수의 기준 분기가 다르면 그 사실을 남긴다")
		void statesQuarterMismatch() {
			Map<String, Object> payload = areaPayload();
			payload.put("storeCountQuarterMismatch", true);

			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, payload)));

			assertThat(result.limitations())
					.anySatisfy(l -> assertThat(l).contains("기준 분기가 서로 달라"));
		}
	}

	// ────────────────────────────────────────────────────────────

	@Nested
	@DisplayName("STORE × EXTERNAL 파생 비율")
	class DerivedRatio {

		@Test
		@DisplayName("겹치는 달의 평균으로 상권 대비 비율을 만든다")
		void derivesRatioFromOverlappingMonths() {
			// 2026Q2 의 세 달 평균 = (12M + 14M + 16M) / 3 = 14M
			// 상권 월평균 10M → 140.0%
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(new LinkedHashMap<>(Map.of(
							"2026-04", 12_000_000L,
							"2026-05", 14_000_000L,
							"2026-06", 16_000_000L)))),
					ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO")).satisfies(m -> {
				assertThat(m.value()).isEqualByComparingTo(BigDecimal.valueOf(140.0));
				assertThat(m.unit())
						.as("MetricUnit 에 새 값을 만들지 않는다")
						.isEqualTo(MetricUnit.PERCENT);
				assertThat(m.from())
						.as("기간은 내 가게 쪽이다. 상권 기준 기간은 sources[].period 로 따로 간다")
						.isEqualTo(LocalDate.of(2026, 4, 1));
				assertThat(m.to()).isEqualTo(LocalDate.of(2026, 6, 30));
			});
		}

		@Test
		@DisplayName("겹치는 달만 센다 — 분기 밖의 달은 평균에 들어가지 않는다")
		void ignoresMonthsOutsideTheQuarter() {
			// 2026-05 만 2026Q2 안이다. 2026-08 은 다음 분기라 무시된다.
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(new LinkedHashMap<>(Map.of(
							"2026-05", 20_000_000L,
							"2026-08", 2_000_000L)))),
					ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO").value())
					.as("8월이 섞이면 110% 로 떨어진다")
					.isEqualByComparingTo(BigDecimal.valueOf(200.0));
		}

		@Test
		@DisplayName("겹치는 달이 없으면 만들지 않는다")
		void noRatioWithoutOverlap() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-09", 14_000_000L))),
					ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO"))
					.as("3분기 매출을 2분기 상권 평균과 나눈 값은 의미가 없다")
					.isNull();
		}

		@Test
		@DisplayName("내 가게 근거가 없으면 만들지 않는다")
		void noRatioWithoutStoreEvidence() {
			ChatMetricAssembler.Assembled result =
					assembler.assemble(List.of(ok(ToolCode.COMMERCIAL_AREA_READ, areaPayload())));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO")).isNull();
		}

		@Test
		@DisplayName("상권 근거가 없으면 만들지 않는다")
		void noRatioWithoutAreaEvidence() {
			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-05", 14_000_000L)))));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO")).isNull();
		}

		@Test
		@DisplayName("상권 평균이 없으면 만들지 않는다 — 0으로 나누지 않는다")
		void noRatioWithoutAreaAverage() {
			Map<String, Object> payload = areaPayload();
			payload.put("storeCount", 0);
			payload.put("averageMonthlySales", null);

			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-05", 14_000_000L))),
					ok(ToolCode.COMMERCIAL_AREA_READ, payload)));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO")).isNull();
		}

		@Test
		@DisplayName("증적이 없으면 상권 결과 자체를 버리므로 비율도 없다")
		void noRatioWhenEvidenceMissing() {
			Map<String, Object> payload = areaPayload();
			payload.remove("provider");

			ChatMetricAssembler.Assembled result = assembler.assemble(List.of(
					ok(ToolCode.STORE_FINANCIAL_READ, storePayload(Map.of("2026-05", 14_000_000L))),
					ok(ToolCode.COMMERCIAL_AREA_READ, payload)));

			assertThat(metric(result, "STORE_VS_AREA_AVG_RATIO")).isNull();
			assertThat(result.sources())
					.as("내 가게 출처만 남는다")
					.singleElement()
					.extracting(AnswerSource::type)
					.isEqualTo(SourceType.STORE);
		}
	}
}
