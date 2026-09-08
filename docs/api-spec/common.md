# API 공통 규약

## 1. 기본 정보

| 항목 | 내용 |
| --- | --- |
| 서비스 | 소상공인 AI 현금흐름 시뮬레이션 |
| API 유형 | REST / JSON |
| Base URL (운영) | `https://{운영-domain}/api/v1` |
| Base URL (개발) | `https://{개발-domain}/api/v1` |
| Base URL (로컬) | `http://localhost:8080/api/v1` |
| 요청 형식 | `application/json;charset=UTF-8` · 파일 업로드만 `multipart/form-data` |
| 응답 형식 | 리소스 객체 직접 반환 · 성공/실패는 HTTP status로 판단 |
| 엔드포인트 수 | 등록 122개 · 구현 검토 111개 · DEPRECATED 11개 |

**진입점** — 클라이언트는 Nginx → Edge API만 호출합니다. Financial · Scenario · AI · Notification 서비스는 Private 영역이라 직접 호출할 수 없습니다.

```
Client → Nginx(443) → Edge API ─┬→ Auth/Identity Service
                                 ├→ Financial Data Service
                                 ├→ Scenario Engine
                                 ├→ AI Orchestrator
                                 └→ Notification Service
```

**URL 규칙** — 사업장에 속한 모든 업무 리소스는 `/businesses/{businessId}` 하위에 둡니다. Edge API가 "경로의 businessId를 이 사용자가 소유하는가"라는 단일 규칙으로 권한을 검증할 수 있기 때문입니다.

---

## 1.5 매장(Store) 계층

### 두 개의 단위

| 구분 | 역할 | 예 |
| --- | --- | --- |
| `businessId` | **권한 경계.** 이 사용자가 접근할 수 있는가 | 사업자등록번호 단위 |
| `storeId` | **분석 단위.** 어느 매장의 데이터인가 | 강남점 / 역삼점 |

`financial_twin`에 `UNIQUE(store_id)`가 걸려 있습니다. **Twin은 사업장이 아니라 매장마다 하나입니다.**

### store_id가 NOT NULL인 테이블

```
financial_twin    store_id NOT NULL
scenario          store_id NOT NULL
simulation_job    store_id NOT NULL
pos_daily_sales   store_id NOT NULL
```

매장이 없으면 이 4개 테이블에 아무것도 넣을 수 없습니다. **온보딩에서 매장 등록이 빠지면 그 뒤 전부 막힙니다.**

```
회원가입 → 사업장 등록 → 대표 매장 등록 → 데이터 연결·확정                         → Twin 생성 → 이용 시작
AUTH-02    BIZ-01        STORE-01         계좌: DS-07→DS-08→DS-02 / POS: POS-05→POS-06→POS-08   TWIN-01
```

### URL 규칙

| 대상 | 경로 |
| --- | --- |
| 사업장 단위 | `/businesses/{businessId}/...` |
| **매장 단위** | `/businesses/{businessId}/stores/{storeId}/...` |
| 전역 | `/auth/...`, `/card-presets` |

**매장 단위 리소스** — Twin, 시나리오, 카드, 시뮬레이션, 결과, 거래·분류, 반복 탐지, 정산·대사, 예정 수입·지출, 파일 Import, 백테스트, POS 연결. 명세를 쓸 때 `storeId`가 빠지지 않았는지 반드시 확인하세요.

### 대표 매장

```
CREATE UNIQUE INDEX uq_store_primary_per_business
    ON core.store (business_id) WHERE is_primary;
```

사업장당 대표 매장은 하나입니다. 대표 전환(`STORE-05`)은 **기존 대표 해제와 새 지정을 한 트랜잭션에서** 처리해야 합니다. 순서가 바뀌면 `409`가 아니라 DB 제약 위반으로 `500`이 납니다.

### 매장 상태

```
PREPARING ──개업──> ACTIVE ──폐업──> CLOSED     (역방향 불가)
```

### MVP 범위

6주 MVP는 **1 사업자 + 1 매장**입니다. `STORE-01`은 2개째 매장 생성을 `409 STORE_LIMIT_EXCEEDED`로 막습니다. 화면에서만 막으면 API 직접 호출로 뚫립니다.

---

## 2. 인증 · 권한

| 항목 | 내용 |
| --- | --- |
| 방식 | `Authorization: Bearer {accessToken}` (JWT) |
| Access Token | 30분 · Redis TTL Cache |
| Refresh Token | 14일 · 암호화 영속 저장 |
| 로그인 수단 | 토스 소셜 · 카카오 소셜 · 서비스 자체 이메일/비밀번호 (3종) |
| 계정 연결 | PortOne V2 본인인증의 **서버 검증** 결과와 CI 일치 + 사용자 동의 |

**Public 엔드포인트 — 8개**

| 엔드포인트 | 인증 방식 |
| --- | --- |
| `GET /health` | 없음 |
| `POST /auth/signup` · `POST /auth/login` · `POST /auth/social/login` · `POST /auth/token/refresh` · `GET /auth/email-availability` | 없음 (Body·Query로 검증) |
| `POST /auth/password-reset-requests` · `POST /auth/password-resets` | 없음. 계정 존재 여부 은닉·일회용 Token 검증 |

**권한 규칙**

- 모든 업무 데이터는 `businessId` 기준으로 격리합니다.
- 타 사업장 자원은 존재 여부를 노출하지 않기 위해 `403`이 아니라 **`404`를 우선** 반환합니다.
- 송금·대출 실행 기능은 일반 사용자와 AI에게 제공하지 않습니다.
- CI는 어떤 응답에도 포함하지 않습니다. 본인인증 완료 여부만 노출합니다.

**토큰 만료 처리 흐름**

```
① 요청 → 401 ACCESS_TOKEN_EXPIRED
② POST /auth/token/refresh (refreshToken)
③ 새 accessToken으로 원래 요청 1회 재시도
④ refreshToken도 만료면 → 로그인 화면
```

---

## 3. 공통 요청 헤더

| key | 설명 | value 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| Authorization | 액세스 토큰 | String | O (Public 제외) | `Bearer eyJhbGciOi...` |
| Content-Type | 요청 본문 형식 | String | Body 있을 때 O | `application/json` |
| X-Request-Id | 요청 추적 ID. 없으면 서버 생성 | String(UUID) | X | `9f1c3a5e-2b41-...` |
| Idempotency-Key | 중복 실행 방지. 비동기 Job 접수(202)와 자원 생성 POST에 필수 | String(UUID) | 조건부 O | `4e2b8c1a-...` |
| If-Match | 낙관적 락. 응답 `ETag` 값 사용 | String | 사업장·Twin 가정·시나리오·카드 수정 시 O | `"7"` |

**공통 응답 헤더**

| key | 설명 | 언제 |
| --- | --- | --- |
| `Location` | **생성된 리소스의 canonical URI 또는 Job 상태 조회 URL** | `201`, `202` 필수. 계정 존재 은닉이 필요한 Public `AUTH-13`만 예외 |
| `ETag` | 리소스 현재 버전 | 낙관적 락 대상 |
| `X-Request-Id` | 요청 추적 ID | 항상 |
| `Retry-After` | 재시도 권장 초 | `429`, `503`, 진행 중 조회 |

> `AUTH-13` 비밀번호 재설정 메일 요청은 계정 존재 여부와 내부 발송 Job을 숨겨야 하므로 `202`이지만 `Location`을 반환하지 않는 유일한 보안 예외다. 이 예외는 다른 비동기 API에 확대 적용하지 않는다.
>
> **`statusUrl`을 응답 Body에 넣지 않습니다.** `Location` 헤더가 그 역할입니다. 같은 정보를 두 곳에 두면 언젠가 어긋납니다.
>

---

## 4. 응답 형식

`success` 같은 래핑 필드를 두지 않습니다. **HTTP 상태 코드로 성공/실패를 판단**하고, 본문은 리소스 객체 그대로입니다.

```json
{
  "businessId": "biz_01JAV8",
  "name": "로컬카페 역삼점",
  "minimumReserveAmount": 3000000
}
```

목록만 페이지 정보로 감쌉니다. (Spring Pageable 규약)

```json
{
  "content": [{}],
  "page": { "number": 0, "size": 20, "totalElements": 132, "totalPages": 7 }
}
```

| key | 설명 | value 타입 | 기본값 | 예시 |
| --- | --- | --- | --- | --- |
| page | 페이지 번호 (0부터) | number | 0 | 0 |
| size | 페이지 크기 (최대 100) | number | 20 | 20 |
| sort | 정렬 기준 | String | 리소스별 | `occurredAt,desc` |

---

## 5. 데이터 표기 규약

| 구분 | value 타입 | 형식 | 예시 |
| --- | --- | --- | --- |
| 시각 | String | ISO-8601 offset (KST 고정) | `2026-09-05T10:23:11+09:00` |
| 날짜 | String | `yyyy-MM-dd` | `2026-09-05` |
| 금액 | number(int64) | **원 단위 정수** | `2500000` |
| 비율 | number | 소수 (0.15 = 15%) | `0.15` |
| 식별자 | String | `{접두어}_{ULID}` | `scn_01JG2` |

**식별자 접두어**

| 접두어 | 리소스 | 접두어 | 리소스 |
| --- | --- | --- | --- |
| `usr_` | 사용자 | `scn_` | 시나리오 |
| `aid_` | 로그인 수단(AuthIdentity) | `card_` | 의사결정·충격 카드 |
| `iv_` | 본인인증 | `res_` | 시뮬레이션 결과(FINAL) |
| `biz_` | 사업장 | `prv_` | 미리보기 결과(PREVIEW) |
| **`str_`** | **매장** | **`pls_`** | **POS 연결 확인 세션** |
| `ds_` | 데이터 소스 | `opt_` / `pln_` | 탐색 / Rescue Plan |
| `job_` | 비동기 Job | `eval_` | 시나리오 평가 |
| `cfe_` | 현금흐름 이벤트 | `bsl_` | 기준 미래 |
| `rp_` / `rc_` | 반복 패턴 / 반복 후보 | `alt_` | 알림 |
| `sch_` | 예정 수입·지출 | `bt_` | 백테스트 |
| `imp_` / `val_` | Import / 파일 검증 | `snp_` | Snapshot |
| `rule_` | 분류 규칙 | `stl_` / `rcn_` | 정산 건 / 대사 |
| `conv_` / `msg_` | AI 대화 / 메시지 | `sug_` | Engine 기반 개선 제안 |
| `preset_` | 카드 프리셋 | `acc_` | 외부 계좌(연결 전) |
| `bav_` | 계좌 소유 확인 |  |  |
| `txn_` | 외부 원본 거래 식별자 | `rt_` | 리프레시 토큰 |

---

## 5.5 카드 실행 월 계약

카드의 실행 시점은 `startAt`·`endAt` 연속 기간으로 표현하지 않는다. 다음 공통 구조를 사용한다.

| 필드 | 의미 | 규칙 |
| --- | --- | --- |
| `scheduleMode` | `USER_SELECTED` 또는 `AUTO_PLACED` | 카드마다 필수 |
| `executionMonths` | 확정 실행 월 배열 | `YYYY-MM`, 1개 이상, 중복 금지, 비연속 허용 |
| `allowedMonths` | 자동 배치 허용 월 배열 | `AUTO_PLACED`에서 필수, 비연속 허용 |
| `locked` | 자동 이동 금지 | true이면 확정 실행 월을 탐색에서 변경하지 않음 |
| 효과 상대 시점 | 각 실행 월 기준 효과 시작·지속 규칙 | `startOffsetMonths`, `durationMonths`, `recurrence` 사용 |

```json
{
  "scheduleMode": "USER_SELECTED",
  "executionMonths": ["2026-10", "2026-12", "2027-02"],
  "allowedMonths": [],
  "locked": false
}
```

서버는 배열을 정렬할 수 있지만 사용자가 선택하지 않은 중간 월을 채우면 안 된다. `AUTO_PLACED` 결과 역시 사용자가 승인한 ScenarioVersion에 `executionMonths`로 고정한다.

## 5.6 시나리오 재평가 계약

기본 예상·공헌이익·나비효과의 단위·비용 연동·원본 버전·결과 해상도는 [계산 보완 계약](financial-calculation.md)도 확인한다. 새 필드 이행은 REVIEW이며 기존 필드를 다른 의미로 조용히 재사용하지 않는다.

- 신규 확정 Twin 데이터가 반영되면 `ACTIVE` 계획만 자동 재평가한다.
- `SAVED` 계획은 저장 당시 결과를 보존하고, 사용자가 히스토리를 열거나 재계산을 요청할 때 `RES-04`로 최신 결과를 생성한다.
- `SCN-01` 목록 조회는 재평가 Job을 만들지 않는다. `stale`과 기존 최신 결과만 반환한다.
- SAVED 재평가 멱등 기준은 최소 `scenarioId + scenarioVersion + twinVersion + engineVersion`을 포함한다.
- 저장 당시 결과(`SAVED_SNAPSHOT`)와 최신 재평가(`LATEST_REEVALUATION`)는 별도 참조로 유지한다.

---

## 6. 명세서 읽는 법 — `필수` 열

Request와 Response 표 모두 **`필수` 열 하나만** 씁니다. 의미가 양쪽에서 동일합니다.

| 표기 | Request에서 | Response에서 |
| --- | --- | --- |
| `O` | 반드시 보내야 함 | 서버가 항상 채워서 내려줌 |
| `X` | 안 보내도 됨 | 없거나 `null`일 수 있음 |
| `△` | 조건부 필수 (괄호 안 조건 참조) | - |

`△` 표기 예시

- `△ (excluded=true일 때 O)` — 다른 필드 값에 따라 필수
- `△ (recurrence 전달 시 O)` — 상위 객체를 보낼 때만 필수
- `△ (셋 중 최소 하나 필수)` — PATCH에서 변경할 필드를 하나도 안 보내면 400

> `X`가 많은 건 정상입니다. 응답 필드 대부분은 서버가 항상 채우는 값이라 `O`이고, `X`는 "아직 발생하지 않은 이벤트", "선택 입력값", "조건부 존재" 같은 이유가 있는 필드에만 붙습니다.
>

---

## 7. HTTP 상태 코드 사용 기준

| 코드 | 사용 상황 |
| --- | --- |
| `200` | 조회·수정 성공, 계산 결과 반환 (**해 없음 포함**) |
| `201` | 생성 성공 (`Location` 헤더 필수) |
| `202` | 비동기 작업 접수 |
| `204` | 삭제·읽음 처리 등 본문 없는 성공 |
| `400` | 형식·타입 오류, 필수 파라미터 누락 |
| `401` | 토큰 없음·만료 |
| `403` | 권한 없는 기능 |
| `404` | 자원 없음 (타 사업장 포함) |
| `409` | 버전 충돌, 중복 업로드, 상태 충돌 |
| `422` | 형식은 맞으나 업무 규칙 위반 |
| `429` | Rate limit 초과 |
| `500` / `502` / `503` | 서버 오류 / 외부 연동 이상 / 일시 중단 |

**`400`과 `422` 구분** — 요청을 파싱조차 못 하면 `400`, 파싱은 됐지만 업무 규칙상 실행할 수 없으면 `422`입니다.

**`200`으로 처리하는 "실패"** — 조건을 만족하는 개선안이 없는 경우는 정상 계산 결과이므로 `4xx`가 아니라 `200` + `feasible: false`로 반환합니다. 임의 대안을 만들지 않는 것이 업무 규칙(BR-014)이기 때문입니다.

```json
{
  "feasible": false,
  "plans": [],
  "conflicts": [{ "constraints": ["채용일 10월 고정", "신규 대출 제외"], "reason": "동시에 만족하는 조합이 없습니다." }],
  "minimumRelaxations": [{ "constraint": "장비 연기 한도", "suggestedValue": "3개월", "expectedEffect": "최저 잔액 +1,240,000원" }]
}
```

---

## 8. 에러

### 8.1 공통 에러 응답 Body

모든 에러는 이 구조 하나만 씁니다. **클라이언트는 `message`가 아니라 `code`로 분기**합니다.

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 422,
  "code": "INCOMPLETE_CARD_EXISTS",
  "message": "필수값이 입력되지 않은 카드가 있어 실행할 수 없습니다.",
  "details": [{ "field": "monthlySalary", "reason": "필수값 누락", "value": null }],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

| key | 설명 | value 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| timestamp | 발생 시각 | String | O | `2026-09-05T10:23:11+09:00` |
| status | HTTP status | number | O | 422 |
| code | 분기용 오류 코드 | String | O | `INCOMPLETE_CARD_EXISTS` |
| message | 사용자에게 그대로 노출 가능한 문구 | String | O | `필수값이 입력되지 않은...` |
| details | 필드 단위 오류. 없으면 빈 배열 | Array | O | `[{}]` |
| requestId | 로그 추적 ID | String | O | `9f1c3a5e-...` |

> 오류 코드는 한 번 쓰면 다른 의미로 재사용하지 않습니다. 새 조건이 생기면 새 코드를 추가합니다.
>

### 8.2 공통 에러 코드

개별 API의 Status 표에서는 이 코드를 반복하지 않습니다.

| status | code | 상황 | 클라이언트 처리 |
| --- | --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 형식·타입 오류 | `details` 필드별 사유 표시 |
| 401 | `UNAUTHORIZED` | 토큰 없음 | 로그인 화면 |
| 401 | `ACCESS_TOKEN_EXPIRED` | 토큰 만료 | 재발급 후 1회 재시도 |
| 403 | `FORBIDDEN_BUSINESS` | 권한 없음 | 홈으로 이동 |
| 404 | `RESOURCE_NOT_FOUND` | 자원 없음 | 목록 새로고침 |
| 409 | `VERSION_CONFLICT` | `If-Match` 불일치 | 최신 조회 후 재시도 |
| 429 | `RATE_LIMITED` | 요청 과다 | `Retry-After` 후 재시도 |
| 500 | `INTERNAL_ERROR` | 서버 오류 | `requestId` 안내 |
| 503 | `SERVICE_UNAVAILABLE` | 일시 중단 | 재시도 |

### 8.3 인증 · 계정 연결 에러

| status | code | 상황 |
| --- | --- | --- |
| 401 | `INVALID_CREDENTIALS` | 이메일 로그인 실패. 이메일·비밀번호 중 무엇이 틀렸는지 구분하지 않음 |
| 401 | `SOCIAL_AUTH_FAILED` | 소셜 인가 코드 만료·위조 |
| 409 | `EMAIL_ALREADY_EXISTS` | 이미 가입된 이메일. 새 계정을 만들지 않고 기존 로그인 또는 계정 연결 안내 |
| 422 | `VERIFICATION_FAILED` | 본인인증 실패·취소·만료. 계정을 연결하지 않고 기존 로그인 상태 유지 |
| 409 | `CI_MISMATCH` | CI 불일치. 자동 병합하지 않고 별도 계정임을 안내 |
| 409 | `LAST_IDENTITY_NOT_REMOVABLE` | 마지막 로그인 수단은 해제 불가 |
| 401 | `REAUTH_REQUIRED` | 민감 변경 전 재인증 필요 |
| 401 | `EXTERNAL_TOKEN_EXPIRED` | 외부 API Access Token 만료·폐기. Cache 삭제 후 재인가 필요 |

### 8.4 주요 업무 에러 코드

| status | code | 상황 |
| --- | --- | --- |
| 409 | `TWIN_NOT_READY` | Twin 생성 전에 계산 요청 |
| 409 | `IDEMPOTENCY_KEY_REUSED` | 같은 Idempotency-Key를 다른 요청 내용에 재사용 |
| 409 | `SCENARIO_DRAFT_LIMIT_EXCEEDED` | 시나리오 초안 6개 초과 |
| 409 | `SIMULATION_ALREADY_RUNNING` | 동일 시나리오 중복 실행 |
| 409 | `DUPLICATE_IMPORT` | 동일 파일 재업로드 |
| 422 | `INCOMPLETE_CARD_EXISTS` | 필수값 미확정 카드 존재 |
| 422 | `CARD_LOCKED` | 잠긴 카드 이동·변경 시도 |
| 422 | `SEARCH_SPACE_TOO_LARGE` | 탐색 조합 상한 초과 |
| 422 | `FILE_COLUMN_MISSING` | 업로드 파일 필수 열 누락 |
| 422 | `PREVIEW_RESULT_NOT_SAVABLE` | 미리보기 결과로 저장 시도 |
| 503 | `AI_UNAVAILABLE` | AI 장애. **직접 카드 편집 경로는 유지** |
| 409 | `AI_ANSWER_ALREADY_RUNNING` | 같은 AI 대화의 이전 답변 Job이 진행 중 |
| 410 | `AI_CONVERSATION_EXPIRED` | AI 대화의 설정된 보존 기간이 만료됨 |
| 422 | `AI_CAPABILITY_UNAVAILABLE` | 질문에 필요한 데이터가 없거나 연결·허용되지 않음 |
| 429 | `AI_RATE_LIMITED` | AI 질의응답 사용량 제한. `Retry-After` 후 재시도 |
| 422 | `INVALID_EXECUTION_MONTHS` | 실행 월 누락·중복·허용 월 위반 |
| 409 | `BANK_ACCOUNT_VERIFICATION_ALREADY_USED` | 연결에 사용한 계좌 소유 확인 ID를 다시 사용 |
| 409 | `DATA_SOURCE_NOT_RECONNECTABLE` | 같은 사업장·매장 범위의 재연결 대상이 실패·연결 해제 상태가 아니거나 기존 소스의 유형·adapterMode·provider·외부 자원과 새 자격 증명이 일치하지 않음 |
| 410 | `BANK_ACCOUNT_VERIFICATION_EXPIRED` | 계좌 소유 확인 또는 연결 사용 기한 만료 |
| 422 | `BANK_ACCOUNT_NOT_VERIFIED` | 계좌 소유 확인을 완료하지 않고 연결·재연결 시도 |
| 422 | `BANK_ACCOUNT_VERIFICATION_FAILED` | 계좌 소유 확인 값 불일치 |
| 429 | `BANK_ACCOUNT_VERIFICATION_ATTEMPTS_EXCEEDED` | 계좌 소유 확인 허용 시도 횟수 초과 |
| 502 | `EXTERNAL_PROVIDER_UNAVAILABLE` | 외부 금융·POS 제공자 일시 장애 |

### 8.5 매장 · POS 연결 확인

`ErrorCode` enum 등록이 필요합니다.

| status | code | message |
| --- | --- | --- |
| 409 | `STORE_LIMIT_EXCEEDED` | 6주 MVP에서는 매장을 하나만 등록할 수 있습니다. |
| 409 | `STORE_ALREADY_PRIMARY` | 이미 대표 매장입니다. |
| 422 | `STORE_STATUS_INVALID_TRANSITION` | 폐업한 매장은 다시 열 수 없습니다. |
| 409 | `STORE_HAS_ACTIVE_RESOURCES` | 진행 중인 시나리오가 있어 폐업 처리할 수 없습니다. |
| 409 | `POS_LINK_SESSION_ALREADY_ACTIVE` | 확인 중인 POS 연결 후보가 있습니다. |
| 409 | `POS_ALREADY_CONNECTED` | 동일 POS가 이미 연결되어 있습니다. |
| 409 | `POS_LINK_SESSION_ALREADY_COMPLETED` | 이미 연결이 완료되어 취소할 수 없습니다. |
| 409 | `POS_BUSINESS_SNAPSHOT_CHANGED` | 확인한 사업장 정보가 변경되었습니다. 최신 정보를 다시 확인해 주세요. |
| 410 | `POS_LINK_SESSION_EXPIRED` | 사업장 정보 확인 시간이 만료되었습니다. 서비스 코드를 다시 입력해 주세요. |
| 410 | `POS_LINK_SESSION_CANCELLED` | 취소된 POS 연결 후보입니다. |
| 422 | `POS_SERVICE_CODE_INVALID` | POS 서비스 코드를 확인할 수 없습니다. |
| 422 | `POS_SERVICE_CODE_EXPIRED` | POS 서비스 코드가 만료되었습니다. 새 코드를 발급해 주세요. |
| 422 | `POS_BUSINESS_INFO_UNAVAILABLE` | 연결 전에 확인할 사업장 정보를 가져올 수 없습니다. |
| 409 | `POS_RECONNECT_REQUIRES_CONFIRMATION` | POS는 새 연결 확인 세션에서 사업장 정보를 다시 확인해야 합니다. |

---

## 9. 비동기 처리 (202 + Job 폴링)

동기화 · 파일 Import · Twin 생성 · Simulation · 탐색 · 재평가 · 백테스트 · AI 답변 생성에 적용합니다.

```
POST .../stores/{storeId}/simulations
→ 202 { jobId }  ·  Location: /api/v1/businesses/{bizId}/jobs/{jobId}
GET  .../jobs/{jobId}             → 200 { status: "RUNNING", progress: 45 }   ← 2초 간격
GET  .../jobs/{jobId}             → 200 { status: "SUCCEEDED", resultRef }
GET  .../simulation-results/{id}  → 200 결과
```

| 규칙 | 내용 |
| --- | --- |
| 중복 요청 | 사업장·연산 범위·Idempotency-Key가 같으면 요청 해시를 검사해 기존 Job을 200으로 반환. 다른 본문은 409 IDEMPOTENCY_KEY_REUSED |
| 새로고침 복원 | `GET .../jobs?status=QUEUED,RUNNING`으로 진행 중 Job 복원 |
| 실행 중 데이터 변경 | 시작 시점 버전으로 완료하고 `staleTwin: true`로 재실행 안내 |
| 실패 재시도 | `retryable: true`인 Job만 `/retry` 호출 가능. 중복 거래를 만들지 않음 |
| Job 레코드 생성 전 조회 | 권한이 확인된 영속 접수 기록이 있을 때만 QUEUED를 반환한다. 임의/타 사업장 ID는 404 (FR-JOB-004, NFR-007) |
| AI 답변 연결 | `type: AI_ANSWER` 성공 결과는 `resultRef: { type: "AI_MESSAGE", id: assistantMessageId }`. 재시도해도 질문·ASSISTANT placeholder를 중복 생성하지 않음 |

> 편집기 미리보기(CARD-06·08)와 저장 전 영향 요약(CARD-09)은 동기 처리합니다. 계산 미리보기는 `resultKind: "PREVIEW"`이며 저장·비교·알림 판정에는 쓰지 않습니다. CARD-09의 AI 설명은 확정 계산 결과가 아닙니다.
>

---

## 10. 공통 Enum

아래 값은 **화면 · API · DB가 최종적으로 맞춰야 하는 목표 문자열**입니다. API가 `REVIEW`이거나 ERD·Migration 미반영 항목이면 현재 DB 적용이 끝났다고 가정하지 않습니다.

| 구분 | 값 |
| --- | --- |
| 현금흐름 상태 | `OBSERVED`(실제) \| `EXPECTED`(정산 예정) \| `PLANNED`(사용자 예정) \| `SCENARIO`(가정) |
| 데이터 소스 상태 | `CONNECTING` \| `CONNECTED` \| `PARTIAL` \| `FAILED` \| `DISCONNECTED` |
| Job 상태 | `QUEUED` \| `RUNNING` \| `SUCCEEDED` \| `FAILED` \| `CANCELLED` |
| Job 유형 | `INITIAL_SYNC` \| `INCREMENTAL_SYNC` \| `IMPORT` \| `TWIN_BUILD` \| `SIMULATION` \| `OPTIMIZATION` \| `LIMIT_ANALYSIS` \| `REEVALUATION` \| `BACKTEST` \| `AI_ANSWER` \| `AI_CFO` |
| Job 결과 유형 | `SIMULATION_RESULT` \| `OPTIMIZATION` \| `IMPORT` \| `TWIN` \| `LIMIT_ANALYSIS` \| `BACKTEST` \| `AI_MESSAGE` \| `AI_CFO` |
| AI 근거 유형 | `STORE` \| `PLAN` \| `EXTERNAL` |
| AI Capability 상태 | `AVAILABLE` \| `DEGRADED` \| `UNAVAILABLE` \| `DISABLED_BY_USER` |
| AI Capability 비가용 사유 | `EXTERNAL_SOURCE_CONSENT_REQUIRED` \| `CAPABILITY_NOT_INTEGRATED` \| `NO_DATA_AVAILABLE` \| `DATA_SOURCE_DISCONNECTED` \| `DATA_STALE` \| `EXTERNAL_PROVIDER_UNAVAILABLE` |
| 시나리오 상태 | `DRAFT` \| `SAVED` \| `ACTIVE` \| `ARCHIVED` |
| 카드 실행 방식 | `USER_SELECTED` \| `AUTO_PLACED` |
| 시나리오 평가 종류 | `SAVED_SNAPSHOT` \| `LATEST_REEVALUATION` |
| 반복 후보 상태 | `DETECTED` \| `CONFIRMED` \| `MODIFIED` \| `EXCLUDED` |
| 결과 종류 | `PREVIEW` \| `FINAL` \| `REEVALUATED` \| `BACKTEST` |
| 알림 심각도 | `INFO` \| `WARNING` \| `CRITICAL` |
| 로그인 제공자 | `LOCAL` \| `TOSS` \| `KAKAO` |
| 로그인 수단 상태 | `ACTIVE` \| `UNLINKED` |
| 본인인증 상태 | `READY` \| `VERIFIED` \| `FAILED` \| `EXPIRED` |
| **매장 상태** | `PREPARING` \| `ACTIVE` \| `CLOSED` |
| **계좌 소유 확인 상태** | `PENDING` \| `VERIFIED` \| `FAILED` \| `EXPIRED` (일회 소비는 별도 `usedAt`) |
| **POS 연결 유형** | `NEW` \| `RECONNECT` |
| **POS 연결 확인 세션 상태** | `AWAITING_CONFIRMATION` \| `COMPLETED` \| `EXPIRED` \| `CANCELLED` |

> 계좌 소유 확인과 POS 연결 확인 관련 값은 현재 `REVIEW` 계약이다. 검토용 ERD에는 반영했고 Backend·운영 Migration은 미반영 상태다. API 담당자와 ERD 담당자가 이름·제약을 합의해 `READY`로 전환한 뒤 화면·API·DB에 함께 적용한다.

**시나리오 상태 전이** — 사업장에 `ACTIVE`는 최대 1개만 존재합니다.

```
DRAFT ──저장──> SAVED ──활성 선택──> ACTIVE ──새 활성 선택──> SAVED
                  │                                  │
                  └──────── 보관 ────────> ARCHIVED <─┘
```

---

## 11. 구현 시 반드시 지킬 것

요구사항 정의서의 핵심 업무 규칙 중 **API 응답에 직접 드러나는 것**만 뽑았습니다.

| No | 규칙 | 근거 |
| --- | --- | --- |
| 1 | 금융 숫자의 최종 기준은 Simulation Engine·허용된 조회 Tool. AI `metrics[].value`는 표시용 Snapshot으로만 반환하고 반드시 결과 ID와 sourceId를 참조하며 별도 정본으로 사용하지 않음 | BR-013 |
| 2 | 모든 금액은 원 단위 정수. 소수점·문자열 금액 금지 | FR-NORM-003 |
| 3 | **Cash Gap(잔액 0원 미만)과 최소 유지 잔액 위반은 다른 상태.** `firstCashGapAt` / `firstReserveBreachAt`를 끝까지 분리 | BR-005, BR-006 |
| 4 | 양수 잔액을 "부족"으로 표시하지 않음 | FR-RES-014 |
| 5 | POS 매출을 계좌 현금 유입으로 합산하지 않음 | BR-001 |
| 6 | `PREVIEW` 결과는 저장·비교·알림 판정에 사용 불가 | BR-016 |
| 7 | 이메일·이름·전화번호 일치만으로 계정을 자동 병합하지 않음. CI 일치 + 사용자 동의 모두 필요 | BR-025, BR-026 |
| 8 | 유효 대안이 없으면 임의 Rescue Plan을 생성하지 않고 불가능 사유를 반환 | BR-014 |
| 9 | 계좌번호는 항상 마스킹. 외부 토큰·비밀번호 원문은 응답·로그 어디에도 남기지 않음 | NFR-006, NFR-008 |
| 10 | CI는 어떤 응답에도 노출하지 않음 | NFR-032 |

---

## 12. 성능 · 용량 목표

| 대상 | 목표 | 제한 |
| --- | --- | --- |
| 일반 조회 API | P95 2초 이내 | 사용자당 120 req/min |
| Simulation | 후보 1,000개 이하 10초 이내 | 사업장당 10 req/min |
| Import | 10,000행 이하 30초 이내 | 파일 20MB |
| AI 설명·질의응답 | 15초 타임아웃 | 사업장당 20 req/min |
