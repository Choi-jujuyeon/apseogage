# 데이터 소스 API

> ID 접두사: `DS` · 등록 6건 · 기준 버전: v1.5

계좌 등 데이터 소스 연결 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `DS-01` | 데이터 소스 목록 조회 | `GET` | `/businesses/{businessId}/data-sources` | `REVIEW` | 고대영 |
| `DS-02` | 데이터 소스 연결 | `POST` | `/businesses/{businessId}/data-sources` | `REVIEW` | 고대영 |
| `DS-03` | 데이터 소스 상세 조회 | `GET` | `/businesses/{businessId}/data-sources/{dataSourceId}` | `REVIEW` | 고대영 |
| `DS-04` | 데이터 소스 재연결 | `POST` | `/businesses/{businessId}/data-sources/{dataSourceId}/reconnect` | `REVIEW` | 고대영 |
| `DS-05` | 데이터 소스 연결 해제 | `DELETE` | `/businesses/{businessId}/data-sources/{dataSourceId}` | `REVIEW` | 고대영 |
| `DS-06` | 연결 가능 계좌 목록 조회 | `GET` | `/businesses/{businessId}/bank-accounts` | `REVIEW` | 고대영 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [DS-01] 데이터 소스 목록 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-014, NFR-015 |
| 관련 이벤트 | 없음 |

계좌 · POS · 정산 소스의 연결 상태, 수집 기간, 건수, 마지막 성공 시각, 오류를 반환합니다. 일부 소스가 실패해도 200으로 응답하고 실패는 `error`로 표현합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/data-sources
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |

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
| sources | 데이터 소스 목록 | Array | O | `[{}]` |
| dataSourceId | 소스 ID | String | O | `ds_01JB1` |
| type | 소스 유형. `BANK_ACCOUNT` \| `POS` \| `CARD_SETTLEMENT` \| `DELIVERY_SETTLEMENT` \| `LOAN` | String(ENUM) | O | `BANK_ACCOUNT` |
| status | 연결 상태. `CONNECTING` \| `CONNECTED` \| `PARTIAL` \| `FAILED` \| `DISCONNECTED` | String(ENUM) | O | `CONNECTED` |
| adapterMode | 연동 방식. `REAL` \| `MOCK` \| `FILE` | String(ENUM) | O | `REAL` |
| displayName | 화면 표시명 | String | O | `신한은행 사업용 계좌` |
| accountNumberMasked | 마스킹 계좌번호. 원문은 미제공 | String | X | `110-***-****89` |
| currentBalance | 현재 잔액(원). 계좌만 | number | X | 10430000 |
| collectedFrom | 확보 데이터 시작일 | String | X | `2025-09-01` |
| collectedTo | 확보 데이터 종료일 | String | X | `2026-09-04` |
| transactionCount | 수집 건수 | number | O | 1842 |
| lastSucceededAt | 마지막 성공 시각 | String | X | `2026-09-05T09:00:00+09:00` |
| error | 실패 원인. 정상이면 null | Object | X | `{}` |
| error.code | 오류 코드 | String | O | `POS_UNAUTHORIZED` |
| error.message | 오류 메시지 | String | O | `POS 인증이 만료되었습니다.` |
| error.hint | 대체 경로 안내 | String | X | `재연결 또는 표준 파일 업로드로 진행할 수 있습니다.` |
| analysisReadiness.ready | 기준 미래 생성 가능 여부 | boolean | O | true |
| analysisReadiness.missing | 누락 데이터 안내 | Array | O | `["배달 정산 자료"]` |

```json
{
  "sources": [
    {
      "dataSourceId": "ds_01JB1",
      "type": "BANK_ACCOUNT",
      "status": "CONNECTED",
      "adapterMode": "REAL",
      "displayName": "신한은행 사업용 계좌",
      "accountNumberMasked": "110-***-****89",
      "currentBalance": 10430000,
      "collectedFrom": "2025-09-01",
      "collectedTo": "2026-09-04",
      "transactionCount": 1842,
      "lastSucceededAt": "2026-09-05T09:00:00+09:00",
      "error": null
    },
    {
      "dataSourceId": "ds_01JB2",
      "type": "POS",
      "status": "FAILED",
      "adapterMode": "REAL",
      "displayName": "Toss Place",
      "transactionCount": 12043,
      "lastSucceededAt": "2026-09-04T09:00:00+09:00",
      "error": {
        "code": "POS_UNAUTHORIZED",
        "message": "POS 인증이 만료되었습니다.",
        "hint": "재연결 또는 표준 파일 업로드로 진행할 수 있습니다."
      }
    }
  ],
  "analysisReadiness": { "ready": true, "missing": ["배달 정산 자료"] }
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 (일부 소스 실패 포함) |
| 404 | `BUSINESS_NOT_FOUND` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "BUSINESS_NOT_FOUND",
  "message": "사업장을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /data-sources
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, 공통규약 §27 |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | 공통규약 §13 |
| 계좌번호는 마스킹. CI·Token·Secret은 응답과 로그 어디에도 남기지 않는다 | 공통규약 §70 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  조회 성공 (일부 소스 실패 포함) → `200`
- [ ]  사업장을 찾을 수 없습니다. → `404` `BUSINESS_NOT_FOUND`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [DS-02] 데이터 소스 연결

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-001, FR-DATA-004, FR-DATA-005, FR-DATA-006, FR-DATA-007, FR-DATA-015, FR-DATA-017 |
| 관련 이벤트 | 없음 |

사업용 계좌 또는 POS를 연결합니다. 실제 API 접근이 불가한 소스는 동일 내부 계약의 `MOCK` 어댑터로 연결하며 정규화 결과는 같습니다. 연결 성공 시 Initial Sync Job이 함께 생성됩니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/data-sources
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
| type | 소스 유형. `BANK_ACCOUNT` \| `POS` \| `LOAN` | String(ENUM) | O | `BANK_ACCOUNT` |
| storeId | 귀속 매장. 계좌·대출은 사업장 공용이라 불필요 | String | △ (`POS`·정산 소스일 때 O) | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| adapterMode | 연동 방식. `REAL` \| `MOCK` | String(ENUM) | O | `REAL` |
| provider | 제공자. `SSAFY_FINANCE` \| `TOSS_PLACE` \| `MOCK_BANK` | String | O | `SSAFY_FINANCE` |
| authorizationCode | 제공자 인가 코드. **비밀번호·API Key 원문 전달 금지** | String | △ (`REAL`일 때 O) | `AC_9f2a...` |
| accountId | DS-06에서 선택한 계좌 식별자 | String | △ (계좌 연결 시 O) | `acc_882` |
| autoSyncEnabled | 자동 동기화 여부 | boolean | X | true |

> **POS 연결 시 수집 항목** — 일시 · 결제금액 · 결제수단 · 취소 · 환불 · 주문 수를 수집한다. 원본에 없는 값은 `'미제공'`으로 보존하고 임의로 채우지 않는다 (FR-DATA-006). 상품명 · 수량 · 상품별 매출은 POS가 제공하는 경우에만 수집하며 제공 여부를 응답의 `capabilities`로 알린다 (FR-DATA-007, Stretch).
>

> **계좌이체 API는 연결하지 않는다** — SSAFY 금융 API의 이체 기능은 테스트 거래 생성 범위로만 쓰고, 일반 사용자 화면과 AI Tool에 송금 권한을 주지 않는다 (FR-DATA-017).
>

```json
{
  "type": "BANK_ACCOUNT",
  "adapterMode": "REAL",
  "provider": "SSAFY_FINANCE",
  "authorizationCode": "AC_9f2a1b8c",
  "accountId": "acc_882",
  "autoSyncEnabled": true
}
```

---

### 2. Response — 201 Created

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `Location` | 생성된 리소스 조회 URL | `/api/v1/businesses/biz_01JAV8.../...` |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| dataSourceId | 생성된 소스 ID | String | O | `ds_01JB1` |
| type | 소스 유형 | String(ENUM) | O | `BANK_ACCOUNT` |
| status | 연결 상태. `CONNECTING` \| `CONNECTED` | String(ENUM) | O | `CONNECTING` |
| adapterMode | 연동 방식 | String(ENUM) | O | `REAL` |
| displayName | 화면 표시명 | String | O | `신한은행 사업용 계좌` |
| accountNumberMasked | 마스킹 계좌번호 | String | X | `110-***-****89` |
| initialSyncJob.jobId | 초기 수집 Job ID | String | O | `job_01JB1A` |
| initialSyncJob.status | Job 상태. `QUEUED` | String(ENUM) | O | `QUEUED` |
| createdAt | 연결 시각 | String | O | `2026-09-05T10:25:00+09:00` |

```json
{
  "dataSourceId": "ds_01JB1",
  "type": "BANK_ACCOUNT",
  "status": "CONNECTING",
  "adapterMode": "REAL",
  "displayName": "신한은행 사업용 계좌",
  "accountNumberMasked": "110-***-****89",
  "initialSyncJob": {
    "jobId": "job_01JB1A",
    "status": "QUEUED"
  },
  "createdAt": "2026-09-05T10:25:00+09:00"
}
```

---

### 3. Response — 200 OK (중복 요청)

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 (공통규약 §50).

Body 구조는 `201 Created`과 같다. 상태 값만 조회 시점의 실제 상태다.

---

### 4. Status

| status | response content |
| --- | --- |
| 201 | 연결 성공 · `Location` 헤더 포함 |
| 400 | `VALIDATION_ERROR` · 미지원 provider |
| 401 | `EXTERNAL_AUTH_FAILED` · 인가 코드 만료 |
| 409 | `DATA_SOURCE_ALREADY_CONNECTED` · 동일 유형·계좌 중복 연결 |
| 502 | `EXTERNAL_PROVIDER_UNAVAILABLE` · 외부 API 장애. 기존 데이터 유지, Mock·파일 경로 안내 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "미지원 provider",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /data-sources
→ 201

POST /sync-jobs
→ [SYNC-01] 동기화 실행
```

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, 공통규약 §27 |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | 공통규약 §50 |
| 계좌번호는 마스킹. CI·Token·Secret은 응답과 로그 어디에도 남기지 않는다 | 공통규약 §70 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 7. 검증 항목

- [ ]  연결 성공 · `Location` 헤더 포함 → `201`
- [ ]  미지원 provider → `400` `VALIDATION_ERROR`
- [ ]  인가 코드 만료 → `401` `EXTERNAL_AUTH_FAILED`
- [ ]  동일 유형·계좌 중복 연결 → `409` `DATA_SOURCE_ALREADY_CONNECTED`
- [ ]  외부 API 장애. 기존 데이터 유지, Mock·파일 경로 안내 → `502` `EXTERNAL_PROVIDER_UNAVAILABLE`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [DS-03] 데이터 소스 상세 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-014 |
| 관련 이벤트 | 없음 |

단일 소스의 연결 상태와 최근 동기화 이력을 조회합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/data-sources/{dataSourceId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `dataSourceId` | 데이터 소스 ID | String | O | `ds_01JB1M7XKPZ9WY2RTBCDEF` |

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

DS-01의 `sources[]` 단건 구조에 아래 필드가 추가됩니다.

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| recentSyncJobs | 최근 동기화 이력 (최대 5건) | Array | O | `[{}]` |
| recentSyncJobs[].jobId | Job ID | String | O | `job_01JB3` |
| recentSyncJobs[].type | 작업 유형. `INITIAL_SYNC` \| `INCREMENTAL_SYNC` | String(ENUM) | O | `INCREMENTAL_SYNC` |
| recentSyncJobs[].status | Job 상태. `SUCCEEDED` \| `FAILED` \| `RUNNING` | String(ENUM) | O | `SUCCEEDED` |
| recentSyncJobs[].processedCount | 처리 건수 | number | O | 24 |
| recentSyncJobs[].finishedAt | 종료 시각 | String | X | `2026-09-05T09:00:12+09:00` |

```json
{
  "dataSourceId": "ds_01JB1",
  "type": "BANK_ACCOUNT",
  "status": "CONNECTED",
  "adapterMode": "REAL",
  "displayName": "신한은행 사업용 계좌",
  "accountNumberMasked": "110-***-****89",
  "currentBalance": 10430000,
  "transactionCount": 1842,
  "lastSucceededAt": "2026-09-05T09:00:00+09:00",
  "error": null,
  "recentSyncJobs": [
    { "jobId": "job_01JB3", "type": "INCREMENTAL_SYNC", "status": "SUCCEEDED", "processedCount": 24, "finishedAt": "2026-09-05T09:00:12+09:00" }
  ]
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 404 | `DATA_SOURCE_NOT_FOUND` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "DATA_SOURCE_NOT_FOUND",
  "message": "데이터 소스를 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /data-sources/{dataSourceId}
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, 공통규약 §27 |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | 공통규약 §13 |
| 계좌번호는 마스킹. CI·Token·Secret은 응답과 로그 어디에도 남기지 않는다 | 공통규약 §70 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  데이터 소스를 찾을 수 없습니다. → `404` `DATA_SOURCE_NOT_FOUND`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [DS-04] 데이터 소스 재연결

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-016 |
| 관련 이벤트 | 없음 |

인증이 만료되거나 실패한 소스를 다시 연결합니다. 재연결 후 증분 수집 Job이 생성됩니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/data-sources/{dataSourceId}/reconnect
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `dataSourceId` | 데이터 소스 ID | String | O | `ds_01JB1M7XKPZ9WY2RTBCDEF` |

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
| authorizationCode | 새 인가 코드 | String | △ (`REAL`일 때 O) | `AC_1a2b3c` |
| adapterMode | 연동 방식 변경 시 지정. `REAL` \| `MOCK` | String(ENUM) | X | `REAL` |

```json
{
	"authorizationCode": "AC_1a2b3c",
	"adapterMode": "REAL"
}
```

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| dataSourceId | 소스 ID | String | O | `ds_01JB2` |
| type | 소스 유형. `BANK_ACCOUNT` \| `POS` \| `LOAN` | String(ENUM) | O | `POS` |
| status | 연결 상태. `CONNECTING` \| `CONNECTED` | String(ENUM) | O | `CONNECTING` |
| adapterMode | 연동 방식. `REAL` \| `MOCK` | String(ENUM) | O | `REAL` |
| displayName | 화면 표시명 | String | O | `Toss Place` |
| accountNumberMasked | 마스킹 계좌번호. 계좌 소스만 | String | X | `110-***-****89` |
| syncJob.jobId | 재연결 후 생성된 동기화 Job ID | String | O | `job_01JB7` |
| syncJob.type | Job 유형. `INCREMENTAL_SYNC` | String(ENUM) | O | `INCREMENTAL_SYNC` |
| syncJob.status | Job 상태. `QUEUED` | String(ENUM) | O | `QUEUED` |
| reconnectedAt | 재연결 시각 | String | O | `2026-09-05T10:41:00+09:00` |

```json
{
  "dataSourceId": "ds_01JB2",
  "type": "POS",
  "status": "CONNECTING",
  "adapterMode": "REAL",
  "displayName": "Toss Place",
  "accountNumberMasked": null,
  "syncJob": { "jobId": "job_01JB7", "type": "INCREMENTAL_SYNC", "status": "QUEUED" },
  "reconnectedAt": "2026-09-05T10:41:00+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 재연결 접수 |
| 401 | `EXTERNAL_AUTH_FAILED` |
| 404 | `DATA_SOURCE_NOT_FOUND` |
| 502 | `EXTERNAL_PROVIDER_UNAVAILABLE` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 401,
  "code": "EXTERNAL_AUTH_FAILED",
  "message": "연동 인증이 만료되었습니다. 다시 연결해 주세요.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
POST /data-sources/{dataSourceId}/reconnect
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | 공통규약 §13 |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | 공통규약 §50 |
| 계좌번호는 마스킹. CI·Token·Secret은 응답과 로그 어디에도 남기지 않는다 | 공통규약 §70 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  재연결 접수 → `200`
- [ ]  연동 인증이 만료되었습니다. 다시 연결해 주세요. → `401` `EXTERNAL_AUTH_FAILED`
- [ ]  데이터 소스를 찾을 수 없습니다. → `404` `DATA_SOURCE_NOT_FOUND`
- [ ]  연동 기관에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요. → `502` `EXTERNAL_PROVIDER_UNAVAILABLE`
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [DS-05] 데이터 소스 연결 해제

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-016, NFR-031 |
| 관련 이벤트 | 없음 |

소스 연결을 해제합니다. 영향 범위와 데이터 보존 정책을 함께 안내합니다.

---

### 1. Request

```
DELETE /api/v1/businesses/{businessId}/data-sources/{dataSourceId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `dataSourceId` | 데이터 소스 ID | String | O | `ds_01JB1M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Query Parameter

`/api/v1/businesses/biz_01JAV8/data-sources/ds_01JB2?keepData=true`

| key | 설명 | 타입 | 기본값 | 필수 | 예시 |
| --- | --- | --- | --- | --- | --- |
| keepData | 수집된 거래 보존 여부 | boolean | true | X | true |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| dataSourceId | 소스 ID | String | O | `ds_01JB2` |
| status | 연결 상태. `DISCONNECTED` | String(ENUM) | O | `DISCONNECTED` |
| dataRetention.keptTransactions | 보존되는 거래 건수 | number | O | 12043 |
| dataRetention.affectedFeatures | 사용 불가해지는 기능 | Array | O | `["POS 매출 패턴"]` |
| dataRetention.policy | 보존 정책 안내 문구 | String | O | `수집된 거래는 90일간 보존됩니다.` |
| credentialRevoked | 저장된 연결정보 폐기 및 Access Token Cache 삭제 여부 | boolean | O | true |

```json
{
  "dataSourceId": "ds_01JB2",
  "status": "DISCONNECTED",
  "dataRetention": {
    "keptTransactions": 12043,
    "affectedFeatures": ["POS 매출 패턴", "정산 대사"],
    "policy": "수집된 거래는 90일간 보존되며 신규 수집만 중단됩니다."
  },
  "credentialRevoked": true
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 해제 성공 + 보존 정책 안내 |
| 404 | `DATA_SOURCE_NOT_FOUND` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "DATA_SOURCE_NOT_FOUND",
  "message": "데이터 소스를 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
DELETE /data-sources/{dataSourceId}
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | 공통규약 §13 |
| 계좌번호는 마스킹. CI·Token·Secret은 응답과 로그 어디에도 남기지 않는다 | 공통규약 §70 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  해제 성공 + 보존 정책 안내 → `200`
- [ ]  데이터 소스를 찾을 수 없습니다. → `404` `DATA_SOURCE_NOT_FOUND`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [DS-06] 연결 가능 계좌 목록 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-001 |
| 관련 이벤트 | 없음 |

제공자에서 조회 가능한 사업용 계좌 목록을 반환합니다. 사용자가 분석할 계좌를 선택하는 화면에 사용합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/bank-accounts
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Query Parameter

`/api/v1/businesses/biz_01JAV8/bank-accounts?provider=SSAFY_FINANCE`

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| provider | 조회할 제공자. `SSAFY_FINANCE` \| `MOCK_BANK` | String | O | `SSAFY_FINANCE` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| accounts | 계좌 목록 | Array | O | `[{}]` |
| accountId | 계좌 식별자 (DS-02에 전달) | String | O | `acc_882` |
| bankName | 은행명 | String | O | `신한은행` |
| accountNumberMasked | 마스킹 계좌번호 | String | O | `110-***-****89` |
| accountType | 계좌 종류. `CHECKING` \| `SAVINGS` | String(ENUM) | O | `CHECKING` |
| balance | 현재 잔액(원) | number | O | 10430000 |
| connected | 이미 연결된 계좌인지 | boolean | O | false |

```json
{
  "accounts": [
    {
      "accountId": "acc_882",
      "bankName": "신한은행",
      "accountNumberMasked": "110-***-****89",
      "accountType": "CHECKING",
      "balance": 10430000,
      "connected": false
    }
  ]
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 400 | `VALIDATION_ERROR` · provider 누락 |
| 502 | `EXTERNAL_PROVIDER_UNAVAILABLE` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "provider 누락",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /bank-accounts
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, 공통규약 §27 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 계좌번호는 마스킹. CI·Token·Secret은 응답과 로그 어디에도 남기지 않는다 | 공통규약 §70 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  provider 누락 → `400` `VALIDATION_ERROR`
- [ ]  연동 기관에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요. → `502` `EXTERNAL_PROVIDER_UNAVAILABLE`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가
