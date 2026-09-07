# 백테스트 API

예측 거리별 검증 범위·단순 기준 방법·표본 수는 [계산 API 보완안](../financial-calculation.md#7-백테스트-응답-보완)을 함께 검토한다. 9개월 학습→3개월 평가 결과는 12개월 전망 정확도나 실제 점포 전체의 성능을 입증하지 않는다.

> ID 접두사: `BT` · 등록 2건 · 기준 버전: v1.5

9개월 입력·3개월 검증 백테스트 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `BT-01` | 백테스트 실행 | `POST` | `/businesses/{businessId}/stores/{storeId}/backtests` | `REVIEW` | 최태선 |
| `BT-02` | 백테스트 결과 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/backtests/{backtestId}` | `REVIEW` | 최태선 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 최태선 · Notion 상세 계약 이관본

## [BT-01] 백테스트 실행

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Scenario |
| 소유 스키마 | `simulation` |
| 요구사항 | FR-BT-004, FR-BT-007, FR-BT-001, FR-BT-002 |
| 관련 이벤트 | 없음 |

12개월 이상 자료가 있으면 앞 9개월로 뒤 3개월을 예측하는 검증을 수행합니다. 학습·검증 구간은 분리됩니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/backtests
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Idempotency-Key` | 중복 실행 방지 | String(UUID) | O | `4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 기본값 | 필수 | 예시 |
| --- | --- | --- | --- | --- | --- |
| trainMonths | 학습 구간(월) | number | 9 | X | 9 |
| testMonths | 검증 구간(월) | number | 3 | X | 3 |
| baseDate | 기준일 | String | 오늘 | X | `2026-09-01` |

```json
{ "trainMonths": 9, "testMonths": 3 }
```

---

### 2. Response — 202 Accepted

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `Location` | Job 상태 조회 URL | `/api/v1/businesses/biz_01JAV8.../...` |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| jobId | Job ID | String | O | `job_01JS1` |
| type | 작업 유형. `BACKTEST` | String(ENUM) | O | `BACKTEST` |
| status | Job 상태. `QUEUED` | String(ENUM) | O | `QUEUED` |

```json
{
  "jobId": "job_01JS1",
  "type": "BACKTEST",
  "status": "QUEUED"
}
```

---

### 3. Response — 200 OK (중복 요청)

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 ([API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

Body 구조는 `202 Accepted`과 같다. 상태 값만 조회 시점의 실제 상태다.

---

### 4. Status

| status | response content |
| --- | --- |
| 202 | 접수 성공 |
| 422 | `INSUFFICIENT_DATA_PERIOD` · 12개월 미만. `details`에 보유 개월 수. 핵심 흐름은 차단하지 않음 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 422,
  "code": "INSUFFICIENT_DATA_PERIOD",
  "message": "분석에 필요한 데이터가 부족합니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /stores/{storeId}/backtests
→ 202 { jobId }
   Location: .../jobs/{jobId}

GET .../jobs/{jobId}
→ 200 { status: "RUNNING", progress }
← 2초 간격

GET .../jobs/{jobId}
→ 200 { status: "SUCCEEDED", resultRef }

GET /jobs/{jobId}
→ [JOB-01] Job 상태 조회

GET /stores/{storeId}/backtests/{backtestId}
→ [BT-02] 백테스트 결과 조회
```

권한이 확인된 영속 접수 Job이 아직 실행되지 않았으면 `QUEUED`를 반환한다. 영속 접수 기록이 없는 ID나 접근할 수 없는 Job은 `404`로 처리한다 (FR-JOB-004, [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링) |
| 이벤트 발행은 Outbox를 거친다. `KafkaTemplate`을 직접 부르지 않는다 | NFR-020 |
| 실행 중 데이터가 갱신돼도 시작 시점 버전으로 완료한다 | [API 공통 규약](../common.md#11-구현-시-반드시-지킬-것) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 7. 검증 항목

- [ ]  접수 성공 → `202`
- [ ]  12개월 미만. `details`에 보유 개월 수. 핵심 흐름은 차단하지 않음 → `422` `INSUFFICIENT_DATA_PERIOD`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 최태선 · Notion 상세 계약 이관본

## [BT-02] 백테스트 결과 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Scenario |
| 소유 스키마 | `simulation` |
| 요구사항 | FR-BT-005 ~ 008, BR-023, FR-BT-003, FR-BT-006, FR-BT-008 |
| 관련 이벤트 | 없음 |

매출 · 비용 · 순현금흐름의 MAE · WAPE와 실제/예측 월별 그래프, 데이터 · 모델 버전을 반환합니다. 정확도를 고정 퍼센트로 과장하지 않고 데이터 범위 · 지표 · 한계를 함께 표시합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/backtests/{backtestId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `backtestId` | 백테스트 ID | String | O | `bt_01JS9M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| backtestId | 백테스트 ID | String | O | `bt_01JS9` |
| status | 처리 상태. `SUCCEEDED` \| `FAILED` \| `RUNNING` | String(ENUM) | O | `SUCCEEDED` |
| trainPeriod.from / to | 학습 구간 | String | O | `2025-09-01` |
| testPeriod.from / to | 검증 구간 | String | O | `2026-06-01` |
| metrics.revenue.mae | 매출 MAE(원) | number | O | 812000 |
| metrics.revenue.wape | 매출 WAPE | number | X | 0.047 |
| metrics.cost.mae | 비용 MAE(원) | number | O | 640000 |
| metrics.cost.wape | 비용 WAPE | number | X | 0.039 |
| metrics.netCashFlow.mae | 순현금흐름 MAE(원) | number | O | 1120000 |
| metrics.netCashFlow.wape | 순현금흐름 WAPE. 분모 0이면 null | number | X | `null` |
| metrics.netCashFlow.wapeUnavailableReason | WAPE 계산 불가 사유. 실제값 절댓값 합이 0일 때 | String | X | `검증 구간 실제값 절댓값 합이 0입니다.` |
| monthly | 월별 실제/예측 비교 | Array | O | `[{}]` |
| monthly[].month | 연월 | String | O | `2026-06` |
| monthly[].actualRevenue | 실제 매출(원) | number | O | 21400000 |
| monthly[].predictedRevenue | 예측 매출(원) | number | O | 20800000 |
| monthly[].actualEndingBalance | 실제 월말 잔액(원) | number | O | 9210000 |
| monthly[].predictedEndingBalance | 예측 월말 잔액(원) | number | O | 9740000 |
| monthly[].balanceDiff | 잔액 차이(원) | number | O | -530000 |
| versions.dataVersion | 데이터 버전 | String | O | `twin-v18` |
| versions.featureVersion | Feature 버전 | String | O | `feat-1.1` |
| versions.modelVersion | 모델 버전 | String | O | `fc-1.0.0` |
| versions.assumptionVersion | 가정 버전 | String | O | `asm-3` |
| limitations | 발표 자료에 함께 표시할 한계 | Array | O | `["카페 1개 사업장 기준"]` |

```json
{
  "backtestId": "bt_01JS9",
  "status": "SUCCEEDED",
  "trainPeriod": { "from": "2025-09-01", "to": "2026-05-31" },
  "testPeriod": { "from": "2026-06-01", "to": "2026-08-31" },
  "metrics": {
    "revenue": { "mae": 812000, "wape": 0.047 },
    "cost": { "mae": 640000, "wape": 0.039 },
    "netCashFlow": {
      "mae": 1120000,
      "wape": null,
      "wapeUnavailableReason": "검증 구간 실제 순현금흐름의 절댓값 합이 0이어서 WAPE를 계산할 수 없습니다."
    }
  },
  "monthly": [
    {
      "month": "2026-06",
      "actualRevenue": 21400000,
      "predictedRevenue": 20800000,
      "actualEndingBalance": 9210000,
      "predictedEndingBalance": 9740000,
      "balanceDiff": -530000
    }
  ],
  "versions": { "dataVersion": "twin-v18", "featureVersion": "feat-1.1", "modelVersion": "fc-1.0.0", "assumptionVersion": "asm-3" },
  "limitations": [
    "카페 1개 사업장, 12개월 자료 기준 결과입니다.",
    "휴업·공휴일 보정은 최소 규칙만 적용했습니다."
  ]
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 404 | `BACKTEST_NOT_FOUND` |
| 409 | `BACKTEST_NOT_FINISHED` |

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "BACKTEST_NOT_FOUND",
  "message": "검증 결과를 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /stores/{storeId}/backtests/{backtestId}
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  검증 결과를 찾을 수 없습니다. → `404` `BACKTEST_NOT_FOUND`
- [ ]  아직 검증 중입니다. → `409` `BACKTEST_NOT_FINISHED`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가
