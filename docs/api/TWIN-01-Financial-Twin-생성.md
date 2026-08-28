# [TWIN-01] Financial Twin 생성 · 재생성

| | |
|---|---|
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-TWIN-001, FR-TWIN-003, FR-TWIN-004, FR-TWIN-008 |
| 관련 이벤트 | 완료 시 `FINANCIAL_TWIN_UPDATED` 발행 |
| 상태 | ⚠️ **구현 전 스키마 변경 필요** (§7 참조) |

확인된 거래 · 반복 패턴 · 예정 정산 · 예정 지출로 **매장의 Financial Twin** 을 만든다.
이미 Twin 이 있으면 새 **버전**을 만든다. 과거 버전은 보존된다 (FR-TWIN-004).

> **Twin 은 매장 단위다.** `financial_twin` 에 `UNIQUE(store_id)` 가 걸려 있다 (기획서 §77).
> `business_id` 는 권한 경계이고 `store_id` 가 분석 단위다.

---

## 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/twins
```

### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
|---|---|---|---|---|
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |

### Header

| key | 설명 | 타입 | 필수 | 예시 |
|---|---|---|---|---|
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Idempotency-Key` | 중복 실행 방지 | String(UUID) | O | `4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

### Body

| key | 설명 | 타입 | 필수 | 예시 |
|---|---|---|---|---|
| `reason` | 생성 사유. `INITIAL` \| `USER_CONFIRMATION` \| `NEW_DATA` \| `CLASSIFICATION_CHANGED` | String(ENUM) | O | `USER_CONFIRMATION` |
| `baseDate` | 기준 시점. 생략하면 서버의 오늘(KST) | String | X | `2026-09-05` |

```json
{
  "reason": "USER_CONFIRMATION",
  "baseDate": "2026-09-05"
}
```

`reason` 은 `FINANCIAL_TWIN_UPDATED` 이벤트의 `changeReason` 과 **같은 값 집합**이다.
한쪽만 값을 추가하면 Consumer 가 모르는 값을 받는다.

---

## 2. Response — 202 Accepted

Twin 생성은 비동기다. 거래 전체를 훑어 30일 일별 + 12개월 월별을 계산하므로 초 단위가 걸린다
(FR-TWIN-006, FR-TWIN-007).

### Header

| key | 설명 | 예시 |
|---|---|---|
| `Location` | Job 상태 조회 URL | `/api/v1/businesses/biz_01JAV8.../jobs/job_01JF1...` |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

### Body

| key | 설명 | 타입 | 필수 | 예시 |
|---|---|---|---|---|
| `jobId` | Job ID | String | O | `job_01JF1M7XKPZ9WY2RTBCDEFGH` |
| `type` | 작업 유형 | String(ENUM) | O | `TWIN_BUILD` |
| `status` | Job 상태 | String(ENUM) | O | `QUEUED` |
| `storeId` | 대상 매장 | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `reason` | 생성 사유 | String(ENUM) | O | `USER_CONFIRMATION` |
| `baseDate` | **실제로 사용한** 기준 시점 | String | O | `2026-09-05` |
| `requestedAt` | 접수 시각 | String | O | `2026-09-05T10:23:11+09:00` |

```json
{
  "jobId": "job_01JF1M7XKPZ9WY2RTBCDEFGH",
  "type": "TWIN_BUILD",
  "status": "QUEUED",
  "storeId": "str_01JAV8Q3M7XKPZ9WY2RTBCDEG",
  "reason": "USER_CONFIRMATION",
  "baseDate": "2026-09-05",
  "requestedAt": "2026-09-05T10:23:11+09:00"
}
```

`baseDate` 를 응답에 넣는 이유: 요청에서 생략하면 서버가 오늘로 정한다.
그 값을 돌려주지 않으면 자정 근처 요청이 어느 날짜로 계산됐는지 알 수 없어 재현이 불가능하다 (NFR-001).

---

## 3. Response — 200 OK

동일 `Idempotency-Key` 로 재요청한 경우. **새 Job 을 만들지 않고 기존 Job 을 반환**한다.

Body 구조는 202 와 같다. `status` 만 조회 시점의 실제 상태다.

```json
{
  "jobId": "job_01JF1M7XKPZ9WY2RTBCDEFGH",
  "type": "TWIN_BUILD",
  "status": "RUNNING",
  "storeId": "str_01JAV8Q3M7XKPZ9WY2RTBCDEG",
  "reason": "USER_CONFIRMATION",
  "baseDate": "2026-09-05",
  "requestedAt": "2026-09-05T10:23:11+09:00"
}
```

---

## 4. Status

| 코드 | 상황 | code |
|---|---|---|
| `202` | 접수 성공 | — |
| `200` | 동일 `Idempotency-Key` 재요청 | — |
| `404` | 매장이 없거나 타 사업장 매장 | `RESOURCE_NOT_FOUND` |
| `409` | 이 매장의 Twin 생성이 이미 진행 중 | `TWIN_BUILD_ALREADY_RUNNING` |
| `422` | 데이터 소스가 하나도 연결되지 않음 | `NO_DATA_SOURCE_CONNECTED` |

공통 에러(`400 VALIDATION_ERROR`, `401 ACCESS_TOKEN_EXPIRED`, `429 RATE_LIMITED` 등)는
API 공통규약 §8.2 를 따르며 여기 반복하지 않는다.

타 사업장 매장에 `403` 이 아니라 `404` 를 주는 이유: `403` 은 그 자원이 존재한다는 뜻이 된다.

### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 409,
  "code": "TWIN_BUILD_ALREADY_RUNNING",
  "message": "이미 데이터를 준비하고 있습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

## 5. 이후 흐름

```
POST .../stores/{storeId}/twins        → 202 { jobId }
GET  .../jobs/{jobId}                  → 200 { status: "RUNNING", progress: 45 }   2초 간격
GET  .../jobs/{jobId}                  → 200 { status: "SUCCEEDED", resultRef }
GET  .../stores/{storeId}/twins/latest → 200 Twin 상세                             [TWIN-02]
```

Job 레코드가 생성되기 전에 상태를 조회하면 `404` 가 아니라 `QUEUED` 를 반환한다
(FR-JOB-004, API 공통규약 §9).

완료 시 `FINANCIAL_TWIN_UPDATED` 가 발행되고, Scenario 가 `ACTIVE` 시나리오를 재평가한다
(FR-RES-011).

### 이벤트 payload

```json
{
  "eventId": "...",
  "eventType": "FINANCIAL_TWIN_UPDATED",
  "schemaVersion": 1,
  "occurredAt": "2026-09-05T10:23:41+09:00",
  "businessId": 77,
  "payload": {
    "storeId": 42,
    "twinVersion": 8,
    "changeReason": "USER_CONFIRMATION"
  }
}
```

---

## 6. 구현 시 지킬 것

| | 근거 |
|---|---|
| 금액은 원 단위 정수. `currentCashBalance` 를 실수 타입으로 내리지 않는다 | FR-NORM-003 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id` 를 쓴다 | 공통규약 §5 |
| 데이터가 3개월 미만이면 확정 표현을 쓰지 않는다. `confidenceLevel` 을 함께 내린다 | FR-TWIN-008 |
| 과거 Twin 버전을 덮어쓰지 않는다. 새 `version_no` 를 만든다 | FR-TWIN-004 |
| 시각은 offset 포함(`+09:00`) | 공통규약 §5 |
| 이벤트 발행은 Outbox 를 거친다. `KafkaTemplate` 을 직접 부르지 않는다 | NFR-020 |

---

## 7. ⚠️ 구현 전 필요한 것

이 명세를 그대로 구현하려면 아래가 먼저 있어야 한다.

### 7.1 Job 테이블 — 스키마 변경 필요

현재 `financial` 스키마의 Job 테이블은 `sync_job` 하나이고, **`data_source_id` 가 `NOT NULL`** 이다.

```
financial.sync_job
  data_source_id  BIGINT  NOT NULL   ← Twin 생성 Job 은 데이터 소스가 없다
```

Twin 생성은 특정 데이터 소스에 묶이지 않으므로 **지금 스키마로는 이 Job 을 저장할 수 없다.**

| 안 | 내용 | 영향 |
|---|---|---|
| **A** | `sync_job.data_source_id` 를 `NULL` 허용으로 변경 | 마이그레이션 1개. `job_type` 으로 구분 |
| B | `twin_build_job` 테이블 신설 | 테이블 추가. Job 조회 API 가 두 테이블을 봐야 함 |

**A 를 권장한다.** Job 조회 API(`GET .../jobs/{jobId}`)가 한 테이블만 보면 되고,
`job_type` 이 이미 있어 구분이 가능하다.

```sql
-- V5__sync_job_nullable_data_source.sql (예정)
ALTER TABLE financial.sync_job
    ALTER COLUMN data_source_id DROP NOT NULL;

COMMENT ON COLUMN financial.sync_job.data_source_id IS
    'SYNC 계열 Job 만 값을 가진다. TWIN_BUILD 는 특정 소스에 묶이지 않아 NULL';
```

### 7.2 Enum 등록 — 공통규약 §10

아래는 공통규약의 공통 Enum 목록에 **없다.** 추가가 필요하다.

| 구분 | 값 |
|---|---|
| Job 유형 | `TWIN_BUILD` \| `SYNC` \| `IMPORT` \| `SIMULATION` \| `BACKTEST` |
| Twin 생성 사유 | `INITIAL` \| `USER_CONFIRMATION` \| `NEW_DATA` \| `CLASSIFICATION_CHANGED` |

화면 · API · DB 가 같은 문자열을 쓴다. DB 에도 `CHECK` 제약으로 같은 값을 건다.

> 현재 `sync_job.job_type` 과 `financial_twin_version.generation_reason` 에
> **`CHECK` 제약이 없다.** 오타가 그대로 저장된다. Enum 확정 시 함께 추가한다.

### 7.3 ErrorCode 등록

`common/error/ErrorCode.java` 에 아래 2개가 없다. 추가가 필요하다.

```java
TWIN_BUILD_ALREADY_RUNNING(HttpStatus.CONFLICT,
        "이미 데이터를 준비하고 있습니다."),
NO_DATA_SOURCE_CONNECTED(HttpStatus.UNPROCESSABLE_ENTITY,
        "계좌나 POS 를 먼저 연결해 주세요."),
```

### 7.4 진행 상황 필드

`GET .../jobs/{jobId}` 가 `progress` 를 내려주려면 `sync_job.progress_percent` 를 갱신해야 한다.
컬럼은 이미 있다. **어느 시점에 몇 %로 올릴지는 구현자가 정한다.**

---

## 8. 검증 항목

구현 후 아래를 확인한다.

```
[ ] 빈 DB 에서 Twin 생성 → version_no = 1
[ ] 같은 매장에 재요청 → version_no = 2, 이전 버전 보존
[ ] 동일 Idempotency-Key 재요청 → 200, Job 이 1개
[ ] 다른 사업장의 storeId → 404 (403 아님)
[ ] 생성 중 재요청 → 409 TWIN_BUILD_ALREADY_RUNNING
[ ] 데이터 소스 미연결 → 422 NO_DATA_SOURCE_CONNECTED
[ ] baseDate 생략 시 응답에 실제 사용값이 있는가
[ ] 완료 후 FINANCIAL_TWIN_UPDATED 발행 (Outbox 경유)
[ ] 응답에 내부 PK(BIGINT)가 없는가
[ ] 3개월 미만 데이터 → confidenceLevel 이 낮게 표시되는가
```

---

## 참고

| 문서 | 내용 |
|---|---|
| `docs/environment/API-공통규약.md` | 공통 헤더 · 응답 형식 · 에러 · 비동기 처리 |
| `docs/event-contract.md` | `FINANCIAL_TWIN_UPDATED` 규약 |
| `docs/schema-ownership.md` | `financial` 스키마 소유 테이블 |
| `docs/요구사항 정의서.md` | FR-TWIN-001~012 |
