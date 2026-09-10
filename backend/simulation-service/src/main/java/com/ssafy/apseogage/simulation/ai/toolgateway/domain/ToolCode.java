package com.ssafy.apseogage.simulation.ai.toolgateway.domain;

import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <b>Allowlist 그 자체다.</b> 여기 없는 Tool 은 존재하지 않는다 (AI 경계 가이드 §5).
 *
 * <p>이 목록을 설정 파일이나 프롬프트에서 읽지 않는다. 그러면 배포 없이 Tool 이 늘어날 수 있고,
 * 그 순간 "무엇을 실행할 수 있는가"가 코드 밖으로 나간다. enum 이라 컴파일 시점에 고정된다.
 *
 * <p><b>쓰기 Tool 은 아예 없다.</b> "등록하되 조건으로 거른다"가 아니다 (FR-AI-020).
 * 조건은 언젠가 뒤집히지만 없는 값은 뒤집히지 않는다. 송금·계정 변경·시나리오 활성화를
 * 넣고 싶으면 이 enum 을 고쳐야 하고, 그건 리뷰를 거친다.
 *
 * <p><b>{@code businessId}·{@code storeId}·{@code scenarioId} 를 파라미터로 선언하지 않는다.</b>
 * LLM 이 그 값을 고를 수 있으면 프롬프트 인젝션으로 남의 가게를 조회할 수 있다.
 * 범위는 {@link AiRequestContext} 에서만 온다 (FR-AI-016, NFR-007).
 */
public enum ToolCode {

	/** 요청에 지정된 저장 계획과 그 버전을 읽는다. */
	SCENARIO_READ(CapabilityCode.PLAN_RESULT_READ, List.of(),
			"사용자가 저장한 계획의 이름·상태·운영 유형"),

	/** 요청에 지정된 계획의 계산 결과와 월별 흐름을 읽는다. */
	SIMULATION_RESULT_READ(CapabilityCode.PLAN_RESULT_READ, List.of(),
			"계획의 계산 결과: 최저 잔액·최대 부족액·안전마진·기말 잔액과 "
					+ "자금 부족·회복 시점, 월별 현금 흐름"),

	/**
	 * 현재 사업장의 집계된 매출·비용·순현금흐름·정산을 읽는다.
	 *
	 * <p>기간은 LLM 이 고를 수 있다 — "9월 매출"과 "지난 3개월"은 사용자 질문에서 나온다.
	 * 범위(누구의 데이터인가)와 달리 기간(어느 구간인가)은 권한 경계가 아니다.
	 */
	STORE_FINANCIAL_READ(CapabilityCode.STORE_FINANCIAL_READ, List.of(
			new Param("from", ParamRule.ISO_LOCAL_DATE, true),
			new Param("to", ParamRule.ISO_LOCAL_DATE, true)),
			"내 가게의 확정 실적: 월별 매출·재료비·인건비·임대료·현금 유입/유출·"
					+ "순현금흐름·재료비 비중과 현재 현금 잔액. 기간은 최대 12개월"),

	/** 허용된 외부 상권 지표를 읽는다. */
	COMMERCIAL_AREA_READ(CapabilityCode.COMMERCIAL_AREA_READ, List.of(
			new Param("metric", ParamRule.NON_BLANK, true)),
			"같은 업종·지역의 외부 상권 지표");

	private final CapabilityCode capability;
	private final List<Param> parameters;
	private final String description;

	ToolCode(CapabilityCode capability, List<Param> parameters, String description) {
		this.capability = capability;
		this.parameters = List.copyOf(parameters);
		this.description = description;
	}

	public CapabilityCode capability() {
		return capability;
	}

	public List<Param> parameters() {
		return parameters;
	}

	/**
	 * 이 Tool 이 무엇을 조회하는지 ({@code AI-I01} 의 {@code availableTools[].description}).
	 *
	 * <p><b>여기 두는 이유.</b> AI 가 Tool 을 고르는 근거이므로 Allowlist 와 같은 곳에
	 * 있어야 한다. 클라이언트나 설정에 두면 Tool 을 늘릴 때 설명을 빠뜨릴 수 있고,
	 * 그러면 AI 가 그 Tool 을 영원히 고르지 않는다.
	 *
	 * <p>사용자에게 보이는 문구가 아니다 — 화면 문구는 {@link CapabilityCode} 쪽이다.
	 */
	public String description() {
		return description;
	}

	public Optional<Param> parameter(String name) {
		return parameters.stream().filter(p -> p.name().equals(name)).findFirst();
	}

	/**
	 * LLM 이 제안한 문자열 이름을 Tool 로 바꾼다. <b>Allowlist 를 강제하는 유일한 경계다.</b>
	 *
	 * <p>모르는 이름은 여기서 끝난다. 쓰기 Tool 이름을 제안해도 같다 — 이 enum 에 없으므로
	 * 존재하지 않는 Tool 요청과 구분되지 않는다.
	 *
	 * <p>어떤 이름이 있는지 오류 메시지에 나열하지 않는다. 내부 Tool 이름은 공개 대상이 아니다
	 * (AI-10 — "내부 Tool 이름을 노출하지 않음").
	 */
	public static ToolCode resolve(String wireName) {
		if (wireName == null || wireName.isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "요청한 조회 기능을 사용할 수 없습니다.");
		}
		for (ToolCode code : values()) {
			if (code.name().equals(wireName)) {
				return code;
			}
		}
		throw new BusinessException(ErrorCode.VALIDATION_ERROR, "요청한 조회 기능을 사용할 수 없습니다.");
	}

	/** 선언된 파라미터 하나. */
	public record Param(String name, ParamRule rule, boolean required) {
	}

	/**
	 * 파라미터 값의 허용 형태.
	 *
	 * <p>형식 검증까지만 한다. "from 이 to 보다 앞인가" 같은 파라미터 사이의 의미 규칙은
	 * 각 Tool 이 판단한다 — 그건 도메인 지식이고 Tool 마다 다르다.
	 */
	public enum ParamRule {

		NON_BLANK {
			@Override
			public boolean accepts(String value) {
				return value != null && !value.isBlank() && value.length() <= MAX_LENGTH;
			}
		},

		POSITIVE_LONG {
			@Override
			public boolean accepts(String value) {
				if (value == null) {
					return false;
				}
				try {
					return Long.parseLong(value) > 0;
				} catch (NumberFormatException e) {
					return false;
				}
			}
		},

		ISO_LOCAL_DATE {
			@Override
			public boolean accepts(String value) {
				if (value == null) {
					return false;
				}
				try {
					LocalDate.parse(value);
					return true;
				} catch (DateTimeParseException e) {
					return false;
				}
			}
		};

		/** 값이 길면 프롬프트·로그를 오염시킬 수 있다. */
		private static final int MAX_LENGTH = 200;

		public abstract boolean accepts(String value);
	}

	/**
	 * 어떤 Tool 도 파라미터로 받지 않는 예약 이름.
	 *
	 * <p>LLM 이 이 키를 실어 보내면 <b>버린다.</b> 거절이 아니라 폐기인 이유는,
	 * 모델이 습관적으로 범위를 실어 보내는 것은 흔한 일이고 그걸 오류로 만들면
	 * 정상 질문이 실패한다. 값을 신뢰하지 않으면 그것으로 충분하다.
	 */
	public static final Set<String> RESERVED_PARAMETERS =
			Set.of("businessId", "storeId", "userId", "scenarioId",
					"twinVersion", "scenarioVersion");

	/** 선언된 파라미터 이름만 남긴 사본. 검증기가 쓴다. */
	public Map<String, Param> parameterIndex() {
		return parameters.stream()
				.collect(Collectors.toUnmodifiableMap(Param::name, p -> p));
	}
}
