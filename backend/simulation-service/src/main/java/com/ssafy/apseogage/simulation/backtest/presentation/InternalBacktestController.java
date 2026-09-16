package com.ssafy.apseogage.simulation.backtest.presentation;

import com.ssafy.apseogage.simulation.backtest.infrastructure.JdbcBacktestRunRepository;
import com.ssafy.apseogage.simulation.backtest.infrastructure.JdbcBacktestRunRepository.PersistedRun;
import com.ssafy.apseogage.simulation.backtest.infrastructure.JdbcBacktestTimelineRepository;
import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * BT-02 내부 API (QA-009 Spec §구현범위 8, docs/api-spec/endpoints/bt.md [BT-02]).
 *
 * <p>호출자는 Gateway 뿐이다 — {@code InternalSimulationResultController}와 같은 방식으로
 * {@code businessId}·{@code storeId} 를 DB 조건에 다시 넣는다(NFR-007).
 *
 * <p><b>{@code @Profile("api")}</b> — worker 전용 프로세스가 두 번째 진입점이 되지 않게 한다.
 *
 * <p>{@code SUCCEEDED} 결과만 {@code 200} 이다. 그 외 상태·실패 원인은 JOB-01 에서 조회한다 —
 * 이 Controller 는 완료 상태를 섞어 반환하지 않는다.
 */
@RestController
@Profile("api")
@RequestMapping("/internal/backtests")
@Tag(name = "Backtest (내부)", description = """
		QA-009 SEED 9→3 Holdout 백테스트 결과 조회 서비스 간 전용 API.
		호출자는 Gateway 뿐이며 사용자 인증·Ownership 은 Gateway 가 이미 검증했다.
		계약 정본: docs/api-spec/endpoints/bt.md [BT-02]""")
public class InternalBacktestController {

	private final JdbcBacktestRunRepository backtestRuns;
	private final JdbcBacktestTimelineRepository backtestTimelines;

	public InternalBacktestController(DataSource dataSource) {
		this.backtestRuns = new JdbcBacktestRunRepository(dataSource);
		this.backtestTimelines = new JdbcBacktestTimelineRepository(dataSource);
	}

	/** BT-02 — 없거나 타 사업장이면 404 BACKTEST_NOT_FOUND. 완료가 아니면 409 BACKTEST_NOT_COMPLETED. */
	@Operation(summary = "BT-02 — 백테스트 결과 조회", description = """
			매출·비용·순현금흐름의 MAE·WAPE 와 실제/예측 월별 그래프, 데이터·모델 버전을 반환한다.
			정확도를 고정 퍼센트로 과장하지 않고 데이터 범위·지표·한계를 함께 표시한다.
			매출·비용 지표는 null + 구조화된 사유다 — 예측값은 생산자가 없어서(OQ-031·OQ-036),
			실제값은 집계 방식이 정해지지 않아서(OQ-053)이며 두 사유는 서로 다르다.""")
	@GetMapping("/{backtestId}")
	public Map<String, Object> report(@PathVariable String backtestId,
			@RequestParam long businessId, @RequestParam long storeId) {
		PersistedRun run = backtestRuns.findByPublicId(businessId, storeId, backtestId(backtestId))
				.orElseThrow(() -> new BusinessException(ErrorCode.BACKTEST_NOT_FOUND));
		if (!"SUCCEEDED".equals(run.status())) {
			// 상태·실패 원인은 JOB-01 이 준다 — 이 Controller 는 완료 결과만 섞이지 않게 지킨다.
			throw new BusinessException(ErrorCode.BACKTEST_NOT_COMPLETED);
		}
		return toResponse(run, backtestTimelines.findMonthlyByBacktestPublicId(run.backtestId()));
	}

	private static Map<String, Object> toResponse(PersistedRun run, java.util.List<Map<String, Object>> monthly) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("backtestId", run.backtestId());

		Map<String, Object> dataset = new LinkedHashMap<>();
		dataset.put("type", run.datasetType());
		dataset.put("seedVersion", run.dataVersion());
		dataset.put("twinVersion", run.twinVersion());
		body.put("dataset", dataset);

		Map<String, Object> trainPeriod = new LinkedHashMap<>();
		trainPeriod.put("from", run.trainStart().atZone(java.time.ZoneOffset.UTC).toLocalDate().toString());
		trainPeriod.put("to", run.trainEnd().atZone(java.time.ZoneOffset.UTC).toLocalDate().toString());
		body.put("trainPeriod", trainPeriod);

		Map<String, Object> testPeriod = new LinkedHashMap<>();
		testPeriod.put("from", run.validationStart().atZone(java.time.ZoneOffset.UTC).toLocalDate().toString());
		testPeriod.put("to", run.validationEnd().atZone(java.time.ZoneOffset.UTC).toLocalDate().toString());
		body.put("testPeriod", testPeriod);

		body.put("evaluationMethod", run.evaluationMethod());
		body.put("sampleCount", run.sampleCount());
		body.put("evaluatedHorizons", java.util.List.of(1, 2, 3));

		// 지표 JSONB 가 비어 있으면 완료로 표시된 행이 실제로는 결과를 갖지 못했다는 뜻이다 —
		// NullPointerException 으로 500 을 내지 않고 미완료와 같은 409 로 돌려준다.
		if (!(run.metricsByHorizon() instanceof Map<?, ?> stored) || stored.isEmpty()) {
			throw new BusinessException(ErrorCode.BACKTEST_NOT_COMPLETED);
		}
		body.put("metrics", stored.get("overall"));
		body.put("metricsByHorizon", stored.get("byHorizon"));
		body.put("benchmarks", run.benchmarks());
		body.put("monthly", monthly);
		body.put("versions", run.versions());
		body.put("limitations", run.limitations());
		return body;
	}

	private static String backtestId(String raw) {
		return PublicId.parse(PublicId.Prefix.BACKTEST, raw).value();
	}
}
