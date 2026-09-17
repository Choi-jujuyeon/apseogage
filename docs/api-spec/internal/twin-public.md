# FIN-I21~27 — 최초 분석 작업·동결된 공개 Twin 자료

2026-09-16 BE-020 사용자 승인 구현 범위. Financial 제공 / Gateway 소비.
[공개 부분 결과](../twin-public-partial.md), [공통 내부 규약](../common.md#13-내부-호출-규약-internal-rest)을 따른다.
공개 ID를 내부 PK로 바꾸는 책임은 Gateway의 권한 문맥이며 브라우저는 이 경로를 직접 호출하지 않는다.

번호 확인: 조회한 원격 매장 온보딩 작업에서 FIN-I20을 사용하므로 이 작업은 FIN-I21부터 배정했다.
이전 FIN-I01~20의 의미와 경로를 재사용하지 않는다. 미푸시 작업 예약 여부까지 보장하는 것은 아니다.

| ID | Method / path | 필수 범위 | 응답 |
|---|---|---|---|
| FIN-I21 | POST `/internal/twin-builds` | user/business/store | 202 신규, 200 같은 키 재조회 |
| FIN-I22 | GET `/internal/twin-builds/jobs/{jobId}` | user/business | `{storeId,job}`; Gateway에서 원본 매장 권한 추가 검증 |
| FIN-I23 | POST `/internal/twin-builds/jobs/{jobId}/retry` | user/business/store | 202/200 `{storeId,job}` |
| FIN-I24 | GET `/internal/twin-builds/current-job` | user/business/store | 최신 같은 매장 `{storeId,job}`, 없으면 JOB_NOT_FOUND |
| FIN-I25 | GET `/internal/twin-views/current` | user/business/store | 동결된 TWIN-02 공개 자료, ETag |
| FIN-I26 | GET `/internal/twin-views/versions/{version}` | user/business/store | 동결된 TWIN-03 자료, ETag |
| FIN-I27 | GET `/internal/twin-views/baseline` | user/business/store | 부분 TWIN-05 자료 |

공통 헤더는 X-User-Id/X-Business-Id/X-Store-Id/X-Request-Id/X-Internal-Caller다.
Job 접수·재시도는 UUID Idempotency-Key가 필수다. 선택 baseDate와 reason은 공개 계약과 같다.
FIN-I27은 선택 양의 twinVersion, include=daily/monthly 집합을 받는다.

FIN-I22의 storeId는 내부 라우팅·권한 확인 전용이다. Gateway는 이를 공개하지 않으며 해당 매장에
권한이 없으면 JOB_NOT_FOUND로 반환한다. FIN-I23의 헤더 매장은 원본 Job의 매장과 같아야 한다.
권한 확인을 위해 먼저 GET한 뒤 POST하는 사이에도 Financial은 요청 범위를 다시 검증한다.

private Job에는 jobId/type/status/stage/progressPercent/retryable/errorCode/errorMessage/
resultRef/retryOfJobId 및 기록된 요청·실행 시각을 담는다. Gateway가 기존 JOB-01의 phase/progress/
error 구조로 변환하고 공개 type=TWIN_BUILD/resultRef.type=TWIN을 붙인다. resultRef.twinVersion은
그 매장의 공개 버전 번호다. SQL PK, 스택, 원본 오류, 임의 JsonNode 전체를 그대로 공개하지 않는다.

FIN-I25~27은 공개 표시 가능한 객체만 반환한다. Gateway가 인증된 공개 businessId/storeId를 추가한다.
자료가 없는 비용·입출금·위험값과 과거 provenance는 null이며 live 데이터로 채우지 않는다.
FORECAST나 DIAGNOSTIC의 출처 내부 식별자가 섞이지 않도록 공개 DTO를 사용한다.

매장/버전/Job 부재 및 권한 범위 불일치는 404, 고정 기본 예상이 아직 없는 Snapshot은 409 TWIN_NOT_READY,
잘못된 일반 요청 값은 VALIDATION_ERROR, 내부 문맥 누락은 기존 401 규약을 유지한다.
타임아웃/5xx/알 수 없는 응답은 Gateway의 SERVICE_UNAVAILABLE로 처리하며 다른 작업으로 재접수하지 않는다.
GET은 영속 데이터 변경을 하지 않는다. 배치 재시도/Outbox 전달은 [이벤트 계약](../../event-contract.md)을 따른다.
