# 사업장 API

> ID 접두사: `BIZ` · 등록 3건 · 기준 버전: v1.5

사업장 생성·조회·수정 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `BIZ-01` | 대표 사업장 생성 | `POST` | `/businesses` | `REVIEW` | 최주연 |
| `BIZ-02` | 사업장 조회 | `GET` | `/businesses/{businessId}` | `REVIEW` | 최주연 |
| `BIZ-03` | 사업장 정보 수정 | `PATCH` | `/businesses/{businessId}` | `REVIEW` | 최주연 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 최주연 · Notion 상세 계약 이관본

## [BIZ-01] 대표 사업장 생성

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Auth / Identity |
| 소유 스키마 | `core` |
| 요구사항 | FR-AUTH-004, FR-AUTH-005, FR-AUTH-006 |
| 관련 이벤트 | 없음 |

사업장명 · 업종 · 최소 유지 희망 잔액으로 대표 사업장을 생성합니다. MVP는 사용자당 1개만 허용합니다.

---

### 1. Request

```
POST /api/v1/businesses
```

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
| name | 사업장명 (1~50자) | String | O | `로컬카페 역삼점` |
| industry | 업종. `CAFE` \| `RESTAURANT` \| `BAKERY` \| `BAR` \| `OTHER` | String(ENUM) | O | `CAFE` |
| minimumReserveAmount | 최소 유지 희망 잔액(원, 0 이상) | number | O | 3000000 |
| openedOn | 개업일 | String | X | `2024-03-02` |

```json
{
  "name": "로컬카페 역삼점",
  "industry": "CAFE",
  "minimumReserveAmount": 3000000,
  "openedOn": "2024-03-02"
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
| businessId | 사업장 ID | String | O | `biz_01JAV8` |
| name | 사업장명 | String | O | `로컬카페 역삼점` |
| industry | 업종. `CAFE` \| `RESTAURANT` \| `BAKERY` \| `BAR` \| `OTHER` | String(ENUM) | O | `CAFE` |
| minimumReserveAmount | 최소 유지 희망 잔액(원) | number | O | 3000000 |
| openedOn | 개업일 | String | X | `2024-03-02` |
| twinVersion | 최신 Twin 버전. 미생성이면 null | number | X | `null` |
| createdAt | 생성 시각 | String | O | `2026-09-05T10:23:11+09:00` |

```json
{
  "businessId": "biz_01JAV8",
  "name": "로컬카페 역삼점",
  "industry": "CAFE",
  "minimumReserveAmount": 3000000,
  "openedOn": "2024-03-02",
  "twinVersion": null,
  "createdAt": "2026-09-05T10:23:11+09:00"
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
| 201 | 생성 성공 · `Location: /api/v1/businesses/biz_01JAV8` |
| 400 | `VALIDATION_ERROR` · 필수값 누락 시 저장하지 않고 `details`에 누락 항목 표시 |
| 409 | `BUSINESS_ALREADY_EXISTS` · 이미 대표 사업장 보유 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "필수값 누락 시 저장하지 않고 `details`에 누락 항목 표시",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST /businesses
→ 201

POST /stores
→ [STORE-01] 매장 등록
```

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, 공통규약 §27 |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| 동일 `Idempotency-Key` 재요청은 새 자원을 만들지 않는다 | 공통규약 §50 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 7. 검증 항목

- [ ]  생성 성공 · `Location: /api/v1/businesses/biz_01JAV8` → `201`
- [ ]  필수값 누락 시 저장하지 않고 `details`에 누락 항목 표시 → `400` `VALIDATION_ERROR`
- [ ]  이미 대표 사업장 보유 → `409` `BUSINESS_ALREADY_EXISTS`
- [ ]  `Location` 헤더가 있는가
- [ ]  동일 `Idempotency-Key` 재요청 → 자원이 1개
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가

---

> 상태: `REVIEW` · 담당자: 최주연 · Notion 상세 계약 이관본

## [BIZ-02] 사업장 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Auth / Identity |
| 소유 스키마 | `core` |
| 요구사항 | FR-AUTH-004 |
| 관련 이벤트 | 없음 |

사업장 기본 정보를 조회합니다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}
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
| businessId | 사업장 ID | String | O | `biz_01JAV8` |
| name | 사업장명 | String | O | `로컬카페 역삼점` |
| industry | 업종. `CAFE` \| `RESTAURANT` \| `BAKERY` \| `BAR` \| `OTHER` | String(ENUM) | O | `CAFE` |
| minimumReserveAmount | 최소 유지 희망 잔액(원) | number | O | 3000000 |
| openedOn | 개업일 | String | X | `2024-03-02` |
| twinVersion | 최신 Twin 버전. 미생성이면 null | number | X | `18` |
| createdAt | 생성 시각 | String | O | `2026-09-05T10:23:11+09:00` |

```json
{
  "businessId": "biz_01JAV8",
  "name": "로컬카페 역삼점",
  "industry": "CAFE",
  "minimumReserveAmount": 3000000,
  "openedOn": "2024-03-02",
  "twinVersion": 18,
  "createdAt": "2026-09-05T10:23:11+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 조회 성공 |
| 404 | `BUSINESS_NOT_FOUND` · 없거나 타 사업장 (존재 노출 방지) |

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
GET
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
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  조회 성공 → `200`
- [ ]  없거나 타 사업장 (존재 노출 방지) → `404` `BUSINESS_NOT_FOUND`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가

---

> 상태: `REVIEW` · 담당자: 최주연 · Notion 상세 계약 이관본

## [BIZ-03] 사업장 정보 수정

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Auth / Identity |
| 소유 스키마 | `core` |
| 요구사항 | FR-AUTH-006 |
| 관련 이벤트 | 없음 |

사업장명 · 업종 · 최소 유지 희망 잔액을 변경합니다. 변경값은 과거 결과를 바꾸지 않고 이후 실행되는 Simulation과 재평가부터 반영됩니다.

---

### 1. Request

```
PATCH /api/v1/businesses/{businessId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `If-Match` | 낙관적 락. 조회 응답의 `ETag` 값 | String | O | `"7"` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| name | 사업장명 | String | △ (셋 중 최소 하나 필수) | `로컬카페 역삼점` |
| industry | 업종. `CAFE` \| `RESTAURANT` \| `BAKERY` \| `BAR` \| `OTHER` | String(ENUM) | △ (셋 중 최소 하나 필수) | `CAFE` |
| minimumReserveAmount | 최소 유지 희망 잔액(원) | number | △ (셋 중 최소 하나 필수) | 4000000 |

```json
{ "minimumReserveAmount": 4000000 }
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
| businessId | 사업장 ID | String | O | `biz_01JAV8` |
| name | 사업장명 | String | O | `로컬카페 역삼점` |
| industry | 업종 | String(ENUM) | O | `CAFE` |
| minimumReserveAmount | 변경된 최소 유지 잔액(원) | number | O | 4000000 |
| appliedFrom | 반영 시점. `NEXT_SIMULATION` | String(ENUM) | O | `NEXT_SIMULATION` |
| updatedAt | 수정 시각 | String | O | `2026-09-05T11:02:00+09:00` |

```json
{
  "businessId": "biz_01JAV8",
  "name": "로컬카페 역삼점",
  "industry": "CAFE",
  "minimumReserveAmount": 4000000,
  "appliedFrom": "NEXT_SIMULATION",
  "updatedAt": "2026-09-05T11:02:00+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 수정 성공 |
| 400 | `VALIDATION_ERROR` · 금액이 0 미만, 또는 변경 필드를 하나도 보내지 않음 |
| 404 | `BUSINESS_NOT_FOUND` |
| 409 | `VERSION_CONFLICT` · `If-Match` 불일치 |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "금액이 0 미만, 또는 변경 필드를 하나도 보내지 않음",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
PATCH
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
| `If-Match` 불일치는 `409 VERSION_CONFLICT`. 조용히 덮어쓰지 않는다 | 공통규약 §18 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  수정 성공 → `200`
- [ ]  금액이 0 미만, 또는 변경 필드를 하나도 보내지 않음 → `400` `VALIDATION_ERROR`
- [ ]  사업장을 찾을 수 없습니다. → `404` `BUSINESS_NOT_FOUND`
- [ ]  `If-Match` 불일치 → `409` `VERSION_CONFLICT`
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가
- [ ]  금액이 Integer인가, 시각에 offset이 있는가
