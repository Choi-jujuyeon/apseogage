# FR-JOB — 비동기 작업

> ID 접두사: `FR-JOB` · 요구사항 수: 9 · 기준 버전: v1.4

이 문서는 비동기 작업 영역의 기능 요구사항 정본이다. 공통 관리 규칙은 [Requirements 안내](README.md)를 따른다.

| ID | 요구사항 | 인수 조건 | 우선순위 |
| --- | --- | --- | --- |
| FR-JOB-001 | 동기화·Import와 장기 Simulation·Optimization·ACTIVE 시나리오 재평가는 비동기 Job으로 식별해야 한다. | 각 장기 요청에 `jobId`와 `requestId`가 존재하며 편집기 PREVIEW와 구분된다. | Highest |
| FR-JOB-002 | Job 상태를 `QUEUED`, `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELLED`로 구분해야 한다. | API·DB·화면이 같은 상태값을 사용한다. | Highest |
| FR-JOB-003 | 장기 Simulation·Optimization·재평가 접수 시 계산 완료를 기다리지 않고 즉시 Job 식별자를 반환해야 한다. | Client는 Polling 또는 SSE 상태 조회로 진행 상황과 최종 결과 위치를 확인한다. | Highest |
| FR-JOB-004 | Client는 진행 단계·처리 수·실패 원인을 표시해야 한다. | 새로고침 후에도 진행 중 Job을 복원한다. | Highest |
| FR-JOB-005 | 실패 Job은 안전한 경우 재시도할 수 있어야 한다. | 재시도가 중복 거래·중복 결과를 만들지 않는다. | Highest |
| FR-JOB-006 | 동일 idempotency key의 요청은 중복 실행하지 않아야 한다. | 기존 Job 또는 결과를 반환한다. | Highest |
| FR-JOB-007 | 실행 중 Twin이 갱신되어도 시작 버전으로 완료해야 한다. | 완료 후 최신 버전 재실행을 안내한다. | Highest |
| FR-JOB-008 | 사용자는 장기 탐색 Job을 취소할 수 있어야 한다. | 취소된 Job은 최종 저장 결과로 사용되지 않는다. | Medium |
| FR-JOB-009 | Initial Sync는 POS 조회·계좌 조회·정산 대사·거래 분류·반복 흐름 탐지 단계를 구분해 진행 상태를 제공해야 한다. | 단계별 처리 건수·완료·실패 상태를 표시하고 일부 실패 시 성공 데이터와 실패 범위를 구분한다. | Highest |
