# 동기화 API

> ID 접두사: `SYNC` · 등록 1건 · 기준 버전: v1.5

데이터 동기화 Job 접수 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `SYNC-01` | 동기화 실행 | `POST` | `/businesses/{businessId}/sync-jobs` | `REVIEW` | 김민서 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [SYNC-01] 동기화 실행

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-002, FR-DATA-003, FR-DATA-011, FR-JOB-001, NFR-003 |
| 관련 이벤트 | 완료 시 Financial이 Twin 재생성 필요 여부를 판단 |

최초 연결 시 현재 잔액과 제공자가 지원하는 범위의 거래를 수집하되 과거 최대 36개월을 범위로 합니다. 확보하지 못한 기간은 임의 데이터로 채우지 않으며, 완료 후 `DS-01`에서 실제 수집 기간·거래 건수·부족 기간·분석 신뢰 수준을 확인할 수 있어야 합니다. 이후에는 마지막 성공 지점 이후의 신규 거래만 증분 수집하며 모든 동기화는 비동기 Job으로 처리합니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/sync-jobs
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Idempotency-Key` | 중복 실행 방지 | String(UUID) | O | `4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| syncType | 수집 방식. `INITIAL` \| `INCREMENTAL` | String(ENUM) | O | `INITIAL` |
| dataSourceIds | 대상 소스. 미지정 시 전체 | Array | X | `["ds_01JB1"]` |

```json
{
  "syncType": "INITIAL",
  "dataSourceIds": ["ds_01JB1", "ds_01JB2"]
}
```

`INITIAL`의 범위는 수집 기준일 이전 최대 3년(36개월)이다. 실제 제공 기간이 더 짧으면 가능한 범위만 수집하고 부족 기간을 `DS-01`에 보고한다. 호출자가 목표 범위를 줄이는 파라미터는 제공하지 않는다. 기준일·윤일·분할 요청·빈 거래와 누락 구분은 [연결·수집 기준](../connection-flow-review.md#1-수집과-표시-범위)을 따른다. 대시보드 표시 기간과 Seed 기간은 확대하지 않는다.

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
| jobId | Job ID | String | O | `job_01JB3` |
| requestId | 요청 추적 ID | String | O | `9f1c3a5e-2b41-...` |
| type | 작업 유형. `INITIAL_SYNC` \| `INCREMENTAL_SYNC` | String(ENUM) | O | `INITIAL_SYNC` |
| status | Job 상태. `QUEUED` | String(ENUM) | O | `QUEUED` |
| acceptedAt | 접수 시각 | String | O | `2026-09-05T10:26:00+09:00` |

```json
{
  "jobId": "job_01JB3",
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11",
  "type": "INITIAL_SYNC",
  "status": "QUEUED",
  "acceptedAt": "2026-09-05T10:26:00+09:00"
}
```

---

### 3. Response — 200 OK (중복 요청)

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 ([API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

Body 구조는 `202 Accepted`과 같다. 상태 값만 조회 시점의 실제 상태다.

### 3.1 거래 데이터 멱등성

`Idempotency-Key`는 **같은 Job 접수의 중복**만 막는다. 다른 키로 재시도하거나 별도 증분 Job에서 같은 외부 거래가 다시 내려오는 경우에는 아래 데이터 멱등 규칙을 별도로 적용한다.

| 제공자 데이터 | 중복 판정 키 | 저장 규칙 |
| --- | --- | --- |
| 안정적인 외부 거래 ID 제공 | `businessId + dataSourceId + providerTransactionId` | 동일 키를 upsert하고 새 거래 건수를 늘리지 않는다. 취소·정정 필드는 최신 제공자 버전으로 갱신한다. |
| 외부 거래 ID 미제공 | `businessId + dataSourceId + transactionFingerprint` | 계좌·승인 식별자, 발생 시각, 입출금 방향, 원 단위 금액, 정규화 적요, 제공자 순번으로 결정적 fingerprint를 만들고 같은 키를 upsert한다. |
| `adapterMode=MOCK` Seed | `businessId + dataSourceId + seedVersion + sourceType + sourceRecordId` | 같은 Seed 버전을 전체 또는 일부 재적재해도 기존 원본을 upsert하고 거래·POS·정산 건수와 월 합계를 늘리지 않는다. |

`providerTransactionId`와 fingerprint는 제공자·소스 범위를 벗어나 전역 비교하지 않는다. 원본 payload hash와 최초·최종 수집 시각을 감사 정보로 남기되 계좌번호·Token 원문은 포함하지 않는다. 재수집 결과가 동일하면 거래 건수·월 합계·Twin 입력 합계가 변하지 않아야 한다.

---

### 4. Status

| status | response content |
| --- | --- |
| 202 | 접수 성공 · `Location` 헤더 포함 |
| 200 | 동일 `Idempotency-Key` 재요청 → 기존 Job 반환 |
| 400 | `VALIDATION_ERROR` · `syncType` 오류 |
| 409 | `SYNC_ALREADY_RUNNING` · 진행 중인 동기화 존재 |
| 422 | `NO_CONNECTED_DATA_SOURCE` · 연결된 소스 없음 |
| 429 | `RATE_LIMITED` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "`syncType` 오류",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /sync-jobs
→ 202 { jobId }
   Location: .../jobs/{jobId}

GET .../jobs/{jobId}
→ 200 { status: "RUNNING", progress }
← 2초 간격

GET .../jobs/{jobId}
→ 200 { status: "SUCCEEDED", resultRef }

GET /jobs/{jobId}
→ [JOB-01] Job 상태 조회

GET /stores/{storeId}/recurring-candidates
→ [REC-01] 반복 거래 후보 조회
```

권한이 확인된 영속 접수 Job이 아직 실행되지 않았으면 `QUEUED`를 반환한다. 영속 접수 기록이 없는 ID나 접근할 수 없는 Job은 `404`로 처리한다 (FR-JOB-004, [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링) |
| 다른 Job에서 같은 외부 거래가 재수집돼도 제공자 ID 또는 결정적 fingerprint 기준으로 upsert한다 | FR-DATA-003, FR-DATA-011, NFR-003 |
| MOCK DataSource는 `seedVersion + sourceType + sourceRecordId`를 결정론적으로 유지하고 REAL 이력과 섞지 않는다 | FR-DATA-021, FR-DATA-022, NFR-003 |
| 이벤트 발행은 Outbox를 거친다. `KafkaTemplate`을 직접 부르지 않는다 | NFR-020 |
| 실행 중 데이터가 갱신돼도 시작 시점 버전으로 완료한다 | [API 공통 규약](../common.md#11-구현-시-반드시-지킬-것) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 7. 검증 항목

- [ ]  접수 성공 · `Location` 헤더 포함 → `202`
- [ ]  동일 `Idempotency-Key` 재요청 → 기존 Job 반환 → `200`
- [ ]  `syncType` 오류 → `400` `VALIDATION_ERROR`
- [ ]  진행 중인 동기화 존재 → `409` `SYNC_ALREADY_RUNNING`
- [ ]  연결된 소스 없음 → `422` `NO_CONNECTED_DATA_SOURCE`
- [ ]  오류 조건 → `429` `RATE_LIMITED`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  서로 다른 `Idempotency-Key`로 같은 기간을 두 번 수집 → 거래 건수·월 합계·Twin 입력 합계 불변
- [ ]  같은 외부 거래가 다음 증분 Job에 다시 포함됨 → 기존 거래 upsert, 중복 행 없음
- [ ]  제공자가 취소·정정한 동일 거래를 재수집 → 새 행이 아니라 기존 행의 상태·정정 값 갱신
- [ ]  외부 거래 ID 미제공 Adapter → 동일 입력에서 같은 fingerprint가 생성됨
- [ ]  같은 MOCK Seed 버전을 두 번 적재 → 거래·POS·정산 건수와 월 합계 및 Twin 입력 합계 불변
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
