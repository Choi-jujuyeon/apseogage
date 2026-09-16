# Internal — Simulation Service

> 제공: Simulation Service (최태선) · 소비: Gateway (SIM-02·SIM-03 공개 API의 프록시, 아직 미구현)
>
> 호출 규약은 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest)을 따른다.

| ID | 용도 | 소비자 | 상태 |
|---|---|---|---|
| [`SIM-I01`](#sim-i01-시뮬레이션-결과-리포트-조회) | 시뮬레이션 결과 리포트 조회 (SIM-02 내부 경로) | Gateway | `REVIEW` |
| [`SIM-I02`](#sim-i02-일별-상세-조회) | 일별 상세 조회 (SIM-03 내부 경로) | Gateway | `REVIEW` |
| [`SIM-I03`](#sim-i03-저장-전-카드-영향-요약) | 저장 전 카드 영향 요약 (CARD-09 내부 경로) | Gateway | `REVIEW` |

이미 있는 `/internal/simulation-jobs`(`InternalSimulationJobController`, SIM-01·JOB-01~04)와 같은 서비스가 소유한다. 새 파일로 나눈 이유는 담당 기능(`run`)은 같지만 계약 대상 자원(Job vs Result)이 달라 `endpoints/sim.md`의 SIM-02·SIM-03과 1:1로 대응시키기 위해서다.

## Gateway 프록시는 아직 없다

`gateway-api`에는 SIM-01(Job 접수) 프록시 Controller조차 없다 — `job/application/SimulationJobAcceptor`·`job/infrastructure/RestSimulationJobIntakeClient`까지만 있고 공개 `/api/v1/...` Controller는 다음 단계다. SIM-02·SIM-03도 같은 관례를 따른다 — **이번 라운드는 Simulation 내부 Controller까지만** 만들고 Gateway 프록시는 만들지 않는다. 이 문서는 그 프록시가 호출할 계약을 먼저 고정해 둔다.

## 헤더 규약과 실제 구현의 차이 — 알려진 편차

`common.md` §13.2는 `X-Business-Id`·`X-Store-Id`·`X-Request-Id`·`X-Internal-Caller` **헤더**로 문맥을 전달하라고 정한다. 그런데 기존 `InternalSimulationJobController`(SIM-01·JOB-01~04)는 이미 `businessId`를 헤더가 아니라 **쿼리 파라미터**(`@RequestParam long businessId`)로 받는다. 이 문서가 정의하는 SIM-I01·SIM-I02도 **그 기존 관례를 그대로 따른다** — 같은 Controller 계열 안에서 절반만 헤더로 바꾸면 Gateway 쪽 프록시 구현이 두 가지 방식을 나눠 처리해야 한다. 헤더 방식으로 통일할지는 별도 결정 사항이며 이 문서가 임의로 정하지 않는다.

`X-Request-Id`는 기존 관례대로 헤더로 받되 필수는 아니다 — 없으면 Gateway가 만든다 (SIM-01과 동일).

## [SIM-I01] 시뮬레이션 결과 리포트 조회

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 제공 | Simulation Service |
| 소비 | Gateway — SIM-02 프록시 (미구현) |
| 근거 | `docs/api-spec/endpoints/sim.md` [SIM-02], NFR-007 |

### 1. Request

```
GET /internal/simulation-results/{resultId}?businessId={businessId}&storeId={storeId}
```

| 항목 | 내용 |
|---|---|
| `resultId` | 공개 결과 ID (`res_ULID`). 형식이 다르면 DB 조회 전 `400`(`PublicId.parse`) |
| `businessId`/`storeId` | Gateway 가 판정한 내부 숫자 ID. `simulation_result` → `simulation_run` → `simulation.scenario_version` → `simulation.scenario` JOIN 체인에서 다시 검증한다(NFR-007) — Gateway 가 이미 검증했다고 재검증을 생략하지 않는다 |

### 2. Response — 200 OK

`endpoints/sim.md` [SIM-02] §2 응답과 같다 — 이 내부 API가 그 공개 계약의 몸통이다. 생산자가 없는 필드는 지어내지 않고 정직하게 비운다:

| 필드 | 현재 상태 |
|---|---|
| `historicalActualMonthly` | 항상 빈 배열 — Financial 소유, 생산자 없음 |
| `scenarioMonthly[].revenue` / `operatingExpense` | 항상 없음(JSON 직렬화 시 키 자체가 빠진다) — 엔진이 손익 축을 만들지 않는다 (`OQ-036`) |
| `improvementSuggestions` | **BE-035 완료 (2026-09-15).** 운영 정책이 있으면 `optimization_candidate`(같은 관점, `is_duplicate=false`) 상위 10개를 순위순으로 싣는다 — 대응하는 탐색이 없거나 `BASELINE`(정책 없음)이면 빈 배열이다. 조회 시점 Engine 재실행이 아니라 **저장된 후보 조회**다 (`JdbcOptimizationRunRepository.findImprovementSuggestions`, 2026-09-14 OQ-043·OQ-049) |
| `dataBasis.actualRange` / `confidence` | 항상 없음 — 저장 경로가 없다 |
| `dataBasis.limitations` | `MonthlyProjection.limitations` 를 그대로 저장·조회한다(`simulation_result.data_basis_limitations` JSONB, V14). 값이 없으면 빈 배열 |
| `operatingPolicy` / `goalEvaluation` / `comparisonMetrics` | `BASELINE`(정책 없음)이면 없음. 응답의 `null` 은 Jackson 기본 설정(`NON_NULL`)에 따라 키 자체가 빠지는 형태로 나간다 |

### 3. 오류 계약

| HTTP | code | 조건 |
|---|---|---|
| `404` | `RESULT_NOT_FOUND` | 없거나 타 사업장(§13.4 — `403` 을 쓰지 않는다) |

`endpoints/sim.md`가 정의한 `401`·`409 VERSION_CONFLICT`·`409 RESULT_NOT_READY`·`410 RESULT_EXPIRED`는 Gateway 프록시가 붙는 단계에서 §13.2 인증 실패·버전 충돌 경로와 함께 확정한다. 특히:

- `409 RESULT_NOT_READY` — 현재 구현에서 `resultId` 는 Job 이 `SUCCEEDED` 로 끝난 뒤에만 발급된다(`SimulationJobWorker` SAVING 단계). 그래서 "결과는 있는데 계산 중"인 상태에 도달하는 경로가 없다 — 코드는 있지만(`ErrorCode.RESULT_NOT_READY`) 실제로 던지는 곳이 없다.
- `410 RESULT_EXPIRED` — Preview 결과가 만료되는 개념 자체가 아직 구현되지 않았다(`BR-016`이 "저장 불가"까지만 정한다). 이번 라운드에서 구현하지 않았다.

## [SIM-I02] 일별 상세 조회

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 제공 | Simulation Service |
| 소비 | Gateway — SIM-03 프록시 (미구현) |
| 근거 | `docs/api-spec/endpoints/sim.md` [SIM-03] |

### 1. Request

```
GET /internal/simulation-results/{resultId}/daily?businessId={businessId}&storeId={storeId}&from={from}&to={to}
```

`from`/`to` 는 함께 생략하거나 함께 지정한다. 한쪽만 주면 `400 INVALID_DATE_RANGE`.

### 2. Response — 200 OK

`endpoints/sim.md` [SIM-03] §2 응답과 같다.

### 3. 오류 계약

| HTTP | code | 조건 |
|---|---|---|
| `400` | `INVALID_DATE_RANGE` | `from`/`to` 중 한쪽만 지정, `from > to`, 또는 저장된 30일 범위(`baseDate`~`baseDate+29`) 이탈 |
| `404` | `RESULT_NOT_FOUND` | 없거나 타 사업장 |

`409 RESULT_NOT_READY` 는 SIM-I01과 같은 이유로 현재 도달하지 않는다.


## [SIM-I03] 저장 전 카드 영향 요약

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 제공 | Simulation Service |
| 소비 | Gateway — CARD-09 프록시 (`CardImpactGatewayController`, 구현 완료) |
| 근거 | `docs/api-spec/endpoints/card.md` [CARD-09] · `docs/specs/2026-09-15-ai002-card-impact-summary.md` |

**이 엔드포인트만 헤더 규약을 따른다.** 위 "알려진 편차"의 쿼리 파라미터 방식은
`InternalSimulationJobController` 계열의 기존 관례이고, 이 경로는 `AI-06`(결과 설명)과 같은
`InternalContext` 헤더(`X-User-Id`·`X-Business-Id`·`X-Store-Id`·`X-Internal-Caller`)를 쓴다 —
같은 `ai/**` 계열이라 그쪽과 맞추는 것이 Gateway 프록시 구현에도 단순하다.

### 1. Request

```
POST /internal/stores/{storeId}/card-impact-summary
```

본문은 `endpoints/card.md` [CARD-09] §1과 같다. 효과 공통 계약의 전체 모양을 받되
요약이 쓰는 필드만 읽는다 — `costLink`·`paymentTerms`·`scope`·`changeCause`·`source`·
`confirmedByUser`·`effectId` 는 무시한다. 저장하지 않으므로 저장 계약의 필드가 필요 없다.

경로의 `storeId`와 `X-Store-Id` 가 다르면 `404`다. 범위는 **헤더가 정본이다**(`OQ-013`).

`Idempotency-Key` 를 받지 않는다. 쓰기가 없어 같은 요청이 상태를 바꾸지 않는다.

### 2. Response — 200 OK

`endpoints/card.md` [CARD-09] §2 응답과 같다 (`status` · `summary` · `limitations`).

내부 판정은 3상태(`VERIFIED` / `DISCARDED` / `UNAVAILABLE`)지만 응답은 2상태로 줄인다.
**로그에서는 3개를 구분해 남긴다** — `DISCARDED`(숫자가 어긋나 버렸다)와
`UNAVAILABLE`(AI 를 쓸 수 없었다)은 원인이 다르고, 요청 ID 로 단계별 상태를 구분하라는 것이
`FR-AI-015`의 요구다.

### 3. 오류 계약

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 효과·실행 월 형식 또는 범위 위반. AI 를 부르지 않는다 |
| `401` | `UNAUTHORIZED` | 필수 문맥 헤더 누락 |
| `404` | `RESOURCE_NOT_FOUND` | 경로와 헤더의 매장 불일치 |

**AI 장애는 오류가 아니다.** 타임아웃(20초 상한)·연결 실패·빈 응답·입력과 어긋난 출력은
모두 `200` + `status=UNAVAILABLE` + `summary=null` 이다 (`FR-AI-013`). `5xx` 를 쓰지 않는다 —
AI 가 죽어도 카드 저장과 Simulation 경로는 열려 있어야 한다.
