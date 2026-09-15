package com.ssafy.apseogage.simulation.run.presentation;

import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.run.application.SimulationResultQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SIM-02·SIM-03 내부 API (docs/api-spec/internal/simulation.md, docs/api-spec/endpoints/sim.md).
 *
 * <p>호출자는 Gateway 뿐이다. {@code businessId}·{@code storeId} 는 Gateway 가 이미 검증한
 * 권한 문맥으로 신뢰하되, 조회는 {@link SimulationResultQuery} 가 DB 조건에 다시 넣는다 (NFR-007) —
 * {@code InternalSimulationJobController} 와 같은 방식이다.
 *
 * <p><b>{@code @Profile("api")}</b> — worker 전용 프로세스가 두 번째 진입점이 되지 않게 한다.
 *
 * <p>Gateway 의 공개 프록시 Controller(`/api/v1/businesses/{businessId}/stores/{storeId}/
 * simulation-results/**`)는 이번 범위가 아니다 — SIM-01(Job 접수)도 아직 그 단계까지 가지 않은
 * 기존 관례를 따른다.
 */
@RestController
@Profile("api")
@RequestMapping("/internal/simulation-results")
@Tag(name = "Simulation Result (내부)", description = """
		시뮬레이션 결과 리포트·일별 상세 조회 서비스 간 전용 API.
		호출자는 Gateway 뿐이며 사용자 인증·Ownership 은 Gateway 가 이미 검증했다.
		계약 정본: docs/api-spec/endpoints/sim.md [SIM-02]·[SIM-03]""")
public class InternalSimulationResultController {

	private final SimulationResultQuery query;

	public InternalSimulationResultController(SimulationResultQuery query) {
		this.query = query;
	}

	/** SIM-02 — 없거나 타 사업장이면 404 RESULT_NOT_FOUND. */
	@Operation(summary = "SIM-02 — 시뮬레이션 결과 리포트 조회", description = """
			WHEN·HOW MUCH·WHY·WHAT IF 결과와 12개월 리포트 구성에 필요한 저장값을 반환한다.
			조회 시점에 다시 계산하지 않는다 — Engine 이 만든 값을 그대로 옮긴다.""")
	@GetMapping("/{resultId}")
	public Map<String, Object> report(@PathVariable String resultId,
			@RequestParam long businessId, @RequestParam long storeId) {
		return query.report(businessId, storeId, resultId(resultId));
	}

	/** SIM-03 — {@code from}/{@code to} 는 함께 생략하거나 함께 지정한다. */
	@Operation(summary = "SIM-03 — 일별 상세 조회", description = """
			30일 구간의 날짜별 시작·종료 잔액·유입·유출과 이벤트 목록을 반환한다.
			from/to 를 함께 생략하면 저장된 30일 전체, 한쪽만 주거나 저장 범위를 벗어나면
			400 INVALID_DATE_RANGE 다.""")
	@GetMapping("/{resultId}/daily")
	public Map<String, Object> daily(@PathVariable String resultId,
			@RequestParam long businessId, @RequestParam long storeId,
			@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		if ((from == null) != (to == null)) {
			throw new BusinessException(ErrorCode.INVALID_DATE_RANGE);
		}
		return query.daily(businessId, storeId, resultId(resultId), from, to);
	}

	/** 형식이 틀린 값은 DB 까지 가기 전에 400 으로 끊는다 (PublicId.parse). */
	private static String resultId(String raw) {
		return PublicId.parse(PublicId.Prefix.RESULT, raw).value();
	}
}
