package com.ssafy.apseogage.simulation.engine.application;

import com.ssafy.apseogage.simulation.engine.domain.TwinSnapshot;
import java.time.LocalDate;

/**
 * Financial Twin Snapshot 을 받아오는 경계 (FIN-I01, CLAUDE.md §6).
 *
 * <p>Simulation 은 {@code financial} 스키마를 읽을 수 없다. Twin 은 Internal REST 로만 받는다.
 * <b>1 SimulationRun = 1 Snapshot</b> — Run 시작 시 한 번 부르고, 후보마다 다시 부르지 않는다.
 *
 * <p>Port 로 나눈 이유는 테스트다. Financial 이 아직 FIN-I01 을 구현하지 않았고,
 * 구현돼도 Worker 테스트가 다른 서비스 기동에 묶이면 안 된다.
 */
public interface TwinSnapshotPort {

	/**
	 * 고정된 버전의 Snapshot 을 받는다.
	 *
	 * <p><b>이 포트는 "최신" 을 요청하지 않는다.</b> Job 은 접수 시점에 고정한 버전으로
	 * 끝까지 계산한다 (BR-020 — "장기 Job 은 시작 시점 Twin 버전으로 완료한다").
	 *
	 * <p>계약 자체는 {@code latest} 를 허용한다 (FIN-I01 §1). 그것을 쓰지 않는 것은
	 * 이 경로의 선택이지 계약의 제약이 아니다 — 이전 주석이 BR-020 을 "서버가 최신을
	 * 해석하지 않는다" 로 읽었으나, BR-020 은 그런 말을 하지 않는다.
	 *
	 * @param twinVersion 접수 시 고정한 버전 번호 (Financial 의 {@code version_no})
	 * @throws TwinUnavailableException Financial 연결 불가·타임아웃·5xx — 재시도 가능
	 * @throws TwinNotFoundException 그 버전이 없다 — 재시도해도 같다
	 */
	Fetched fetch(long businessId, long storeId, long twinVersion, String requestId);

	/**
	 * Snapshot 과 함께 기준일을 돌려준다.
	 *
	 * <p>기준일은 Twin 의 {@code asOf} 다. 시계를 읽지 않으므로 같은 twinVersion 이면 언제 돌려도
	 * 같은 기준일이고, 그래서 같은 결과다 (NFR-001).
	 *
	 * @param twinVersionId Financial 내부 PK. {@code simulation_run.twin_version_id} 에 값 복사한다 (OQ-014)
	 */
	record Fetched(TwinSnapshot snapshot, long twinVersionId, LocalDate baseDate) {
	}

	class TwinUnavailableException extends RuntimeException {
		public TwinUnavailableException(String message, Throwable cause) {
			super(message, cause);
		}
	}

	class TwinNotFoundException extends RuntimeException {
		public TwinNotFoundException(String message) {
			super(message);
		}
	}
}
