# 정산·대사 API

> ID 접두사: `SET` · 등록 4건 · 기준 버전: v1.5

정산과 실제 입금 대사 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `SET-01` | 정산 현황 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/settlements` | `REVIEW` | 김민서 |
| `SET-02` | 대사 결과 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/reconciliations` | `REVIEW` | 김민서 |
| `SET-03` | 대사 수동 연결 (Stretch) | `POST` | `/businesses/{businessId}/stores/{storeId}/reconciliations` | `REVIEW` | 김민서 |
| `SET-04` | 대사 연결 해제 (Stretch) | `DELETE` | `/businesses/{businessId}/stores/{storeId}/reconciliations/{reconciliationId}` | `REVIEW` | 김민서 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [SET-01] 정산 현황 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-REC-001 ~ 004, BR-001, BR-002, FR-REC-002, FR-REC-004, FR-REC-006 |
| 관련 이벤트 | 없음 |

매출액 · 정산 예정액 · 정산 차이 · 정산 시차를 한 흐름에서 확인합니다. POS 매출은 실제 현금 유입으로 합산하지 않습니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/settlements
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

`/api/v1/businesses/biz_01JAV8/stores/str_01JAV8/settlements?from=2026-08-01&to=2026-08-31&platform=SHINHAN_CARD`

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| from / to | 조회 기간 | String | X | `2026-08-01` |
| platform | 플랫폼 필터. `SHINHAN_CARD` \| `BAEMIN` \| `COUPANG_EATS` | String | X | `SHINHAN_CARD` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| content | 정산 목록 | Array | O | `[{}]` |
| settlementId | 정산 건 ID | String | O | `stl_01JE1` |
| platform | 플랫폼 | String | O | `SHINHAN_CARD` |
| salesDate | 매출 발생일 | String | O | `2026-09-01` |
| grossSalesAmount | 총매출(원) | number | O | 1500000 |
| feeAmount | 수수료(원) | number | O | 33000 |
| deductionAmount | 공제액(원) | number | O | 0 |
| expectedSettlementAmount | 정산 예정액 = 매출 - 수수료 - 공제 | number | O | 1467000 |
| expectedSettlementDate | 정산 예정일 | String | O | `2026-09-03` |
| actualDepositAmount | 실제 입금액(원) | number | X | 1320000 |
| actualDepositDate | 실제 입금일 | String | X | `2026-09-04` |
| settlementDiffAmount | 정산 차이 = 실제 - 예정 | number | X | -147000 |
| settlementLagDays | 정산 시차(일) | number | X | 1 |
| reconciliationStatus | 대사 상태. `MATCHED` \| `UNMATCHED` \| `PARTIAL` | String(ENUM) | O | `MATCHED` |
| cashFlowStatus | 현금흐름 상태. 실제 입금 확인 시 OBSERVED가 잔액 기준. `EXPECTED` \| `OBSERVED` | String(ENUM) | O | `OBSERVED` |
| summary.expectedTotal | 기간 정산 예정 합계(원) | number | O | 42350000 |
| summary.depositedTotal | 기간 실제 입금 합계(원) | number | O | 40100000 |
| summary.unmatchedCount | 미대사 건수 | number | O | 3 |
| summary.averageLagDays | 평균 정산 시차(일) | number | O | 2.4 |

```json
{
  "content": [
    {
      "settlementId": "stl_01JE1",
      "platform": "SHINHAN_CARD",
      "salesDate": "2026-09-01",
      "grossSalesAmount": 1500000,
      "feeAmount": 33000,
      "deductionAmount": 0,
      "expectedSettlementAmount": 1467000,
      "expectedSettlementDate": "2026-09-03",
      "actualDepositAmount": 1320000,
      "actualDepositDate": "2026-09-04",
      "settlementDiffAmount": -147000,
      "settlementLagDays": 1,
      "reconciliationStatus": "MATCHED",
      "cashFlowStatus": "OBSERVED"
    }
  ],
  "page": { "number": 0, "size": 20, "totalElements": 62, "totalPages": 4 },
  "summary": { "expectedTotal": 42350000, "depositedTotal": 40100000, "unmatchedCount": 3, "averageLagDays": 2.4 }
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 400 | `INVALID_DATE_RANGE` |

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
GET /stores/{storeId}/settlements
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  조회 기간을 확인해 주세요. → `400` `INVALID_DATE_RANGE`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [SET-02] 대사 결과 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-REC-003, FR-REC-005, FR-REC-007 |
| 관련 이벤트 | 없음 |

정산 예정 건과 실제 입금 후보의 연결 상태를 조회합니다. 매칭되지 않은 건은 자동으로 일치 처리하지 않고 미대사로 표시합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/reconciliations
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

`/api/v1/businesses/biz_01JAV8/stores/str_01JAV8/reconciliations?status=UNMATCHED`

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| status | 대사 상태 필터. `MATCHED` \| `UNMATCHED` | String(ENUM) | X | `UNMATCHED` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| content | 대사 목록 | Array | O | `[{}]` |
| reconciliationId | 대사 ID. 미대사면 null | String | X | `null` |
| status | 대사 상태. `MATCHED` \| `UNMATCHED` | String(ENUM) | O | `UNMATCHED` |
| side | 미대사 방향. `EXPECTED` \| `DEPOSIT` | String(ENUM) | O | `EXPECTED` |
| eventId | 대상 이벤트 ID | String | O | `cfe_01JE7` |
| platform | 플랫폼 | String | X | `BAEMIN` |
| amount | 금액(원) | number | O | 842000 |
| expectedAt | 정산 예정일 | String | X | `2026-09-03` |
| candidateMatches | 연결 후보 목록 | Array | O | `[{}]` |
| candidateMatches[].eventId | 후보 이벤트 ID | String | O | `cfe_01JE9` |
| candidateMatches[].amount | 후보 금액(원) | number | O | 842000 |
| candidateMatches[].occurredAt | 후보 발생 시각 | String | O | `2026-09-05T14:02:00+09:00` |
| candidateMatches[].score | 일치 점수. 0.0~1.0 | number | O | 0.92 |
| candidateMatches[].lagDays | 시차(일). 2~3일은 허용 범위 | number | O | 2 |

```json
{
  "content": [
    {
      "reconciliationId": null,
      "status": "UNMATCHED",
      "side": "EXPECTED",
      "eventId": "cfe_01JE7",
      "platform": "BAEMIN",
      "amount": 842000,
      "expectedAt": "2026-09-03",
      "candidateMatches": [
        { "eventId": "cfe_01JE9", "amount": 842000, "occurredAt": "2026-09-05T14:02:00+09:00", "score": 0.92, "lagDays": 2 }
      ]
    }
  ],
  "page": { "number": 0, "size": 20, "totalElements": 3, "totalPages": 1 }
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
GET /stores/{storeId}/reconciliations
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
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [SET-03] 대사 수동 연결 (Stretch)

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-REC-008 (Stretch) |
| 관련 이벤트 | 없음 |

자동 매칭되지 않은 정산 예정 건과 실제 입금 건을 사용자가 직접 연결합니다. 연결 후 새 Twin 버전으로 재계산할 수 있습니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/reconciliations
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
| expectedEventId | 정산 예정 이벤트 ID | String | O | `cfe_01JE7` |
| depositEventId | 실제 입금 이벤트 ID | String | O | `cfe_01JE9` |
| reason | 허용 오차 초과 시 연결 사유 | String | △ (허용 오차 초과 시 O) | `배달 정산 분할 입금` |

```json
{
	"expectedEventId": "cfe_01JE7",
	"depositEventId": "cfe_01JE9"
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
| reconciliationId | 생성된 대사 ID | String | O | `rcn_01JE9` |
| status | 대사 상태. `MATCHED` | String(ENUM) | O | `MATCHED` |
| diffAmount | 금액 차이(원) | number | O | 0 |
| lagDays | 시차(일) | number | O | 2 |
| twinRebuildRequired | Twin 재생성 필요 여부 | boolean | O | true |

```json
{
  "reconciliationId": "rcn_01JE9",
  "status": "MATCHED",
  "diffAmount": 0,
  "lagDays": 2,
  "twinRebuildRequired": true
}
```

---

### 3. Response — 200 OK (중복 요청)

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 ([API 공통 규약](../common.md#9-비동기-처리-202--job-폴링)).

Body 구조는 `201 Created`과 같다. 상태 값만 조회 시점의 실제 상태다.

---

### 4. Status

| status | response content |
| --- | --- |
| 201 | 연결 성공 |
| 404 | `EVENT_NOT_FOUND` |
| 409 | `ALREADY_RECONCILED` |
| 422 | `RECONCILIATION_AMOUNT_MISMATCH` · 허용 오차 초과 (사유 필수) |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "EVENT_NOT_FOUND",
  "message": "거래를 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /stores/{storeId}/reconciliations
→ 201
```

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | [API 공통 규약](../common.md#9-비동기-처리-202--job-폴링) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 7. 검증 항목

- [ ]  연결 성공 → `201`
- [ ]  거래를 찾을 수 없습니다. → `404` `EVENT_NOT_FOUND`
- [ ]  이미 연결된 정산 건입니다. → `409` `ALREADY_RECONCILED`
- [ ]  허용 오차 초과 (사유 필수) → `422` `RECONCILIATION_AMOUNT_MISMATCH`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [SET-04] 대사 연결 해제 (Stretch)

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-REC-008 (Stretch) |
| 관련 이벤트 | 없음 |

잘못 연결된 대사를 해제합니다.

---

### 1. Request

```
DELETE /api/v1/businesses/{businessId}/stores/{storeId}/reconciliations/{reconciliationId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `reconciliationId` | 대사 ID | String | O | `rcn_01JE9M7XKPZ9WY2RTBCDEF` |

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
| 204 | 해제 성공 |
| 404 | `RECONCILIATION_NOT_FOUND` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "RECONCILIATION_NOT_FOUND",
  "message": "대사 내역을 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
DELETE /stores/{storeId}/reconciliations/{reconciliationId}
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

- [ ]  해제 성공 → `204`
- [ ]  대사 내역을 찾을 수 없습니다. → `404` `RECONCILIATION_NOT_FOUND`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
