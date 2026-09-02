# 동기화 API

> ID 접두사: `SYNC` · 등록 1건 · 기준 버전: v1.5

데이터 동기화 Job 접수 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `SYNC-01` | 동기화 실행 | `POST` | `/businesses/{businessId}/sync-jobs` | `REVIEW` | 고대영 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [SYNC-01] 동기화 실행

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-002, FR-DATA-003, FR-JOB-001 |
| 관련 이벤트 | 완료 시 Financial이 Twin 재생성 필요 여부를 판단 |

최초 연결 시 현재 잔액과 최근 3~6개월 거래를 수집하고, 이후에는 마지막 성공 지점 이후의 신규 거래만 증분 수집합니다. 비동기 Job으로 처리합니다.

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
| months | 수집 개월 수 (`INITIAL`만, 기본 6, 최대 12) | number | X | 12 |

```json
{
	"syncType": "INITIAL",
	"dataSourceIds": ["ds_01JB1", "ds_01JB2"],
	"months": 12
}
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

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 (공통규약 §50).

Body 구조는 `202 Accepted`과 같다. 상태 값만 조회 시점의 실제 상태다.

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

Job 레코드가 생성되기 전에 상태를 조회하면 `404`가 아니라 `QUEUED`를 반환한다 (FR-JOB-004, 공통규약 §54).

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | 공통규약 §50 |
| 이벤트 발행은 Outbox를 거친다. `KafkaTemplate`을 직접 부르지 않는다 | NFR-020 |
| 실행 중 데이터가 갱신돼도 시작 시점 버전으로 완료한다 | 공통규약 §52 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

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
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
