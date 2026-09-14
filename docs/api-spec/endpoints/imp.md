# Import API

> 2026-09-14 S15P21A308-240 / BE-009: 대표 배달사로 쿠팡이츠를 지정했고
> [이미지 기준 XLSX 파서](../../specs/2026-09-14-coupang-settlement-import-be009.md)를 구현했다.
> 입금일 없이 금액을 읽는 내부 결과이며 DB/현금흐름 반영 성공은 아니다. 아래 공개 HTTP 계약은 계속 REVIEW다.
> 현재 파일명만 보관하는 프론트 화면과 연결할 Controller/Gateway 경로는 구현되지 않았다.

> 2026-09-14 S15P21A308-239 / BE-008: FR-DATA-008은 POS·확인된 계좌 정산 입금에서 가정을 추정하고 사용자에게 확인하는 흐름으로 변경 승인됐다. 이 페이지의 파일 검증/Import 계약과 기존 어댑터는 유지한다. 가정 조회·결정은 [FIN-I08/09](../internal/settlement-assumptions.md)로 분리하며 IMP 요청에 추정값을 원본처럼 넣지 않는다. 공개 가정 확인 경로는 아직 REVIEW/미연결이다.

> ID 접두사: `IMP` · 등록 3건 · 기준 버전: v1.5

CSV·정산 파일 검증과 반영 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

> 2026-09-14 · S15P21A308-236 / BE-007: 표준 POS CSV의 내부 정규화·저장 단계를
> [236 Spec](../../specs/2026-09-14-pos-standard-import-be007.md)에 구현했다.
> 이는 아래 IMP 엔드포인트 구현/승인이 아니다. 업로드 원본 저장·import_file 등록·상태 전이와
> 정상 행 선택 처리는 BE-010 호출자 범위다. `Content-Type: application/json`과 Binary
> Request Part의 전송 방식 충돌을 해소하고 Gateway 공개 경로를 연결해야 프론트에서 사용할 수 있다.
> 아래 HTTP 계약은 REVIEW를 유지한다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `IMP-01` | 업로드 파일 사전 검증 | `POST` | `/businesses/{businessId}/stores/{storeId}/imports/validate` | `REVIEW` | 김민서 |
| `IMP-02` | 파일 Import 실행 | `POST` | `/businesses/{businessId}/stores/{storeId}/imports` | `REVIEW` | 김민서 |
| `IMP-03` | Import 결과 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/imports/{importId}` | `REVIEW` | 김민서 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [IMP-01] 업로드 파일 사전 검증

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-010 |
| 관련 이벤트 | 없음 |

업로드 전 파일 유형 · 필수 열 · 행 값을 검증하고 오류 행과 사유, 정상 행 수를 반환합니다. 이 단계에서는 데이터를 반영하지 않습니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/imports/validate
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
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Request Part

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| file | 업로드 파일 (최대 20MB · 10,000행). `.xlsx` \| `.csv` | Binary | O | `카드정산_2026-08.xlsx` |
| importType | 파일 종류. `CARD_SETTLEMENT` \| `DELIVERY_SETTLEMENT` \| `POS_STANDARD` | String(ENUM) | O | `CARD_SETTLEMENT` |
| platform | 플랫폼. `SHINHAN_CARD` \| `BAEMIN` \| `COUPANG_EATS` | String | △ | `SHINHAN_CARD` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| validationId | 검증 결과 ID (IMP-02에 전달) | String | O | `val_01JB4` |
| importType | 파일 종류 | String(ENUM) | O | `CARD_SETTLEMENT` |
| fileName | 원본 파일명 | String | O | `카드정산_2026-08.xlsx` |
| totalRows | 전체 행 수 | number | O | 312 |
| validRows | 정상 행 수 | number | O | 309 |
| errorRows | 오류 행 수 | number | O | 3 |
| columnCheck.missingColumns | 누락 필수 열 | Array | O | `[]` |
| columnCheck.unknownColumns | 정의되지 않은 열 | Array | O | `["비고"]` |
| errors | 오류 행 상세 | Array | O | `[{}]` |
| errors[].rowNumber | 행 번호 | number | O | 17 |
| errors[].column | 오류 열 | String | O | `정산예정일` |
| errors[].reason | 오류 사유 | String | O | `날짜 형식이 아닙니다.` |
| errors[].value | 원본 값 | String | X | `2026/13/01` |
| duplicateCheck.duplicatedRows | 이미 반영된 중복 행 수 | number | O | 12 |
| expiresAt | 검증 결과 만료 시각 (1시간) | String | O | `2026-09-05T11:26:00+09:00` |

```json
{
  "validationId": "val_01JB4",
  "importType": "CARD_SETTLEMENT",
  "fileName": "카드정산_2026-08.xlsx",
  "totalRows": 312,
  "validRows": 309,
  "errorRows": 3,
  "columnCheck": { "missingColumns": [], "unknownColumns": ["비고"] },
  "errors": [
    { "rowNumber": 17, "column": "정산예정일", "reason": "날짜 형식이 아닙니다.", "value": "2026/13/01" },
    { "rowNumber": 88, "column": "실정산액", "reason": "숫자가 아닙니다.", "value": "-" }
  ],
  "duplicateCheck": { "duplicatedRows": 12, "policy": "중복 행은 반영되지 않습니다." },
  "expiresAt": "2026-09-05T11:26:00+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 검증 완료 (오류 행 포함) |
| 400 | `UNSUPPORTED_FILE_TYPE` · 지원하지 않는 확장자 |
| 413 | `FILE_TOO_LARGE` · 20MB 초과 |
| 422 | `FILE_COLUMN_MISSING` · 필수 열 누락으로 처리 중단. `details`에 누락 열과 지원 양식 안내 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "UNSUPPORTED_FILE_TYPE",
  "message": "지원하지 않는 파일 형식입니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
POST /stores/{storeId}/imports/validate
→ 200

POST /stores/{storeId}/imports
→ [IMP-02] 파일 Import 실행
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  검증 완료 (오류 행 포함) → `200`
- [ ]  지원하지 않는 확장자 → `400` `UNSUPPORTED_FILE_TYPE`
- [ ]  20MB 초과 → `413` `FILE_TOO_LARGE`
- [ ]  필수 열 누락으로 처리 중단. `details`에 누락 열과 지원 양식 안내 → `422` `FILE_COLUMN_MISSING`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [IMP-02] 파일 Import 실행

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-008, FR-DATA-009, FR-DATA-011, NFR-003 |
| 관련 이벤트 | 완료 시 Financial이 Twin 재생성 필요 여부를 판단 |

검증을 통과한 파일을 실제로 반영합니다. 동일 파일 · 동일 원본 거래는 두 번 처리해도 건수와 합계가 증가하지 않습니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/imports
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

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| validationId | IMP-01 검증 결과 ID | String | O | `val_01JB4` |
| errorRowPolicy | 오류 행 처리 방식. `SKIP_ERROR_ROWS` \| `ABORT_ALL` | String(ENUM) | O | `SKIP_ERROR_ROWS` |

```json
{
	"validationId": "val_01JB4",
	"errorRowPolicy": "SKIP_ERROR_ROWS"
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
| jobId | Job ID | String | O | `job_01JB5` |
| type | 작업 유형. `IMPORT` | String(ENUM) | O | `IMPORT` |
| status | Job 상태. `QUEUED` | String(ENUM) | O | `QUEUED` |

```json
{
  "jobId": "job_01JB5",
  "type": "IMPORT",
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
| 404 | `VALIDATION_NOT_FOUND` · 검증 결과 만료(1시간) |
| 409 | `DUPLICATE_IMPORT` · 동일 파일 Hash 이미 반영 |
| 422 | `IMPORT_HAS_ERROR_ROWS` · `ABORT_ALL` 선택 시 오류 행 존재 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "VALIDATION_NOT_FOUND",
  "message": "검증 결과가 만료되었습니다. 파일을 다시 올려 주세요.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /stores/{storeId}/imports
→ 202 { jobId }
   Location: .../jobs/{jobId}

GET .../jobs/{jobId}
→ 200 { status: "RUNNING", progress }
← 2초 간격

GET .../jobs/{jobId}
→ 200 { status: "SUCCEEDED", resultRef }

GET /jobs/{jobId}
→ [JOB-01] Job 상태 조회

GET /stores/{storeId}/imports/{importId}
→ [IMP-03] Import 결과 조회
```

권한이 확인된 영속 접수 Job이 아직 실행되지 않았으면 `QUEUED`를 반환한다. 영속 접수 기록이 없는 ID나 접근할 수 없는 Job은 `404`로 처리한다 (FR-JOB-004, [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링) |
| 이벤트 발행은 Outbox를 거친다. `KafkaTemplate`을 직접 부르지 않는다 | NFR-020 |
| 실행 중 데이터가 갱신돼도 시작 시점 버전으로 완료한다 | [API 공통 규약](../common.md#11-구현-시-반드시-지킬-것) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 7. 검증 항목

- [ ]  접수 성공 → `202`
- [ ]  검증 결과 만료(1시간) → `404` `VALIDATION_NOT_FOUND`
- [ ]  동일 파일 Hash 이미 반영 → `409` `DUPLICATE_IMPORT`
- [ ]  선택 시 오류 행 존재 → `422` `IMPORT_HAS_ERROR_ROWS`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [IMP-03] Import 결과 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-010, FR-DATA-011 |
| 관련 이벤트 | 없음 |

반영된 행 수, 건너뛴 행 수, 중복 행 수와 생성된 이벤트 수를 조회합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/imports/{importId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `importId` | Import ID | String | O | `imp_01JB5M7XKPZ9WY2RTBCDEF` |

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
| importId | Import ID | String | O | `imp_01JB5` |
| importType | 파일 종류. `CARD_SETTLEMENT` \| `DELIVERY_SETTLEMENT` \| `POS_STANDARD` | String(ENUM) | O | `CARD_SETTLEMENT` |
| status | 처리 상태. `SUCCEEDED` \| `FAILED` \| `RUNNING` | String(ENUM) | O | `SUCCEEDED` |
| appliedRows | 반영된 행 수 | number | O | 297 |
| skippedRows | 건너뛴 오류 행 수 | number | O | 3 |
| duplicatedRows | 중복으로 제외된 행 수 | number | O | 12 |
| createdEvents | 생성된 CashFlowEvent 수 | number | O | 297 |
| periodFrom | 데이터 시작일 | String | O | `2026-08-01` |
| periodTo | 데이터 종료일 | String | O | `2026-08-31` |
| fileName | 원본 파일명 | String | O | `카드정산_2026-08.xlsx` |
| processedAt | 처리 완료 시각 | String | O | `2026-09-05T10:31:20+09:00` |

```json
{
  "importId": "imp_01JB5",
  "importType": "CARD_SETTLEMENT",
  "status": "SUCCEEDED",
  "appliedRows": 297,
  "skippedRows": 3,
  "duplicatedRows": 12,
  "createdEvents": 297,
  "periodFrom": "2026-08-01",
  "periodTo": "2026-08-31",
  "fileName": "카드정산_2026-08.xlsx",
  "processedAt": "2026-09-05T10:31:20+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 404 | `IMPORT_NOT_FOUND` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "IMPORT_NOT_FOUND",
  "message": "업로드 내역을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /stores/{storeId}/imports/{importId}
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  업로드 내역을 찾을 수 없습니다. → `404` `IMPORT_NOT_FOUND`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
