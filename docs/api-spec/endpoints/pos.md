# POS 연결 API

> ID 접두사: `POS` · 등록 4건 · 기준 버전: v1.5

Toss POS 연결과 Webhook 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `POS-01` | POS 링크 코드 발급 | `POST` | `/businesses/{businessId}/stores/{storeId}/pos-link-sessions` | `REVIEW` | 김민서 |
| `POS-02` | POS 링크 세션 상태 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/pos-link-sessions/{sessionId}` | `REVIEW` | 김민서 |
| `POS-03` | POS 링크 세션 취소 | `POST` | `/businesses/{businessId}/stores/{storeId}/pos-link-sessions/{sessionId}/cancel` | `REVIEW` | 김민서 |
| `POS-04` | Toss 설치 Webhook 수신 | `POST` | `/webhooks/toss/app-installation` | `REVIEW` | 고대영 |

## 상세 명세

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [POS-01] POS 링크 코드 발급

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-005, FR-DATA-015 |
| 관련 이벤트 | 없음 |
| 상태 | ⚠️ **구현 전 스키마·인프라 작업 필요** |

Toss Place 연결용 링크 코드를 발급한다. 사장님이 이 코드를 **POS 단말에 직접 입력**한다.

> **`DS-02`로 처리할 수 없는 이유.**`DS-02`(데이터 소스 연결)는 인증하고 끝나는 동기 흐름이다. Toss Place는 다르다.
>
>
> ```
> ① 우리가 link_code 발급          "A7K2M9"
> ② 사장님이 POS 단말에 입력        ← 우리 서버 밖에서 일어남
> ③ Toss가 설치 Webhook 전송        app.installation.created.v1
> ④ merchantId로 매칭 → 연결 완료
> ```
>
> ②가 우리 서버 밖이라 응답을 기다릴 수 없다. 세션을 만들어 두고 **폴링해야** 한다.
> `DS-02` 하나로는 `WAITING` 상태를 표현할 방법이 없다.
>

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/pos-link-sessions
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

---

### 2. Response — 201 Created

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `Location` | 생성된 리소스 조회 URL | `/api/v1/businesses/biz_01JAV8.../...` |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

**201 Created**

**Header**

| key | 설명 | 예시 |
| --- | --- | --- |
| `Location` | 세션 상태 조회 URL | `/api/v1/businesses/biz_01JAV8.../stores/str_01JAV8.../pos-link-sessions/pls_01JT7...` |

**Body**

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `sessionId` | 링크 세션 ID | String | O | `pls_01JT7K3M2Q8XZWY2RTBCDEF` |
| `storeId` | 대상 매장 | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `linkCode` | **사장님이 POS 단말에 입력할 코드.** 대문자+숫자 6자 | String | O | `A7K2M9` |
| `status` | 세션 상태. 발급 직후 항상 `WAITING` | String(ENUM) | O | `WAITING` |
| `expiresAt` | 코드 만료 시각 (발급 후 10분) | String | O | `2026-09-05T10:33:11+09:00` |
| `pollIntervalSeconds` | 권장 폴링 주기 | number | O | `3` |
| `createdAt` | 발급 시각 | String | O | `2026-09-05T10:23:11+09:00` |

```json
{
  "sessionId": "pls_01JT7K3M2Q8XZWY2RTBCDEF",
  "storeId": "str_01JAV8Q3M7XKPZ9WY2RTBCDEG",
  "linkCode": "A7K2M9",
  "status": "WAITING",
  "expiresAt": "2026-09-05T10:33:11+09:00",
  "pollIntervalSeconds": 3,
  "createdAt": "2026-09-05T10:23:11+09:00"
}
```

> `linkCode`에서 혼동되는 문자(`0`/`O`, `1`/`I`)를 제외한다. 사장님이 POS 단말 키패드로 직접 입력하기 때문이다.
>
>
> `pollIntervalSeconds`를 서버가 내리는 이유: 폴링 주기를 클라이언트가 정하면 부하 조절을 서버가 못 한다. 규약 §11의 일반 Job 폴링(2초)보다 길게 잡았다 — 사람이 단말에 입력하는 시간이 필요하다.
>

---

### 3. Response — 200 OK (중복 요청)

동일 `Idempotency-Key`로 다시 요청하면 **새 자원을 만들지 않고 기존 것을 반환**한다 (공통규약 §50).

Body 구조는 `201 Created`과 같다. 상태 값만 조회 시점의 실제 상태다.

---

### 4. Status

| 코드 | 상황 | code |
| --- | --- | --- |
| `201` | 발급 성공 | — |
| `200` | 동일 `Idempotency-Key` 재요청. 기존 세션 반환 | — |
| `404` | 매장이 없거나 타 사업장 매장 | `RESOURCE_NOT_FOUND` |
| `409` | 이 매장에 `WAITING` 세션이 이미 있음 | `POS_LINK_SESSION_ALREADY_ACTIVE` |
| `409` | 이 매장에 이미 POS가 연결됨 | `POS_MERCHANT_ALREADY_LINKED` |
| `422` | 폐업(`CLOSED`) 매장 | `STORE_STATUS_INVALID_TRANSITION` |

#### **에러 응답 예시**

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 409,
  "code": "POS_LINK_SESSION_ALREADY_ACTIVE",
  "message": "이미 발급된 연결 코드가 있습니다.",
  "details": [
    { "field": "sessionId", "reason": "진행 중 세션", "value": "pls_01JT7K3M2Q8XZWY2RTBCDEF" },
    { "field": "expiresAt", "reason": "만료 예정", "value": "2026-09-05T10:33:11+09:00" }
  ],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

> `409`의 `details`에 기존 `sessionId`를 넣는 이유: 화면이 "이미 발급된 코드가 있습니다 → 그 코드 보기 / 취소하고 새로 발급"을 제시하려면 기존 세션을 가리킬 수 있어야 한다.
>

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "RESOURCE_NOT_FOUND",
  "message": "매장이 없거나 타 사업장 매장 |",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 5. 이후 흐름

```
POST .../pos-link-sessions
→ 201 { sessionId, linkCode: "A7K2M9", expiresAt }

     사장님이 POS 단말에 A7K2M9 입력    ← 우리 서버 밖

GET .../pos-link-sessions/{sessionId}          [POS-02]
→ 200 { status: "WAITING" }
← 3초 간격

     Toss → POST /webhooks/toss/app-installation   [POS-04]

GET .../pos-link-sessions/{sessionId}          [POS-02]
→ 200 { status: "COMPLETED", dataSourceId }

POST .../stores/{storeId}/twins                [TWIN-01]
```

---

### 6. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| `linkCode`는 사업장이 아니라 **전역 유일**해야 한다. Webhook에 `businessId`가 없다 | POS-04는 코드로만 세션을 찾는다 |
| 혼동 문자(`0O1I`)를 제외한 문자셋을 쓴다 | 단말 수기 입력 |
| 코드 생성은 CSPRNG를 쓴다. 순차·시간 기반 금지 | 추측으로 타 매장 세션을 가로챌 수 있음 |
| `expires_at`을 발급 시점에 확정 저장한다 | 조회 시점 계산이면 서버 시각 변경에 취약 |
| 만료 판정은 **조회 시점**에 한다 (§6.3 참조) | 배치 없이도 정확한 상태를 준다 |

---

### 7. ⚠️ 구현 전 필요한 것

**1. 만료 처리 주체 — 결정 필요**

`expires_at`은 있는데 **누가 `EXPIRED`로 바꾸는지** 정해져 있지 않다.

| 안 | 내용 | 영향 |
| --- | --- | --- |
| **A** | 조회 시점(POS-02)에 `expires_at < now()`면 `EXPIRED`로 갱신 후 반환 | 배치 불필요. 조회가 없으면 DB는 `WAITING`으로 남음 |
| B | 스케줄러가 1분마다 일괄 갱신 | 배치 추가. DB 상태가 항상 정확 |

**A를 권장한다.** 세션은 사용자가 화면을 보며 폴링하는 동안만 의미가 있다. 아무도 안 보는 세션의 DB 상태가 `WAITING`으로 남아도 문제가 없고, `POS-01`의 중복 검사는 `status = 'WAITING' AND expires_at > now()`로 걸면 된다.

---

### 8. 검증 항목

- [ ]  발급 → `status = WAITING`, `linkCode` 6자, 혼동 문자 없음
- [ ]  같은 매장에 재발급 → `409 POS_LINK_SESSION_ALREADY_ACTIVE`
- [ ]  만료된 세션이 있는 매장에 재발급 → `201` (기존 세션은 `EXPIRED`)
- [ ]  동일 `Idempotency-Key` 재요청 → `200`, 세션 1개, `linkCode` 동일
- [ ]  타 사업장 `storeId` → `404`
- [ ]  `Location` 헤더에 세션 조회 URL이 있는가
- [ ]  발급 100회 → `linkCode` 중복 없음

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [POS-02] POS 링크 세션 상태 조회

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-005, FR-DATA-014 |
| 관련 이벤트 | 없음 |

링크 세션 상태를 조회한다. 화면이 **3초 간격으로 폴링**해 `WAITING → COMPLETED` 전환을 감지한다.

---

### 1. Request

```
GET /api/v1/businesses/{businessId}/stores/{storeId}/pos-link-sessions/{sessionId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `sessionId` | POS 링크 세션 ID | String | O | `pls_01JT7K3M2Q8XZWY2RTB` |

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
| `Retry-After` | 다음 폴링까지 권장 초. `WAITING`일 때만 | `3` |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

**200 OK**

**Header**

| key | 설명 | 예시 |
| --- | --- | --- |
| `Retry-After` | 다음 폴링까지 권장 초. `WAITING`일 때만 | `3` |

**Body**

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `sessionId` | 링크 세션 ID | String | O | `pls_01JT7K3M2Q8XZWY2RTBCDEF` |
| `storeId` | 대상 매장 | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `linkCode` | 발급된 코드. `COMPLETED` 이후에는 `null` | String | X | `A7K2M9` |
| `status` | `WAITING` / `MATCHED` / `COMPLETED` / `EXPIRED` / `CANCELLED` | String(ENUM) | O | `COMPLETED` |
| `expiresAt` | 코드 만료 시각 | String | O | `2026-09-05T10:33:11+09:00` |
| `matchedMerchantId` | Webhook으로 받은 Toss merchantId. 매칭 전에는 `null` | String | X | `toss_mch_88213` |
| `dataSourceId` | 생성된 데이터 소스 ID. `COMPLETED`일 때만 | String | X | `ds_01JB2M7XKPZ9WY2RTBCDEF` |
| `failureReason` | 실패 사유. `CANCELLED`일 때만 | String | X | `다른 매장에 이미 연결된 merchantId입니다.` |
| `completedAt` | 연결 완료 시각 | String | X | `2026-09-05T10:26:40+09:00` |

**대기 중**

```json
{
  "sessionId": "pls_01JT7K3M2Q8XZWY2RTBCDEF",
  "storeId": "str_01JAV8Q3M7XKPZ9WY2RTBCDEG",
  "linkCode": "A7K2M9",
  "status": "WAITING",
  "expiresAt": "2026-09-05T10:33:11+09:00",
  "matchedMerchantId": null,
  "dataSourceId": null,
  "failureReason": null,
  "completedAt": null
}
```

**연결 완료**

```json
{
  "sessionId": "pls_01JT7K3M2Q8XZWY2RTBCDEF",
  "storeId": "str_01JAV8Q3M7XKPZ9WY2RTBCDEG",
  "linkCode": null,
  "status": "COMPLETED",
  "expiresAt": "2026-09-05T10:33:11+09:00",
  "matchedMerchantId": "toss_mch_88213",
  "dataSourceId": "ds_01JB2M7XKPZ9WY2RTBCDEF",
  "failureReason": null,
  "completedAt": "2026-09-05T10:26:40+09:00"
}
```

**실패 (이미 연결된 merchantId)**

```json
{
  "sessionId": "pls_01JT7K3M2Q8XZWY2RTBCDEF",
  "storeId": "str_01JAV8Q3M7XKPZ9WY2RTBCDEG",
  "linkCode": null,
  "status": "CANCELLED",
  "expiresAt": "2026-09-05T10:33:11+09:00",
  "matchedMerchantId": "toss_mch_88213",
  "dataSourceId": null,
  "failureReason": "다른 매장에 이미 연결된 merchantId입니다.",
  "completedAt": null
}
```

> **실패를 `4xx`로 주지 않는다.** 조회 자체는 성공했고 세션이 실패 상태인 것뿐이다. 규약 §9의 "해 없음은 `200`" 원칙과 같다. 화면은 `status`로 분기한다.
>
>
> `COMPLETED` 이후 `linkCode`를 `null`로 지우는 이유: 이미 쓰인 코드가 화면에 남아 있으면 사장님이 다시 입력한다.
>

---

### 3. Status

| 코드 | 상황 | code |
| --- | --- | --- |
| `200` | 조회 성공 (실패 상태 포함) | — |
| `404` | 세션이 없거나 타 매장 세션 | `RESOURCE_NOT_FOUND` |

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "RESOURCE_NOT_FOUND",
  "message": "세션이 없거나 타 매장 세션 |",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
GET /stores/{storeId}/pos-link-sessions/{sessionId}
→ 200

POST /sync-jobs
→ [SYNC-01] 동기화 실행
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 조회 시점에 `expires_at < now() AND status = 'WAITING'`이면 `EXPIRED`로 갱신 후 반환 | POS-01 §6.3 A안 |
| `WAITING`일 때만 `Retry-After`를 준다. 종료 상태에서 주면 클라이언트가 계속 폰다 | 규약 §5 |
| `matchedMerchantId`는 마스킹하지 않는다. 내부 식별자이고 계좌번호가 아니다 | NFR-006 대상 아님 |

---

### 6. 검증 항목

- [ ]  `WAITING` 조회 → `Retry-After: 3` 헤더
- [ ]  `COMPLETED` 조회 → `Retry-After` 없음, `linkCode: null`
- [ ]  만료 시각 경과 후 조회 → `EXPIRED`로 갱신되어 반환
- [ ]  타 매장 `sessionId` → `404`
- [ ]  `CANCELLED` 조회 → `200`, `failureReason` 존재

---

> 상태: `REVIEW` · 담당자: 김민서 · Notion 상세 계약 이관본

## [POS-03] POS 링크 세션 취소

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-016 |
| 관련 이벤트 | 없음 |

사장님이 연결을 중단한다. 코드를 즉시 무효화해 재발급할 수 있게 한다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/pos-link-sessions/{sessionId}/cancel
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `sessionId` | POS 링크 세션 ID | String | O | `pls_01JT7K3M2Q8XZWY2RTB` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

**200 OK**

**Body**

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `sessionId` | 링크 세션 ID | String | O | `pls_01JT7K3M2Q8XZWY2RTBCDEF` |
| `status` | 항상 `CANCELLED` | String(ENUM) | O | `CANCELLED` |
| `failureReason` | 취소 사유. 사용자 취소는 고정 문구 | String | O | `사용자가 연결을 중단했습니다.` |
| `cancelledAt` | 취소 시각 | String | O | `2026-09-05T10:28:00+09:00` |

```json
{
  "sessionId": "pls_01JT7K3M2Q8XZWY2RTBCDEF",
  "status": "CANCELLED",
  "failureReason": "사용자가 연결을 중단했습니다.",
  "cancelledAt": "2026-09-05T10:28:00+09:00"
}
```

---

### 3. Status

| 코드 | 상황 | code |
| --- | --- | --- |
| `200` | 취소 성공 | — |
| `200` | 이미 `CANCELLED`. 멱등 처리 | — |
| `404` | 세션이 없거나 타 매장 세션 | `RESOURCE_NOT_FOUND` |
| `409` | 이미 `COMPLETED`라 취소 불가 | `POS_LINK_SESSION_ALREADY_COMPLETED` |
| `410` | 이미 만료됨 | `POS_LINK_SESSION_EXPIRED` |

> 이미 `CANCELLED`인 세션에 재요청하면 `409`가 아니라 `200`이다. 취소는 멱등해야 한다 — 사용자가 취소 버튼을 두 번 눌렀다고 에러를 보여줄 이유가 없다.
>

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "RESOURCE_NOT_FOUND",
  "message": "세션이 없거나 타 매장 세션 |",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
POST /stores/{storeId}/pos-link-sessions/{sessionId}/cancel
→ 200
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | 공통규약 §25 |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | 공통규약 §2 |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | 공통규약 §13 |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | 공통규약 §75, §79 |

---

### 6. 검증 항목

- [ ]  `WAITING` 세션 취소 → `200`, `CANCELLED`
- [ ]  취소된 세션 재취소 → `200` (`409` 아님)
- [ ]  `COMPLETED` 세션 취소 → `409`
- [ ]  취소 후 `POS-01` 재발급 → `201` 성공
- [ ]  취소와 Webhook 동시 요청 → 한쪽만 반영, 데이터 정합성 유지

---

> 상태: `REVIEW` · 담당자: 고대영 · Notion 상세 계약 이관본

## [POS-04] Toss 설치 Webhook 수신

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Financial |
| 소유 스키마 | `financial` |
| 요구사항 | FR-DATA-005, FR-DATA-011, NFR-003 |
| 관련 이벤트 | 매칭 성공 시 `POS_LINK_COMPLETED` 발행 (⚠️ 신규 등록 필요) |
| 상태 | ⚠️ **구현 전 스키마·인프라 작업 필요** |

Toss가 POS 앱 설치를 알리는 Webhook을 수신해 `linkCode`와 매칭한다.

> **우리 서비스에서 유일하게 밖에서 들어오는 엔드포인트다.**
>
>
>
> |  | 일반 API | POS-04 |
> | --- | --- | --- |
> | 인증 | `Bearer` 토큰 | **서명 검증** (Toss 시크릿) |
> | 호출자 | 우리 프론트 | **Toss 서버** |
> | 경로 | `/businesses/{bizId}/...` | `businessId` 없음 |
> | 권한 | Ownership 검증 | **불가능.** payload로 대상 판단 |

---

### 1. Request

```
POST /api/v1/webhooks/toss/app-installation
```

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Toss-Signature` | HMAC-SHA256 서명 | String | O | `t=1757035391,v1=5257a869e7...` |
| `Toss-Event-Id` | 이벤트 고유 ID. 멱등 키 | String | O | `evt_01JT8K3M2Q8XZWY2RTB` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |

> `Authorization` 헤더가 없다. Bearer 토큰으로 검증할 수 없는 외부 호출이다.
>

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `eventId` | 이벤트 ID. 헤더 값과 일치해야 함 | String | O | `evt_01JT8K3M2Q8XZWY2RTBCDEF` |
| `eventType` | 이벤트 유형. `app.installation.created.v1`만 처리 | String | O | `app.installation.created.v1` |
| `occurredAt` | 발생 시각 | String | O | `2026-09-05T10:26:38+09:00` |
| `data.merchantId` | Toss 상점 ID | String | O | `toss_mch_88213` |
| `data.linkCode` | 사장님이 단말에 입력한 코드 | String | O | `A7K2M9` |
| `data.storeName` | Toss에 등록된 상호명. 대조용 | String | X | `로컬카페 강남점` |

```json
{
  "eventId": "evt_01JT8K3M2Q8XZWY2RTBCDEF",
  "eventType": "app.installation.created.v1",
  "occurredAt": "2026-09-05T10:26:38+09:00",
  "data": {
    "merchantId": "toss_mch_88213",
    "linkCode": "A7K2M9",
    "storeName": "로컬카페 강남점"
  }
}
```

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

**200 OK**

**어떤 결과든 `200`을 반환한다.** 매칭 실패도, 중복 전송도, 만료된 코드도 `200`이다.

**Body**

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `received` | 수신 확인. 항상 `true` | boolean | O | `true` |
| `eventId` | 처리한 이벤트 ID | String | O | `evt_01JT8K3M2Q8XZWY2RTBCDEF` |
| `result` | 처리 결과. `MATCHED` / `DUPLICATE` / `NO_SESSION` / `EXPIRED` / `MERCHANT_CONFLICT` / `IGNORED` | String(ENUM) | O | `MATCHED` |

```json
{
  "received": true,
  "eventId": "evt_01JT8K3M2Q8XZWY2RTBCDEF",
  "result": "MATCHED"
}
```

> **`4xx`를 주면 안 되는 이유:** Toss는 실패 응답을 받으면 재시도한다. 매칭할 세션이 없는 것은 우리 쪽 상태 문제이지 Toss의 요청 오류가 아니다. `404`를 주면 존재하지 않는 세션을 찾아 Toss가 계속 재시도한다.
>
>
> 예외는 **서명 검증 실패뿐**이다. 이건 요청 자체가 신뢰할 수 없으므로 `401`로 즉시 거절한다.
>

---

### 3. Status

| 코드 | 상황 | code |
| --- | --- | --- |
| `200` | 수신 완료 (매칭 성공·실패·중복 모두) | — |
| `400` | `eventType` 미지원, 필수 필드 누락 | `VALIDATION_ERROR` |
| `401` | 서명 검증 실패 | `WEBHOOK_SIGNATURE_INVALID` |

공통 에러 중 `403 FORBIDDEN_BUSINESS`는 적용되지 않는다 — 이 엔드포인트에는 사용자 문맥이 없다.

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "`eventType` 미지원, 필수 필드 누락 |",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
Toss → POST /webhooks/toss/app-installation
     → 200 { result: "MATCHED" }
     → POS_LINK_COMPLETED 발행 (Outbox 경유)

GET .../pos-link-sessions/{sessionId}      [POS-02]
→ 200 { status: "COMPLETED", dataSourceId }

POST .../sync-jobs                          [SYNC-01]
→ 202 { jobId }   POS 매출 초기 수집

POST .../stores/{storeId}/twins             [TWIN-01]
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 서명 검증을 **본문 파싱 전에** 한다. 검증 실패 시 파싱하지 않는다 | 신뢰할 수 없는 입력 |
| 서명 검증에 timing-safe 비교를 쓴다 (`MessageDigest.isEqual`) | 타이밍 공격 |
| 시크릿을 코드·로그에 남기지 않는다. 환경변수로 주입 | NFR-008, NFR-028 |
| 3초 이내에 `200`을 반환한다. 무거운 작업은 이벤트로 넘긴다 | 규약 §16 |
| 이벤트 발행은 Outbox 경유. `KafkaTemplate` 직접 호출 금지 | NFR-020 |
| 세션 행은 `SELECT ... FOR UPDATE`로 잠근다 | POS-03과 경합 |
| Webhook 본문 전체를 원본 그대로 저장한다 | 장애 시 재처리 |

---

### 6. ⚠️ 구현 전 필요한 것

**1. Nginx `/webhooks/` 경로 개방**

공통규약 §7은 외부 차단 경로만 정의하고 Webhook 진입 정책이 없다. 일반 API와 다른 값이 필요하다.

| 항목 | 일반 API | Webhook |
| --- | --- | --- |
| 인증 | Bearer | Toss 서명 |
| 요청 크기 | 20MB | **64KB** |
| 타임아웃 | 30초 | **3초** |
| Rate Limit | 사용자당 120/min | IP 화이트리스트 |

nginx

```
location /api/v1/webhooks/ {
    client_max_body_size 64k;
    proxy_read_timeout 3s;
    # allow <Toss 발신 IP 대역>;   ← 공식 문서 확인 후 적용
    proxy_pass http://edge-api;
}
```

**2. `POS_LINK_COMPLETED` 이벤트 등록**

`OUTBOX_EVENT` 테이블은 있으나 이 이벤트 타입이 `docs/event-contract.md`에 없다.

| 이벤트 | 발행 | 소비 | 트리거 |
| --- | --- | --- | --- |
| `POS_LINK_COMPLETED` | Financial | Notification | POS-04 매칭 완료 |

> `PROCESSED_EVENT` 테이블은 이미 존재한다. `processor_version`까지 있어 Replay를 지원하므로 멱등 처리에 그대로 쓴다.
>

---

### 7. 검증 항목

- [ ]  서명 없는 요청 → `401`
- [ ]  서명 위조 → `401`, 본문 파싱 로그 없음
- [ ]  정상 요청 → `200 { result: "MATCHED" }`, 세션 `COMPLETED`, `data_source` 생성
- [ ]  같은 `eventId` 재전송 → `200 { result: "DUPLICATE" }`, `data_source` 1개
- [ ]  존재하지 않는 `linkCode` → `200 { result: "NO_SESSION" }` (`404` 아님)
- [ ]  만료된 코드 → `200 { result: "EXPIRED" }`
- [ ]  다른 매장에 연결된 merchantId → `200 { result: "MERCHANT_CONFLICT" }`, 세션 `CANCELLED` + `failureReason`
- [ ]  사용자가 먼저 취소한 세션 → `200 { result: "IGNORED" }`
- [ ]  `POS_LINK_COMPLETED`가 Outbox를 거쳐 발행되는가
- [ ]  응답 시간 3초 이내
