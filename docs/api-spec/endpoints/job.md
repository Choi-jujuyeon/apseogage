# 비동기 Job API

> ID 접두사: `JOB` · 등록 4건 · 기준 버전: v1.5

비동기 작업 상태·재시도·취소 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `JOB-01` | Job 상태 조회 | `GET` | `/businesses/{businessId}/jobs/{jobId}` | `REVIEW` | 최태선 |
| `JOB-02` | 진행 중 Job 목록 조회 | `GET` | `/businesses/{businessId}/jobs` | `REVIEW` | 최태선 |
| `JOB-03` | 실패 Job 재시도 | `POST` | `/businesses/{businessId}/jobs/{jobId}/retry` | `REVIEW` | 최태선 |
| `JOB-04` | Job 취소 (Stretch) | `POST` | `/businesses/{businessId}/jobs/{jobId}/cancel` | `REVIEW` | 최태선 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 최태선 · Notion 상세 계약 이관본

## [JOB-01] Job 상태 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Edge API |
| 소유 스키마 | `financial` · `simulation` · AI Job 저장소 (조회) |
| 요구사항 | FR-JOB-002, FR-JOB-003, FR-JOB-004, FR-JOB-006, FR-JOB-007 |
| 관련 이벤트 | 없음 |
| 상태 | ⚠️ **구현 전 스키마·인프라 작업 필요** |

AI_CFO는 Scenario 서비스가 소유하고 성공 시 resultRef={type:AI_CFO,id:agentRunId}로 AI-09를 조회한다. JOB-02의 type 필터도 AI_CFO를 허용한다.

모든 비동기 작업(동기화 · Import · Twin 생성 · Simulation · 탐색 · 재평가 · 백테스트 · AI 답변 생성)이 이 엔드포인트를 공유합니다. 새로고침 후에도 같은 `jobId`로 진행 상황이 복원됩니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/jobs/{jobId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `jobId` | Job ID | String | O | `job_01JM1M7XKPZ9WY2RTBCDEF` |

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
| jobId | Job ID | String | O | `job_01JL1` |
| requestId | 요청 추적 ID | String | O | `9f1c3a5e-2b41-...` |
| type | 작업 유형. `INITIAL_SYNC` \| `INCREMENTAL_SYNC` \| `IMPORT` \| `TWIN_BUILD` \| `SIMULATION` \| `OPTIMIZATION` \| `LIMIT_ANALYSIS` \| `REEVALUATION` \| `BACKTEST` \| `AI_ANSWER` \| `AI_CFO` | String(ENUM) | O | `OPTIMIZATION` |
| status | Job 상태. `QUEUED` \| `RUNNING` \| `SUCCEEDED` \| `FAILED` \| `CANCELLED` | String(ENUM) | O | `SUCCEEDED` |
| progress | 진행률. 0~100 | number | O | 100 |
| phase | 현재 단계. 공통 완료 `COMPLETED`; AI_ANSWER는 `CONTEXT_LOADING` \| `TOOL_CALLING` \| `ANSWER_GENERATING` \| `ANSWER_VALIDATING`을 사용 | String(ENUM) | O | `COMPLETED` |
| processedCount | 처리 건수. 건수 개념이 없는 AI_ANSWER 등은 null | number | X | 100 |
| totalCount | 전체 건수. 추정 불가 시 null | number | X | 100 |
| retryable | 재시도 가능 여부 | boolean | O | false |
| error | 실패 원인. 정상이면 null | Object | X | `null` |
| error.code | 오류 코드 | String | O | `FILE_ROW_PARSE_ERROR` |
| error.message | 오류 메시지 | String | O | `88행 금액 형식 오류` |
| error.hint | 대응 안내 | String | X | `오류 행을 건너뛰고 재시도할 수 있습니다.` |
| resultRef | 결과 리소스 위치 | Object | X | `{}` |
| resultRef.type | 결과 유형. `SIMULATION_RESULT` \| `OPTIMIZATION` \| `IMPORT` \| `TWIN` \| `LIMIT_ANALYSIS` \| `BACKTEST` \| `AI_MESSAGE` \| `AI_CFO` | String(ENUM) | O | `OPTIMIZATION` |
| resultRef.id | 결과 ID | String | O | `opt_01JL9` |
| staleTwin | 실행 중 Twin 갱신됨 → 재실행 안내 | boolean | O | false |
| lastSucceededAt | 실패 시 마지막 성공 시각 | String | X | `2026-09-05T11:44:00+09:00` |
| startedAt / finishedAt | 시작·종료 시각 | String | X | `2026-09-05T11:45:00+09:00` |

**진행 중**

```json
{
  "jobId": "job_01JM1",
  "type": "SIMULATION",
  "status": "RUNNING",
  "progress": 45,
  "phase": "SIMULATING",
  "processedCount": 450,
  "totalCount": 1000,
  "retryable": true,
  "error": null,
  "resultRef": null,
  "startedAt": "2026-09-05T11:45:00+09:00",
  "finishedAt": null
}
```

**완료**

```json
{
  "jobId": "job_01JL1",
  "type": "OPTIMIZATION",
  "status": "SUCCEEDED",
  "progress": 100,
  "phase": "COMPLETED",
  "processedCount": 100,
  "totalCount": 100,
  "retryable": false,
  "resultRef": { "type": "OPTIMIZATION", "id": "opt_01JL9" },
  "staleTwin": false,
  "finishedAt": "2026-09-05T11:45:08+09:00"
}
```

**AI 답변 완료**

```json
{
  "jobId": "job_ai_01",
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11",
  "type": "AI_ANSWER",
  "status": "SUCCEEDED",
  "progress": 100,
  "phase": "COMPLETED",
  "processedCount": null,
  "totalCount": null,
  "retryable": false,
  "error": null,
  "resultRef": {
    "type": "AI_MESSAGE",
    "id": "msg_02"
  },
  "staleTwin": false,
  "startedAt": "2026-09-02T10:05:00+09:00",
  "finishedAt": "2026-09-02T10:05:08+09:00"
}
```

**실패**

```json
{
  "jobId": "job_01JL2",
  "type": "IMPORT",
  "status": "FAILED",
  "progress": 62,
  "phase": "NORMALIZING",
  "retryable": true,
  "error": {
    "code": "FILE_ROW_PARSE_ERROR",
    "message": "88행 금액 형식 오류",
    "hint": "오류 행을 건너뛰고 재시도할 수 있습니다."
  },
  "lastSucceededAt": "2026-09-05T11:44:00+09:00",
  "resultRef": null
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 404 | `JOB_NOT_FOUND` |

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "JOB_NOT_FOUND",
  "message": "작업을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /jobs/{jobId}
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. ⚠️ 구현 전 필요한 것

**1. Job 저장소가 도메인별로 나뉜다**

`GET .../jobs/{jobId}` 하나로 모든 Job을 조회하지만 Job은 도메인 소유 서비스별 저장소에 있다. AI 질문도 같은 공통 조회 계약을 사용하므로 AI Orchestrator가 `AI_ANSWER` 상태 조회 Adapter를 제공해야 한다.

```
financial.SYNC_JOB        INITIAL_SYNC / INCREMENTAL_SYNC / RECONCILIATION / IMPORT
simulation.SIMULATION_JOB BASELINE / SIMULATION / OPTIMIZATION / REEVALUATION / BACKTEST
ai.AI_ANSWER_JOB          AI_ANSWER
```

컬럼 구성도 다르다. `SYNC_JOB`은 `processed_count`·`created_count`·`duplicate_count`를, `SIMULATION_JOB`은 `generated_candidate_count`·`evaluated_candidate_count`·`infeasible_reason`을 가진다. `AI_ANSWER_JOB`은 conversation·USER 메시지·ASSISTANT placeholder와 단계·오류를 연결한다.

| 안 | 내용 | 영향 |
| --- | --- | --- |
| **A** | `jobId` 접두어 또는 등록된 owner로 분기. Edge API가 소유 서비스의 Adapter를 조회해 공통 형태로 변환 | Edge에 매핑 로직. 응답 스키마는 하나로 유지 |
| B | Job 테이블 통합 | 마이그레이션 큼. 서비스 간 스키마 소유 원칙 위반 |
| C | `/sync-jobs/{id}`, `/simulation-jobs/{id}`, `/ai-answer-jobs/{id}`로 분리 | 클라이언트 폴링 코드가 도메인별로 나뉨 |

**A를 권장한다.** 클라이언트는 어떤 작업이든 `jobId` 하나로 폴링하면 되고, 서비스 경계도 지켜진다.

**2. 유형별 상세 필드**

응답의 `processedCount`·`totalCount`는 SYNC 계열에서만 값이 있고, 탐색 계열은 `generatedCandidateCount` 등을 쓴다. `AI_ANSWER`는 건수 개념이 없으므로 두 필드를 null로 반환하고 `phase`로 진행 상태를 표시한다.

**3. AI 답변 메시지 연결**

AI-11은 USER 메시지와 ASSISTANT placeholder를 먼저 생성한 뒤 `AI_ANSWER` Job과 연결한다. 성공 시 `resultRef.type=AI_MESSAGE`, `resultRef.id=assistantMessageId`를 반환한다. 실패 Job을 JOB-03으로 재시도해도 같은 placeholder를 갱신하며 USER·ASSISTANT 메시지를 추가 생성하지 않는다.

---

---

### 7. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  작업을 찾을 수 없습니다. → `404` `JOB_NOT_FOUND`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  AI_ANSWER 성공 → `resultRef.type=AI_MESSAGE`, `id=assistantMessageId`

---

> 상태: `REVIEW` · 담당자: 최태선 · Notion 상세 계약 이관본

## [JOB-02] 진행 중 Job 목록 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Edge API |
| 소유 스키마 | `financial` · `simulation` · AI Job 저장소 (조회) |
| 요구사항 | FR-JOB-004, E2E-09 |
| 관련 이벤트 | 없음 |

새로고침 후 진행 중이던 작업을 복원할 때 사용합니다. `type=AI_ANSWER`도 같은 목록에 포함되며, AI 대화 화면은 AI-13 목록과 AI-12 상세의 `activeAnswer`·`generation.jobId`를 함께 사용해 해당 대화를 찾습니다. 중복 Job을 생성하지 않고 기존 Job의 진행 상황을 이어서 표시합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/jobs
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

`/api/v1/businesses/biz_01JAV8/jobs?status=QUEUED,RUNNING&type=AI_ANSWER`

| key | 설명 | 타입 | 기본값 | 필수 | 예시 |
| --- | --- | --- | --- | --- | --- |
| status | 상태 필터 (콤마 다중). JobStatus | String(ENUM) | 전체 상태 | X | `QUEUED,RUNNING` |
| type | 작업 유형 필터 (콤마 다중). JobType이며 `AI_ANSWER` 포함 | String(ENUM) | 전체 유형 | X | `AI_ANSWER` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| content | 진행 중 Job 목록 | Array | O | `[{}]` |
| content[].jobId | Job ID | String | O | `job_01JM1` |
| content[].type | 작업 유형. JobType | String(ENUM) | O | `SIMULATION` |
| content[].status | Job 상태. `QUEUED` \| `RUNNING` | String(ENUM) | O | `RUNNING` |
| content[].progress | 진행률 (0~100) | number | O | 45 |
| content[].phase | 현재 단계 | String | O | `SIMULATING` |
| content[].processedCount | 처리 건수 | number | X | 450 |
| content[].totalCount | 전체 건수. 추정 불가 시 null | number | X | 1000 |
| content[].startedAt | 시작 시각 | String | X | `2026-09-05T11:45:00+09:00` |
| page | 페이지 정보 | Object | O | `{}` |

```json
{
  "content": [
    { "jobId": "job_ai_01", "type": "AI_ANSWER", "status": "RUNNING", "progress": 70, "phase": "ANSWER_GENERATING" }
  ],
  "page": { "number": 0, "size": 20, "totalElements": 1, "totalPages": 1 }
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 (진행 중 Job 없으면 빈 배열) |
| 400 | `VALIDATION_ERROR` · `status`·`type`에 정의되지 않은 값 전달 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "`status`·`type`에 정의되지 않은 값 전달",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /jobs
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  조회 성공 (진행 중 Job 없으면 빈 배열) → `200`
- [ ]  `status`·`type`에 정의되지 않은 값 전달 → `400` `VALIDATION_ERROR`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  `type=AI_ANSWER` 필터로 진행 중인 AI 답변 Job을 조회할 수 있는가

---

> 상태: `REVIEW` · 담당자: 최태선 · Notion 상세 계약 이관본

## [JOB-03] 실패 Job 재시도

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Edge API |
| 소유 스키마 | `financial` · `simulation` · AI Job 저장소 (조회) |
| 요구사항 | FR-JOB-005, NFR-003, NFR-016 |
| 관련 이벤트 | 없음 |

실패한 Job을 안전한 경우에 한해 재시도합니다. 재시도가 중복 거래·중복 결과를 만들지 않습니다. `AI_ANSWER` 재시도는 원래 USER 메시지와 ASSISTANT placeholder를 그대로 사용하고 AI-12의 `generation.jobId`만 새 Job으로 바꿉니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/jobs/{jobId}/retry
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `jobId` | Job ID | String | O | `job_01JM1M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Idempotency-Key` | 중복 실행 방지 | String(UUID) | O | `4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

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
| jobId | 재시도 Job ID | String | O | `job_01JL3` |
| retriedFromJobId | 원본 Job ID | String | O | `job_01JL2` |
| type | 작업 유형. JobType | String(ENUM) | O | `IMPORT` |
| status | Job 상태. `QUEUED` | String(ENUM) | O | `QUEUED` |

```json
{
  "jobId": "job_01JL3",
  "retriedFromJobId": "job_01JL2",
  "type": "IMPORT",
  "status": "QUEUED"
}
```

---

### 3. Response — 200 OK (중복 요청)

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 ([API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

Body 구조는 `202 Accepted`과 같다. 상태 값만 조회 시점의 실제 상태다.

`type=AI_ANSWER`이면 응답 후 AI-12를 다시 조회해 같은 `assistantMessageId`의 새 `generation.jobId`를 사용한다. 재시도 Job 성공 시 JOB-01의 `resultRef.id`도 그 `assistantMessageId`와 같아야 한다.

---

### 4. Status

| status | response content |
| --- | --- |
| 202 | 재시도 접수 |
| 404 | `JOB_NOT_FOUND` |
| 409 | `JOB_NOT_RETRYABLE` · `retryable: false` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "JOB_NOT_FOUND",
  "message": "작업을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /jobs/{jobId}/retry
→ 202 { jobId }
   Location: .../jobs/{jobId}

GET .../jobs/{jobId}
→ 200 { status: "RUNNING", progress }
← 2초 간격

GET .../jobs/{jobId}
→ 200 { status: "SUCCEEDED", resultRef }
```

권한이 확인된 영속 접수 Job이 아직 실행되지 않았으면 `QUEUED`를 반환한다. 영속 접수 기록이 없는 ID나 접근할 수 없는 Job은 `404`로 처리한다 (FR-JOB-004, [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링) |
| 이벤트 발행은 Outbox를 거친다. `KafkaTemplate`을 직접 부르지 않는다 | NFR-020 |
| 실행 중 데이터가 갱신돼도 시작 시점 버전으로 완료한다 | [API 공통 규약](../common.md#11-구현-시-반드시-지킬-것) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 7. 검증 항목

- [ ]  재시도 접수 → `202`
- [ ]  작업을 찾을 수 없습니다. → `404` `JOB_NOT_FOUND`
- [ ]  `retryable: false` → `409` `JOB_NOT_RETRYABLE`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  AI_ANSWER 재시도 → USER·ASSISTANT 메시지 수 불변, placeholder의 generation.jobId만 새 Job ID로 변경
- [ ]  AI_ANSWER 재시도 성공 → resultRef.id가 기존 assistantMessageId와 일치
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 최태선 · Notion 상세 계약 이관본

## [JOB-04] Job 취소 (Stretch)

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Edge API |
| 소유 스키마 | `financial` · `simulation` (조회) |
| 요구사항 | FR-JOB-008 (Stretch) |
| 관련 이벤트 | 없음 |

오래 걸리는 탐색 Job을 취소합니다. 취소된 Job의 결과는 최종 저장 결과로 사용하지 않습니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/jobs/{jobId}/cancel
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `jobId` | Job ID | String | O | `job_01JM1M7XKPZ9WY2RTBCDEF` |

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
| jobId | Job ID | String | O | `job_01JL1` |
| status | Job 상태. `CANCELLED` | String(ENUM) | O | `CANCELLED` |
| cancelledAt | 취소 시각 | String | O | `2026-09-05T11:46:00+09:00` |

```json
{
	"jobId": "job_01JL1",
	"status": "CANCELLED",
	"cancelledAt": "2026-09-05T11:46:00+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 취소 성공 |
| 404 | `JOB_NOT_FOUND` |
| 409 | `JOB_ALREADY_FINISHED` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "JOB_NOT_FOUND",
  "message": "작업을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
POST /jobs/{jobId}/cancel
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  취소 성공 → `200`
- [ ]  작업을 찾을 수 없습니다. → `404` `JOB_NOT_FOUND`
- [ ]  이미 완료된 작업입니다. → `409` `JOB_ALREADY_FINISHED`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
