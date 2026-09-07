# 거래·분류 API

> ID 접두사: `TX` · 등록 4건 · 기준 버전: v1.5

거래 조회와 분류 규칙 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `TX-01` | 거래 목록 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/transactions` | `REVIEW` | 박상은 |
| `TX-02` | 거래 분류 변경·분석 제외 | `PATCH` | `/businesses/{businessId}/stores/{storeId}/transactions/{transactionId}` | `REVIEW` | 박상은 |
| `TX-03` | 분류 규칙 목록 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/classification-rules` | `REVIEW` | 박상은 |
| `TX-04` | 분류 규칙 되돌리기 | `DELETE` | `/businesses/{businessId}/stores/{storeId}/classification-rules/{ruleId}` | `REVIEW` | 박상은 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 박상은 · Notion 상세 계약 이관본

## [TX-01] 거래 목록 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-NORM-001, FR-NORM-002, FR-NORM-009, FR-NORM-011 |
| 관련 이벤트 | 없음 |

계좌 · POS · 정산 · 사용자 입력이 공통 CashFlowEvent로 변환된 결과를 조회합니다. 분류하지 못한 거래는 임의 분류하지 않고 `UNKNOWN`으로 보존됩니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/transactions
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
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Query Parameter

`/api/v1/businesses/biz_01JAV8/stores/str_01JAV8/transactions?from=2026-08-01&to=2026-09-04&classification=UNCLASSIFIED&page=0&size=20`

| key | 설명 | 타입 | 기본값 | 필수 | 예시 |
| --- | --- | --- | --- | --- | --- |
| from / to | 조회 기간 (최대 24개월) | String | 최근 3개월 | X | `2026-08-01` |
| direction | 유입·유출. `IN` \| `OUT` | String(ENUM) | 전체 | X | `OUT` |
| category | 분류 (콤마 다중). `SALES` \| `MATERIAL_COST` \| `LABOR_COST` \| `FIXED_OPEX` \| `VARIABLE_OPEX` \| `FACILITY_EQUIPMENT` \| `FINANCE_COST` \| `TAX_ETC` \| `INTERNAL_TRANSFER` \| `OWNER_CONTRIBUTION` \| `OWNER_WITHDRAWAL` \| `UNKNOWN` | String(ENUM) | 전체 | X | `LABOR_COST` |
| status | 현금흐름 상태. `OBSERVED` \| `EXPECTED` \| `PLANNED` \| `SCENARIO` | String(ENUM) | 전체 | X | `OBSERVED` |
| classification | 분류 확정 상태. `UNCLASSIFIED` \| `NEEDS_REVIEW` \| `CONFIRMED` | String(ENUM) | 전체 | X | `UNCLASSIFIED` |
| excluded | 분석 제외 거래 포함 | boolean | false | X | false |
| keyword | 적요·상대방 검색 | String | - | X | `김○○` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| content | 거래 목록 | Array | O | `[{}]` |
| eventId | 이벤트 ID | String | O | `cfe_01JC1` |
| eventType | 이벤트 종류. `SALES` \| `SETTLEMENT` \| `EXPENSE` \| `TRANSFER` | String(ENUM) | O | `EXPENSE` |
| direction | 유입·유출. `IN` \| `OUT` | String(ENUM) | O | `OUT` |
| amount | 금액(원, 항상 양수) | number | O | 2500000 |
| status | 현금흐름 상태. `OBSERVED` \| `EXPECTED` \| `PLANNED` \| `SCENARIO` | String(ENUM) | O | `OBSERVED` |
| occurredAt | 실제 발생 시각 | String | X | `2026-09-05T09:12:00+09:00` |
| expectedAt | 예정일 (예정 건만) | String | X | `null` |
| category | 분류. TransactionCategory | String(ENUM) | O | `FIXED_OPEX` |
| counterparty | 거래 상대방 (마스킹 적용) | String | X | `김○○` |
| memo | 적요 | String | X | `이체` |
| sourceType | 출처. `BANK_ACCOUNT` \| `POS` \| `CARD_SETTLEMENT` \| `DELIVERY_SETTLEMENT` \| `USER_INPUT` | String(ENUM) | O | `BANK_ACCOUNT` |
| sourceId | 원본 식별자 | String | O | `txn_88213` |
| recurringPatternId | 연결된 반복 패턴 | String | X | `rp_01JC9` |
| confidence | 분류 신뢰도. 0.85 이상 자동 적용, 0.60~0.85 검토 필요, 0.60 미만 UNKNOWN. 0.0~1.0 | number | X | 0.91 |
| classificationSource | 분류 출처. 사용자 확정이 Rule·AI보다 우선. `USER_INPUT` \| `MERCHANT_RULE` \| `AI_INTERPRETED` \| `FINANCIAL_DATA` | String(ENUM) | O | `MERCHANT_RULE` |
| needsReview | 검토 필요 표시 | boolean | O | false |
| excluded | 분석 제외 여부 | boolean | O | false |
| twinVersion | 반영된 Twin 버전 | number | O | 18 |
| summary.totalIn | 기간 총 유입(원) | number | O | 18420000 |
| summary.totalOut | 기간 총 유출(원) | number | O | 15980000 |
| summary.unclassifiedCount | 미분류 건수 | number | O | 23 |

```json
{
  "content": [
    {
      "eventId": "cfe_01JC1",
      "eventType": "EXPENSE",
      "direction": "OUT",
      "amount": 2500000,
      "status": "OBSERVED",
      "occurredAt": "2026-09-05T09:12:00+09:00",
      "expectedAt": null,
      "category": "FIXED_OPEX",
      "counterparty": "김○○",
      "memo": "이체",
      "sourceType": "BANK_ACCOUNT",
      "sourceId": "txn_88213",
      "recurringPatternId": "rp_01JC9",
      "confidence": 0.91,
      "classificationSource": "MERCHANT_RULE",
      "needsReview": false,
      "excluded": false,
      "twinVersion": 18
    }
  ],
  "page": { "number": 0, "size": 20, "totalElements": 1842, "totalPages": 93 },
  "summary": { "totalIn": 18420000, "totalOut": 15980000, "unclassifiedCount": 23 }
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 400 | `INVALID_DATE_RANGE` · from > to, 기간 24개월 초과 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "INVALID_DATE_RANGE",
  "message": "조회 기간을 확인해 주세요.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /stores/{storeId}/transactions
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 데이터 3개월 미만이면 확정 표현을 쓰지 않고 신뢰 수준을 함께 내린다 | FR-TWIN-008 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  from > to, 기간 24개월 초과 → `400` `INVALID_DATE_RANGE`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가

---

> 상태: `REVIEW` · 담당자: 박상은 · Notion 상세 계약 이관본

## [TX-02] 거래 분류 변경·분석 제외

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-NORM-008, FR-NORM-010, FR-DATA-013 |
| 관련 이벤트 | 없음 |

잘못 분류된 거래를 수정하거나 개인 거래를 분석에서 제외합니다. 같은 거래처의 일치 거래에 함께 적용할 수 있고, 확정 분류는 재동기화 후에도 유지됩니다.

---

### 1. Request

```
PATCH /api/v1/businesses/{businessId}/stores/{storeId}/transactions/{transactionId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `transactionId` | 거래 ID | String | O | `cfe_01JC1M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| category | 변경할 분류. TransactionCategory | String(ENUM) | △ (category·excluded 중 최소 하나 필수) | `LABOR_COST` |
| excluded | 분석 제외 지정 | boolean | △ (category·excluded 중 최소 하나 필수) | false |
| excludeReason | 제외 사유. `PERSONAL` \| `INTERNAL_TRANSFER` \| `OTHER` | String(ENUM) | △ (`excluded=true`일 때 O) | `PERSONAL` |
| applyScope | 적용 범위. `THIS_ONLY` \| `SAME_MERCHANT` | String(ENUM) | O | `SAME_MERCHANT` |
| memo | 사용자 메모 | String | X | `직원 급여 확정` |

```json
{
  "category": "LABOR_COST",
  "excluded": false,
  "applyScope": "SAME_MERCHANT",
  "memo": "직원 급여 확정"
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
| transactionId | 거래 ID | String | O | `cfe_01JC1` |
| category | 변경된 분류. TransactionCategory | String(ENUM) | O | `LABOR_COST` |
| classificationSource | 분류 출처. `USER_INPUT` | String(ENUM) | O | `USER_INPUT` |
| excluded | 제외 여부. 제외해도 감사 이력은 보존 | boolean | O | false |
| appliedScope | 실제 적용 범위. `THIS_ONLY` \| `SAME_MERCHANT` | String(ENUM) | O | `SAME_MERCHANT` |
| affectedTransactionCount | 함께 변경된 거래 수 | number | O | 14 |
| createdRule.ruleId | 생성된 분류 규칙 ID | String | X | `rule_01JC7` |
| createdRule.counterpartyPattern | 규칙 적용 거래처 조건 | String | X | `박○○` |
| createdRule.revertible | 되돌리기 가능 여부 | boolean | X | true |
| memo | 저장된 사용자 메모 | String | X | `직원 급여 확정` |
| twinRebuildRequired | Twin 재생성 필요 여부 | boolean | O | true |

```json
{
  "transactionId": "cfe_01JC1",
  "category": "LABOR_COST",
  "classificationSource": "USER_INPUT",
  "excluded": false,
  "appliedScope": "SAME_MERCHANT",
  "affectedTransactionCount": 14,
  "createdRule": { "ruleId": "rule_01JC7", "counterpartyPattern": "박○○", "revertible": true },
  "memo": "직원 급여 확정",
  "twinRebuildRequired": true
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 변경 성공 |
| 400 | `VALIDATION_ERROR` · `excludeReason` 누락 |
| 404 | `TRANSACTION_NOT_FOUND` |
| 409 | `TRANSACTION_LOCKED` · 재계산 진행 중 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "`excludeReason` 누락",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
PATCH /stores/{storeId}/transactions/{transactionId}
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  변경 성공 → `200`
- [ ]  `excludeReason` 누락 → `400` `VALIDATION_ERROR`
- [ ]  거래를 찾을 수 없습니다. → `404` `TRANSACTION_NOT_FOUND`
- [ ]  재계산 진행 중 → `409` `TRANSACTION_LOCKED`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 박상은 · Notion 상세 계약 이관본

## [TX-03] 분류 규칙 목록 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-NORM-008 |
| 관련 이벤트 | 없음 |

사용자가 확정한 거래처별 분류 규칙 목록을 조회합니다. 재동기화 후에도 이 규칙이 유지됩니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/classification-rules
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
| content | 규칙 목록 | Array | O | `[{}]` |
| ruleId | 규칙 ID | String | O | `rule_01JC7` |
| counterpartyPattern | 적용 거래처 조건 | String | O | `박○○` |
| category | 확정 분류. TransactionCategory | String(ENUM) | O | `LABOR_COST` |
| appliedCount | 적용된 거래 수 | number | O | 14 |
| createdBy | 생성 주체. `USER_INPUT` \| `MERCHANT_RULE` | String(ENUM) | O | `USER_INPUT` |
| createdAt | 생성 시각 | String | O | `2026-09-05T10:45:00+09:00` |
| revertible | 되돌리기 가능 여부 | boolean | O | true |

```json
{
  "content": [
    {
      "ruleId": "rule_01JC7",
      "counterpartyPattern": "박○○",
      "category": "LABOR_COST",
      "appliedCount": 14,
      "createdBy": "USER_INPUT",
      "createdAt": "2026-09-05T10:45:00+09:00",
      "revertible": true
    }
  ],
  "page": { "number": 0, "size": 20, "totalElements": 7, "totalPages": 1 }
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |

---

---

### 4. 이후 흐름

```
GET /stores/{storeId}/classification-rules
→ 200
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

- [ ]  조회 성공 → `200`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

> 상태: `REVIEW` · 담당자: 박상은 · Notion 상세 계약 이관본

## [TX-04] 분류 규칙 되돌리기

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-NORM-010 |
| 관련 이벤트 | 없음 |

분류 규칙을 삭제하고 해당 거래를 재분류 대상으로 되돌립니다.

---

### 1. Request

```
DELETE /api/v1/businesses/{businessId}/stores/{storeId}/classification-rules/{ruleId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `ruleId` | 분류 규칙 ID | String | O | `rule_01JC7M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

---

### 2. Response — 204 No Content

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

본문 없음 (`204 No Content`)

---

### 3. Status

| status | response content |
| --- | --- |
| 204 | 삭제 성공 |
| 404 | `RULE_NOT_FOUND` |
| 409 | `RULE_NOT_REVERTIBLE` · 되돌릴 수 없는 규칙 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "RULE_NOT_FOUND",
  "message": "분류 규칙을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
DELETE /stores/{storeId}/classification-rules/{ruleId}
→ 204
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  삭제 성공 → `204`
- [ ]  분류 규칙을 찾을 수 없습니다. → `404` `RULE_NOT_FOUND`
- [ ]  되돌릴 수 없는 규칙 → `409` `RULE_NOT_REVERTIBLE`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
