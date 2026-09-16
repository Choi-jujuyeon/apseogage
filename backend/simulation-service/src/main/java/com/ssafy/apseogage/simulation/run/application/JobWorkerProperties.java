package com.ssafy.apseogage.simulation.run.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Worker 실행 시간값 (계약 §INF-004 Lease·Timeout·취소).
 *
 * <p>기본값은 승인된 초기값이다 — heartbeat 10초 / lease 30초 / 시도 3회 /
 * Simulation·재평가 60초 / Optimization 30초 / Backtest 120초. <b>환경설정으로 분리</b>해
 * 성능 측정 후 조정한다.
 *
 * <p>Backtest 가 Simulation 값을 재사용하지 않는 이유는 계약이 그렇게 정했기 때문이다 —
 * {@code docs/api-spec/simulation-job-contract.md} "Backtest timeout 은 별도 환경설정으로
 * 분리하고 9→3 기준 실측 전 다른 작업의 값을 재사용하지 않는다". 120초는 실측 전 임시값이다.
 * 코드 상수로 박으면 운영에서 바꿀 때마다 배포가 필요하다.
 *
 * <p>lease 가 heartbeat 의 3배인 이유: heartbeat 한 번이 GC·DB 지연으로 늦어도
 * 그 다음이 lease 안에 들어오게 두 번의 여유를 준다. 1배면 정상 실행이 복구 대상이 된다.
 */
@ConfigurationProperties(prefix = "apseogage.job")
public record JobWorkerProperties(
		Duration heartbeatInterval,
		Duration leaseDuration,
		int maxAttempts,
		Duration simulationTimeout,
		Duration optimizationTimeout,
		Duration backtestTimeout,
		int workerThreads) {

	public JobWorkerProperties {
		heartbeatInterval = heartbeatInterval == null ? Duration.ofSeconds(10) : heartbeatInterval;
		leaseDuration = leaseDuration == null ? Duration.ofSeconds(30) : leaseDuration;
		maxAttempts = maxAttempts <= 0 ? 3 : maxAttempts;
		simulationTimeout = simulationTimeout == null ? Duration.ofSeconds(60) : simulationTimeout;
		optimizationTimeout = optimizationTimeout == null ? Duration.ofSeconds(30) : optimizationTimeout;
		backtestTimeout = backtestTimeout == null ? Duration.ofSeconds(120) : backtestTimeout;
		workerThreads = workerThreads <= 0 ? 4 : workerThreads;
		if (!leaseDuration.minus(heartbeatInterval).isPositive()) {
			throw new IllegalArgumentException(
					"lease 는 heartbeat 보다 길어야 한다: lease=" + leaseDuration
							+ " heartbeat=" + heartbeatInterval);
		}
	}

	/** jobType 별 실행 제한. 모르는 타입은 보수적으로 Simulation 값을 쓴다. */
	public Duration timeoutFor(String jobType) {
		return switch (jobType == null ? "" : jobType) {
			case "OPTIMIZATION" -> optimizationTimeout;
			case "BACKTEST" -> backtestTimeout;
			default -> simulationTimeout;
		};
	}
}
