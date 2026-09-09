package com.ssafy.apseogage.simulation.run.domain;

/**
 * 진행 건수의 단위 (FR-JOB-004, 계약 §JOB-01 진행 정보).
 *
 * <p>{@code processedCount=40} 만으로는 프론트가 40일인지 40개 후보인지 모른다.
 * 단계가 바뀌면 단위도 바뀐다 — CALCULATING 은 PERIOD/CANDIDATE, SAVING 은 RESULT 0/1.
 */
public enum ProgressUnit {
	/** Simulation·재평가 — 계산한 기간 구간 수 (일 30 + 월 12). */
	PERIOD,
	/** Optimization — 평가한 후보 수. */
	CANDIDATE,
	/** 저장 단계 — 0/1 → 1/1. */
	RESULT
}
