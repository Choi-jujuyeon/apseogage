# FR-JOB — 비동기 작업

> ID 접두사: `FR-JOB` · 요구사항 수: 9 · 기준 버전: v1.5

이 문서는 비동기 작업 영역의 기능 요구사항 정본이다. 공통 관리 규칙은 [Requirements 안내](README.md)를 따른다.

<!-- GENERATED_RELATED_WORK_ITEMS_START -->
## 관련 구현 업무

아래 업무를 선택하면 통합 요구사항 정의서의 상세 동작·예외·완료 기준으로 이동한다.

<details>
<summary>관련 구현 업무 7건 보기</summary>

| 업무 ID | 업무명 | 담당자 | 우선순위 | 연결 요구사항 |
| --- | --- | --- | --- | --- |
| [BE-003](../요구사항%20정의서.md#work-be-003) | 데이터 소스 등록·연결 요약·상태·재시도 API 구현 | 김민서 | Highest | FR-JOB-009 |
| [BE-042](../요구사항%20정의서.md#work-be-042) | 공통 비동기 Job 상태·재시도·멱등성 API 구현 | 최태선 | High | FR-JOB-001, FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-005, FR-JOB-006, FR-JOB-007, FR-JOB-008, FR-JOB-009 |
| [FE-020](../요구사항%20정의서.md#work-fe-020) | Initial Sync·Simulation·SAVED 재평가 Job 상태 UI 구현 | FE 담당자 | High | FR-JOB-001, FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-005, FR-JOB-006, FR-JOB-007, FR-JOB-008, FR-JOB-009 |
| [FE-024](../요구사항%20정의서.md#work-fe-024) | AI에게 물어보기·출처·근거·한계 화면 구현 | 고대영 | High | FR-JOB-001, FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-005, FR-JOB-006, FR-JOB-007 |
| [INF-004](../요구사항%20정의서.md#work-inf-004) | 장기 Simulation·Optimization·재평가 비동기 Job 구성 | 최태선 | High | FR-JOB-001, FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-005, FR-JOB-006, FR-JOB-007, FR-JOB-008 |
| [INF-009](../요구사항%20정의서.md#work-inf-009) | Kafka Producer·Consumer·비동기 실행 구조 구성 | 최태선 | High | FR-JOB-001, FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-005, FR-JOB-006, FR-JOB-007, FR-JOB-008 |
| [QA-007](../요구사항%20정의서.md#work-qa-007) | AI 카드 요약·결과 설명·근거 기반 질의응답 안전 평가 | 고대영 | High | FR-JOB-001, FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-005, FR-JOB-006, FR-JOB-007 |

</details>
<!-- GENERATED_RELATED_WORK_ITEMS_END -->

| ID | 요구사항 | 인수 조건 | 우선순위 |
| --- | --- | --- | --- |
| FR-JOB-001 | 동기화·Import, 장기 Simulation·Optimization·ACTIVE 시나리오 재평가와 AI 답변 생성은 비동기 Job으로 식별해야 한다. | 각 장기 요청에 `jobId`와 `requestId`가 존재하고 AI 답변 Job은 `AI_ANSWER` 유형을 사용하며 편집기 PREVIEW와 구분된다. | Highest |
| FR-JOB-002 | Job 상태를 `QUEUED`, `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELLED`로 구분해야 한다. | API·DB·화면이 같은 상태값을 사용한다. | Highest |
| FR-JOB-003 | 장기 Simulation·Optimization·재평가와 AI 답변 생성 접수 시 완료를 기다리지 않고 즉시 Job 식별자를 반환해야 한다. | Client는 Polling 또는 SSE 상태 조회로 진행 상황과 최종 결과 위치를 확인한다. | Highest |
| FR-JOB-004 | Client는 진행 단계·처리 수·실패 원인을 표시해야 한다. | 새로고침 후에도 진행 중 Job을 복원하고 `AI_ANSWER` 성공 결과의 `resultRef.type=AI_MESSAGE`, `resultRef.id=assistantMessageId`로 답변을 조회한다. | Highest |
| FR-JOB-005 | 실패 Job은 안전한 경우 재시도할 수 있어야 한다. | 재시도가 중복 거래·중복 결과를 만들지 않는다. | Highest |
| FR-JOB-006 | 동일 idempotency key의 요청은 중복 실행하지 않아야 한다. | 기존 Job 또는 결과를 반환한다. | Highest |
| FR-JOB-007 | 실행 중 Twin이 갱신되어도 시작 버전으로 완료해야 한다. | 완료 후 최신 버전 재실행을 안내한다. | Highest |
| FR-JOB-008 | 사용자는 장기 탐색 Job을 취소할 수 있어야 한다. | 취소된 Job은 최종 저장 결과로 사용되지 않는다. | Medium |
| FR-JOB-009 | Initial Sync는 POS 조회·계좌 조회·정산 대사·거래 분류·반복 흐름 탐지 단계를 구분해 진행 상태를 제공해야 한다. | 단계별 처리 건수·완료·실패 상태를 표시하고 일부 실패 시 성공 데이터와 실패 범위를 구분한다. | Highest |
