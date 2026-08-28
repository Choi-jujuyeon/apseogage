# API 공통 규약

> 이 문서는 앞서가게(구 LocalFlow)의 REST API 공통 규약입니다.
> 개별 API 명세서는 이 문서를 전제로 작성되며, 여기 정의된 내용은 각 명세서에서 반복하지 않습니다.

---

## 결정 사항 (2026-08-28 반영 완료)

규약과 코드베이스가 어긋났던 5건을 정리했습니다. **규약을 정본으로 삼고 코드를 맞췄습니다.**

| # | 항목 | 결정 | 상태 |
|---|---|---|---|
| 1 | 식별자 형식 | **A안** — `public_id` 컬럼 추가. 내부 PK(BIGINT)는 유지 | ✅ 반영 |
| 2 | 에러 응답 필드 | 규약대로 6개 필드 | ✅ 반영 |
| 3 | `minimumReserveAmount` | **규약 그대로.** API 필드명과 DB 컬럼명은 달라도 된다 | ✅ 규약 유지 |
| 4 | 페이지 응답 | 규약대로 `page` 객체로 감싼다 | ✅ 반영 |
| 5 | 도메인 `localflow.kr` | 미정 — 실제 도메인 확인 필요 | ⏳ |

### 1번이 실제로 어떻게 됐나

테이블마다 컬럼이 하나 늘었습니다. **API 는 `public_id` 만, 내부는 BIGINT 로 조인**합니다.

```
business_id | public_id                     | name
------------|-------------------------------|----------------
          1 | biz_01JAV8Q3M7XKPZ9WY2RTBCDEF | 로컬카페 역삼점
```

18개 테이블에 적용했습니다 (`simulation_job` 은 이미 `public_job_id` 가 있어 제외).

| 스키마 | 테이블 수 |
|---|---|
| `core` | 5 (`app_user` `auth_identity` `user_identity` `business` `store`) |
| `financial` | 7 (`data_source` `sync_job` `cash_flow_event` `recurring_pattern` `settlement_expectation` `import_file` `financial_twin_version`) |
| `simulation` | 5 (`scenario` `scenario_action` `simulation_result` `simulation_run` `backtest_run`) |
| `notification` | 1 (`alert`) |

접두어는 **`PublicId.Prefix` enum 한 곳에서만** 정의합니다. 문자열을 코드에 흩뿌리면
오타가 나고, 그 오타는 DB 에 저장된 뒤에 발견됩니다.

```java
PublicId id = PublicId.generate(Prefix.BUSINESS);   // biz_01JAV8...
PublicId.parse(Prefix.SCENARIO, pathVariable);      // 접두어가 다르면 400
```

### 아직 접두어가 없는 리소스

규약 §5 표에 없어서 **임의로 만들지 않았습니다.** 화면에 나온다면 추가가 필요합니다.

| 테이블 | 비고 |
|---|---|
| `financial_account` | 계좌 목록이 화면에 나오면 필요 |
| `anomaly_detection` | 이상 탐지 결과 |
| `search_policy` | 탐색 정책 |
| `scenario_version` | Job 접수 시 `scenarioVersionId` 를 받는데 접두어가 없음 |

반대로 접두어는 있는데 **테이블이 없는 것**도 있습니다 — Phase 5 에서 생기거나 비영속 응답으로 보입니다.

```
val_  파일 검증      opt_ / pln_  탐색 / Rescue Plan      lim_  한계 역산
```

---

## 1. 기본 정보

| 항목 | 내용 |
|---|---|
| 서비스 | 소상공인 AI 현금흐름 시뮬레이션 |
| API 유형 | REST / JSON |
| Base URL (운영) | `https://api.localflow.kr/api/v1` |
| Base URL (개발) | `https://dev-api.localflow.kr/api/v1` |
| Base URL (로컬) | `http://localhost:8080/api/v1` |
| 요청 형식 | `application/json;charset=UTF-8` · 파일 업로드만 `multipart/form-data` |
| 응답 형식 | 리소스 객체 직접 반환 · 성공/실패는 HTTP status 로 판단 |
| 엔드포인트 수 | 95개 (Must 90 / Stretch 5) |

### 진입점

클라이언트는 **Nginx → Edge API 만** 호출합니다.
Financial · Scenario · AI · Notification 은 Private 영역이라 직접 호출할 수 없습니다.

```text
Client → Nginx(443) → Edge API ─┬→ Auth/Identity (Edge 내부 모듈)
                                 ├→ Financial Data Service
                                 ├→ Scenario Engine
                                 ├→ AI Orchestrator
                                 └→ Notification Service
```

Nginx 가 `/internal/`, `/actuator/`, `/swagger-ui`, `/v3/api-docs` 를 외부에서 차단합니다.

### URL 규칙

사업장에 속한 모든 업무 리소스는 `/businesses/{businessId}` 하위에 둡니다.

Edge API 가 **"경로의 businessId 를 이 사용자가 소유하는가"** 라는 단일 규칙으로 권한을 검증할 수 있기 때문입니다.
경로마다 다른 방식으로 검증하면 언젠가 한 곳이 빠집니다.

```
/api/v1/businesses/{businessId}/scenarios
/api/v1/businesses/{businessId}/cash-flow-events
/api/v1/businesses/{businessId}/simulations
```

---

## 2. 인증 · 권한

| 항목 | 내용 |
|---|---|
| 방식 | `Authorization: Bearer {accessToken}` (JWT) |
| Access Token | 30분 · Redis TTL Cache |
| Refresh Token | 14일 · 암호화 영속 저장 |
| 로그인 수단 | 토스 소셜 · 카카오 소셜 · 서비스 자체 이메일/비밀번호 (3종) |
| 계정 연결 | PortOne V2 본인인증의 서버 검증 결과와 CI 일치 + 사용자 동의 |

### Public 엔드포인트 (토큰 불필요) — 6개뿐

```
GET  /health
POST /auth/signup
POST /auth/login
POST /auth/social/login
POST /auth/token/refresh
GET  /auth/email-availability
```

### 권한 규칙

1. 모든 업무 데이터는 `businessId` 기준으로 격리합니다
2. **타 사업장 자원은 403 이 아니라 404 를 우선 반환**합니다 — 존재 여부 자체를 노출하지 않기 위해서입니다
3. 송금·대출 실행 기능은 일반 사용자와 AI 에게 제공하지 않습니다
4. **CI 는 어떤 응답에도 포함하지 않습니다.** 본인인증 완료 여부만 노출합니다

### 토큰 만료 처리 흐름

```text
① 요청 → 401 ACCESS_TOKEN_EXPIRED
② POST /auth/token/refresh (refreshToken)
③ 새 accessToken 으로 원래 요청 1회 재시도
④ refreshToken 도 만료면 → 로그인 화면
```

**1회만 재시도합니다.** 무한 재시도하면 토큰이 진짜 죽었을 때 루프에 빠집니다.

---

## 3. 공통 요청 헤더

| key | 설명 | 타입 | 필수 | 예시 |
|---|---|---|---|---|
| `Authorization` | 액세스 토큰 | String | O (Public 제외) | `Bearer eyJhbGciOi...` |
| `Content-Type` | 요청 본문 형식 | String | Body 있을 때 O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String(UUID) | X | `9f1c3a5e-2b41-...` |
| `Idempotency-Key` | 중복 실행 방지. 생성·비동기 POST 필수 | String(UUID) | 조건부 O | `4e2b8c1a-...` |
| `If-Match` | 낙관적 락. 응답 `ETag` 값 사용 | String | 수정 시 O | `"7"` |

### 공통 응답 헤더

| header | 언제 |
|---|---|
| `X-Request-Id` | 항상. 오류 문의 시 이 값을 받습니다 |
| `ETag` | 조회 응답. 수정 요청의 `If-Match` 에 그대로 넣습니다 |
| `Location` | 201 / 202 — 생성된 리소스 위치 |
| `Retry-After` | 429 / 503 — 재시도 권장 초 |

---

## 4. 응답 형식

`success` 같은 래핑 필드를 두지 않습니다.
**HTTP 상태 코드로 성공/실패를 판단**하고, 본문은 리소스 객체 그대로입니다.

```json
{
  "businessId": "biz_01JAV8",
  "name": "로컬카페 역삼점",
  "minimumReserveAmount": 3000000
}
```

> 래핑을 안 하는 이유: `{"success": true, "data": {...}}` 형태는 클라이언트가 status 와 `success` 를
> **두 번 확인**하게 만들고, 둘이 어긋났을 때 뭘 믿을지 애매해집니다.

### 목록만 페이지 정보로 감쌉니다 (Spring Pageable 규약)

```json
{
  "content": [{}],
  "page": { "number": 0, "size": 20, "totalElements": 132, "totalPages": 7 }
}
```

| key | 설명 | 타입 | 기본값 | 예시 |
|---|---|---|---|---|
| `page` | 페이지 번호 (0부터) | number | 0 | `0` |
| `size` | 페이지 크기 (최대 100) | number | 20 | `20` |
| `sort` | 정렬 기준 | String | 리소스별 | `occurredAt,desc` |

---

## 5. 데이터 표기 규약

| 구분 | 타입 | 형식 | 예시 |
|---|---|---|---|
| 시각 | String | ISO-8601 offset (KST 고정) | `2026-09-05T10:23:11+09:00` |
| 날짜 | String | `yyyy-MM-dd` | `2026-09-05` |
| 금액 | number(int64) | **원 단위 정수** | `2500000` |
| 비율 | number | 소수 (0.15 = 15%) | `0.15` |
| 식별자 | String | `{접두어}_{ULID}` | `scn_01JG2` |

> **금액에 소수점이나 문자열을 쓰지 않습니다** (FR-NORM-003).
> DB·엔진·API 가 전부 정수여야 "동일 입력 → 원 단위까지 동일 결과"(NFR-001)가 성립합니다.

> **시각은 offset 을 붙입니다.** `2026-09-05T10:23:11` 처럼 offset 이 없으면
> 클라이언트가 자기 타임존으로 해석해서 날짜가 하루 밀립니다.

### 식별자 접두어

| 접두어 | 리소스 | 접두어 | 리소스 |
|---|---|---|---|
| `usr_` | 사용자 | `scn_` | 시나리오 |
| `aid_` | 로그인 수단(AuthIdentity) | `card_` | 의사결정·충격 카드 |
| `iv_` | 본인인증 | `res_` | 시뮬레이션 결과(FINAL) |
| `biz_` | 사업장 | `prv_` | 미리보기 결과(PREVIEW) |
| `ds_` | 데이터 소스 | `opt_` / `pln_` | 탐색 / Rescue Plan |
| `job_` | 비동기 Job | `lim_` | 한계 역산 결과 |
| `cfe_` | 현금흐름 이벤트 | `bsl_` | 기준 미래 |
| `rp_` / `rc_` | 반복 패턴 / 반복 후보 | `alt_` | 알림 |
| `sch_` | 예정 수입·지출 | `bt_` | 백테스트 |
| `imp_` / `val_` | Import / 파일 검증 | `snp_` | Snapshot |

> 내부 PK 는 BIGINT 이고, 위 값은 별도의 `public_id` 컬럼입니다. 상단 "결정 사항" 참조.
> `store` 는 새 ERD 추가분이라 규약 표에 없었습니다. **`str_`** 로 정했습니다.

---

## 6. 명세서 읽는 법 — 필수 열

Request 와 Response 표 모두 **필수 열 하나만** 씁니다. 의미가 양쪽에서 동일합니다.

| 표기 | Request 에서 | Response 에서 |
|---|---|---|
| `O` | 반드시 보내야 함 | 서버가 항상 채워서 내려줌 |
| `X` | 안 보내도 됨 | 없거나 `null` 일 수 있음 |
| `△` | 조건부 필수 (괄호 안 조건 참조) | - |

### `△` 표기 예시

```
△ (excluded=true 일 때 O)      다른 필드 값에 따라 필수
△ (recurrence 전달 시 O)        상위 객체를 보낼 때만 필수
△ (셋 중 최소 하나 필수)         PATCH 에서 변경할 필드를 하나도 안 보내면 400
```

`X` 가 많은 건 정상입니다. 응답 필드 대부분은 서버가 항상 채우는 값이라 `O` 이고,
`X` 는 "아직 발생하지 않은 이벤트", "선택 입력값", "조건부 존재" 같은 이유가 있는 필드에만 붙습니다.

---

## 7. HTTP 상태 코드 사용 기준

| 코드 | 사용 상황 |
|---|---|
| `200` | 조회·수정 성공, 계산 결과 반환 (**해 없음 포함**) |
| `201` | 생성 성공 (`Location` 헤더 필수) |
| `202` | 비동기 작업 접수 |
| `204` | 삭제·읽음 처리 등 본문 없는 성공 |
| `400` | 형식·타입 오류, 필수 파라미터 누락 |
| `401` | 토큰 없음·만료 |
| `403` | 권한 없는 기능 |
| `404` | 자원 없음 (**타 사업장 포함**) |
| `409` | 버전 충돌, 중복 업로드, 상태 충돌 |
| `422` | 형식은 맞으나 업무 규칙 위반 |
| `429` | Rate limit 초과 |
| `500` / `502` / `503` | 서버 오류 / 외부 연동 이상 / 일시 중단 |

### 400 과 422 구분

**요청을 파싱조차 못 하면 400, 파싱은 됐지만 업무 규칙상 실행할 수 없으면 422** 입니다.

```
400   monthlySalary: "삼백만원"        타입이 틀림
422   monthlySalary: null              필수값 미확정 카드가 있어 실행 불가
```

### 200 으로 처리하는 "실패"

조건을 만족하는 대안이 없는 경우(Rescue Plan 탐색 결과 없음, 한계 역산 불가)는
**정상 계산 결과**이므로 4xx 가 아니라 `200` + `feasible: false` 로 반환합니다.

**임의 대안을 만들지 않는 것이 업무 규칙**이기 때문입니다 (BR-014).

```json
{
  "feasible": false,
  "plans": [],
  "conflicts": [
    {
      "constraints": ["채용일 10월 고정", "신규 대출 제외"],
      "reason": "동시에 만족하는 조합이 없습니다."
    }
  ],
  "minimumRelaxations": [
    {
      "constraint": "장비 연기 한도",
      "suggestedValue": "3개월",
      "expectedEffect": "최저 잔액 +1,240,000원"
    }
  ]
}
```

> "대안이 없다"는 것도 **정보**입니다. 400 을 주면 클라이언트가 "요청이 잘못됐다"고 오해합니다.
> 무엇이 충돌하는지, 무엇을 얼마나 완화하면 되는지까지 돌려줍니다.

---

## 8. 에러

### 8.1 공통 에러 응답 Body

모든 에러는 이 구조 하나만 씁니다. **클라이언트는 `message` 가 아니라 `code` 로 분기합니다.**

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 422,
  "code": "INCOMPLETE_CARD_EXISTS",
  "message": "필수값이 입력되지 않은 카드가 있어 실행할 수 없습니다.",
  "details": [
    { "field": "monthlySalary", "reason": "필수값 누락", "value": null }
  ],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

| key | 설명 | 타입 | 필수 | 예시 |
|---|---|---|---|---|
| `timestamp` | 발생 시각 | String | O | `2026-09-05T10:23:11+09:00` |
| `status` | HTTP status | number | O | `422` |
| `code` | 분기용 오류 코드 | String | O | `INCOMPLETE_CARD_EXISTS` |
| `message` | 사용자에게 그대로 노출 가능한 문구 | String | O | `필수값이 입력되지 않은...` |
| `details` | 필드 단위 오류. **없으면 빈 배열** | Array | O | `[{}]` |
| `requestId` | 로그 추적 ID | String | O | `9f1c3a5e-...` |

**오류 코드는 한 번 쓰면 다른 의미로 재사용하지 않습니다.** 새 조건이 생기면 새 코드를 추가합니다.

> 재사용하면 클라이언트가 이미 그 코드로 분기해둔 화면이 엉뚱하게 동작합니다.
> 코드가 늘어나는 건 괜찮습니다. 의미가 바뀌는 게 문제입니다.

> `message` 를 그대로 화면에 노출할 수 있도록 씁니다. 스택 트레이스나 내부 용어를 넣지 않습니다.

### 8.2 공통 에러 코드

**개별 API 의 Status 표에서는 이 코드를 반복하지 않습니다.**

| status | code | 상황 | 클라이언트 처리 |
|---|---|---|---|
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
|---|---|---|
| 401 | `INVALID_CREDENTIALS` | 이메일 로그인 실패. **이메일·비밀번호 중 무엇이 틀렸는지 구분하지 않음** |
| 401 | `SOCIAL_AUTH_FAILED` | 소셜 인가 코드 만료·위조 |
| 409 | `EMAIL_ALREADY_EXISTS` | 이미 가입된 이메일. 새 계정을 만들지 않고 기존 로그인 또는 계정 연결 안내 |
| 422 | `VERIFICATION_FAILED` | 본인인증 실패·취소·만료. 계정을 연결하지 않고 기존 로그인 상태 유지 |
| 409 | `CI_MISMATCH` | CI 불일치. **자동 병합하지 않고** 별도 계정임을 안내 |
| 409 | `LAST_IDENTITY_NOT_REMOVABLE` | 마지막 로그인 수단은 해제 불가 |
| 401 | `REAUTH_REQUIRED` | 민감 변경 전 재인증 필요 |
| 401 | `EXTERNAL_TOKEN_EXPIRED` | 외부 API Access Token 만료·폐기. Cache 삭제 후 재인가 필요 |

> `INVALID_CREDENTIALS` 가 무엇이 틀렸는지 구분하지 않는 이유:
> "이메일이 틀렸습니다"라고 알려주면 **가입된 이메일을 찾아내는 수단**이 됩니다.

### 8.4 주요 업무 에러 코드

| status | code | 상황 |
|---|---|---|
| 409 | `TWIN_NOT_READY` | Twin 생성 전에 계산 요청 |
| 409 | `SCENARIO_DRAFT_LIMIT_EXCEEDED` | 시나리오 초안 6개 초과 |
| 409 | `SIMULATION_ALREADY_RUNNING` | 동일 시나리오 중복 실행 |
| 409 | `DUPLICATE_IMPORT` | 동일 파일 재업로드 |
| 422 | `INCOMPLETE_CARD_EXISTS` | 필수값 미확정 카드 존재 |
| 422 | `CARD_LOCKED` | 잠긴 카드 이동·변경 시도 |
| 422 | `SEARCH_SPACE_TOO_LARGE` | 탐색 조합 상한 초과 |
| 422 | `FILE_COLUMN_MISSING` | 업로드 파일 필수 열 누락 |
| 422 | `PREVIEW_RESULT_NOT_SAVABLE` | 미리보기 결과로 저장 시도 |
| 502 | `AI_SCHEMA_ERROR` | AI 구조화 2회 실패 → 수동 편집 전환 |
| 503 | `AI_UNAVAILABLE` | AI 장애. **직접 카드 편집 경로는 유지** |

> AI 가 죽어도 서비스가 멈추지 않습니다. AI 는 구조화를 **도와주는** 것이지
> 없으면 아무것도 못 하는 필수 경로가 아닙니다.

---

## 9. 비동기 처리 (202 + Job 폴링)

동기화 · 파일 Import · Twin 생성 · Simulation · 탐색 · 재평가 · 백테스트에 적용합니다.

```text
POST .../simulations              → 202 { jobId, statusUrl }
GET  .../jobs/{jobId}             → 200 { status: "RUNNING", progress: 45 }   ← 2초 간격
GET  .../jobs/{jobId}             → 200 { status: "SUCCEEDED", resultRef }
GET  .../simulation-results/{id}  → 200 결과
```

| 규칙 | 내용 |
|---|---|
| 중복 요청 | 동일 `Idempotency-Key` 는 새 Job 생성 없이 기존 Job 을 200 으로 반환 |
| 새로고침 복원 | `GET .../jobs?status=QUEUED,RUNNING` 으로 진행 중 Job 복원 |
| 실행 중 데이터 변경 | 시작 시점 버전으로 완료하고 `staleTwin: true` 로 재실행 안내 |
| 실패 재시도 | `retryable: true` 인 Job 만 `/retry` 호출 가능. **중복 거래를 만들지 않음** |

### 레코드 생성 전 상태 조회는 404 가 아니라 QUEUED

Edge 가 `202` 를 돌려준 직후 Scenario 가 아직 이벤트를 소비하지 않았을 수 있습니다.
이때 404 를 주면 화면은 "없는 작업"으로 처리하는데 **사실 접수는 됐습니다.**

```
GET /jobs/{jobId}  →  200 { status: "QUEUED" }
```

### 편집기 미리보기만 예외로 동기 처리

`/preview` 는 동기입니다. 결과에 `resultKind: "PREVIEW"` 가 붙고
**저장·비교·알림 판정에는 쓰지 않습니다** (BR-016).

---

## 10. 공통 Enum

**화면 · API · DB 가 같은 문자열을 씁니다.** 여기서 어긋나면 3계층을 동시에 고쳐야 합니다.

| 구분 | 값 |
|---|---|
| 현금흐름 상태 | `OBSERVED`(실제) \| `EXPECTED`(정산 예정) \| `PLANNED`(사용자 예정) \| `SCENARIO`(가정) |
| 데이터 소스 상태 | `CONNECTING` \| `CONNECTED` \| `PARTIAL` \| `FAILED` \| `DISCONNECTED` |
| Job 상태 | `QUEUED` \| `RUNNING` \| `SUCCEEDED` \| `FAILED` \| `CANCELLED` |
| 시나리오 상태 | `DRAFT` \| `SAVED` \| `ACTIVE` \| `ARCHIVED` |
| 반복 후보 상태 | `DETECTED` \| `CONFIRMED` \| `MODIFIED` \| `EXCLUDED` |
| 결과 종류 | `PREVIEW` \| `FINAL` \| `REEVALUATED` \| `BACKTEST` |
| 알림 심각도 | `INFO` \| `WARNING` \| `CRITICAL` |
| 로그인 제공자 | `LOCAL` \| `TOSS` \| `KAKAO` |
| 로그인 수단 상태 | `ACTIVE` \| `UNLINKED` |
| 본인인증 상태 | `READY` \| `VERIFIED` \| `FAILED` \| `EXPIRED` |

> DB 에도 `CHECK` 제약으로 같은 값이 걸려 있습니다.
> 예: `ck_auth_identity_provider CHECK (provider IN ('LOCAL', 'TOSS', 'KAKAO'))`
> 값을 추가하려면 **API · 화면 · DB 마이그레이션을 함께** 바꿔야 합니다.

### 시나리오 상태 전이

사업장에 `ACTIVE` 는 **최대 1개**만 존재합니다.

```text
DRAFT ──저장──> SAVED ──활성 선택──> ACTIVE ──새 활성 선택──> SAVED
                  │                                  │
                  └──────── 보관 ────────> ARCHIVED <─┘
```

> 새 ERD 에서 시나리오가 **매장(Store) 단위**가 됐습니다.
> "사업장에 ACTIVE 1개"인지 "매장마다 ACTIVE 1개"인지 확인이 필요합니다 (BR-017 재해석).

---

## 11. 구현 시 반드시 지킬 것

요구사항 정의서의 핵심 업무 규칙 중 **API 응답에 직접 드러나는 것**만 뽑았습니다.

| No | 규칙 | 근거 |
|---|---|---|
| 1 | 금융 숫자의 최종 기준은 Simulation Engine. **AI 응답에는 금액 필드를 두지 않고 결과 ID 만 참조** | BR-013 |
| 2 | 모든 금액은 원 단위 정수. 소수점·문자열 금액 금지 | FR-NORM-003 |
| 3 | Cash Gap(잔액 0원 미만)과 최소 유지 잔액 위반은 **다른 상태**. `firstCashGapAt` / `firstReserveBreachAt` 를 끝까지 분리 | BR-005, BR-006 |
| 4 | **양수 잔액을 "부족"으로 표시하지 않음** | FR-RES-014 |
| 5 | POS 매출을 계좌 현금 유입으로 합산하지 않음 | BR-001 |
| 6 | PREVIEW 결과는 저장·비교·알림 판정에 사용 불가 | BR-016 |
| 7 | 이메일·이름·전화번호 일치만으로 계정을 자동 병합하지 않음. **CI 일치 + 사용자 동의 모두** 필요 | BR-025, BR-026 |
| 8 | 유효 대안이 없으면 임의 Rescue Plan 을 생성하지 않고 불가능 사유를 반환 | BR-014 |
| 9 | 계좌번호는 항상 마스킹. 외부 토큰·비밀번호 원문은 응답·로그 어디에도 남기지 않음 | NFR-006, NFR-008 |
| 10 | **CI 는 어떤 응답에도 노출하지 않음** | NFR-032 |

### 백엔드에서 이미 강제되는 것

3번은 코드 수준에서 이미 분리돼 있습니다. `CashGap` 과 `ReserveBreach` 가 **다른 클래스**이고,
합치려 하면 컴파일이 안 됩니다. DTO 로 내릴 때도 두 필드를 따로 유지해야 합니다.

2번도 `Money` VO 가 `long` 하나만 들고 있어서 실수 타입이 섞일 수 없습니다.
**응답 DTO 에서 `double` 로 바꾸지 않도록** 주의합니다.

---

## 12. 성능 · 용량 목표

| 대상 | 목표 | 제한 |
|---|---|---|
| 일반 조회 API | P95 2초 이내 | 사용자당 120 req/min |
| Simulation | 후보 1,000개 이하 10초 이내 | 사업장당 10 req/min |
| Import | 10,000행 이하 30초 이내 | 파일 20MB |
| AI 구조화 | 15초 타임아웃 | 사업장당 20 req/min |

Rate limit 초과 시 `429 RATE_LIMITED` + `Retry-After` 헤더를 반환합니다.

---

## 13. 구현 현황

| 항목 | 상태 | 위치 (`{서비스}/common/...`) |
|---|---|---|
| `ApiPaths` (`/api/v1`, `/internal`) | ✅ | `api/ApiPaths.java` |
| `PublicId` + `Prefix` (18종) | ✅ | `api/PublicId.java` |
| `PageResponse` (`page` 객체) | ✅ | `api/PageResponse.java` |
| `ErrorResponse` (6필드) | ✅ | `error/ErrorResponse.java` |
| `ErrorCode` (28종) | ✅ | `error/ErrorCode.java` |
| `BusinessException` | ✅ | `error/BusinessException.java` |
| `GlobalExceptionHandler` | ✅ | `error/GlobalExceptionHandler.java` |
| `RequestIdFilter` (`X-Request-Id`) | ✅ | `web/RequestIdFilter.java` |
| `Idempotency-Key` | 🔶 Job 접수만 | `edge/job/` |
| `ETag` / `If-Match` | ❌ | — |
| Rate limit (`429`) | ❌ | — |
| 공통 Enum 클래스 | 🔶 `JobStatus` 만 | `scenario/run/domain/` |

**4개 서비스 전부에 같은 사본**이 있습니다. 서비스 간 공유 모듈을 만들지 않기 때문입니다
(만들면 독립 배포라는 분리 이유가 컴파일 의존성으로 다시 붙습니다).

### 쓰는 법

```java
// 업무 규칙 위반 — Controller 에서 try-catch 하지 않는다
throw new BusinessException(ErrorCode.INCOMPLETE_CARD_EXISTS,
        List.of(ErrorResponse.FieldError.of("monthlySalary", "필수값 누락")));

// 자원 없음 — 타 사업장 것도 403 이 아니라 404 다
throw BusinessException.notFound();

// 목록 응답
return PageResponse.of(items, page, size, total);
```

`ResponseStatusException` 을 직접 쓰지 않습니다. 그러면 오류 코드가 문자열로 흩어지고
클라이언트가 분기할 목록을 만들 수 없습니다.

### 검증된 것

`PublicIdTest` 27개, `GlobalExceptionHandlerTest` 12개가 확인합니다.

| 확인 | 왜 |
|---|---|
| 모든 오류가 같은 6필드로 나온다 | 형식이 갈리면 프론트가 API 마다 다르게 처리해야 한다 |
| `details` 는 없어도 **빈 배열** | `null` 이면 클라이언트가 매번 확인해야 한다 |
| 400 과 422 를 구분한다 | 파싱 실패 vs 업무 규칙 위반 |
| 식별자 형식 오류는 **404 가 아니라 400** | "없는 자원"이 아니라 "잘못된 요청" |
| **비밀번호가 응답에 안 담긴다** | 검증 실패 응답에 보낸 값을 그대로 주면 로그·화면에 남는다 |
| 500 에 내부 예외 메시지가 없다 | 테이블명·경로가 새어 나간다 |
| `X-Request-Id` 가 헤더와 본문에 함께 | 문의가 들어오면 이 값으로 로그를 찾는다 |
| 개행이 섞인 `X-Request-Id` 는 거부 | 로그 위조(log injection) 방지 |
| 접두어가 서로 겹치지 않는다 | 겹치면 `startsWith` 로 리소스를 구분할 수 없다 |
| 같은 밀리초 안에서 순서를 보장하지 않는다 | 단조 증가면 다음 ID 를 추측할 수 있다 |

### 남은 것

`ETag`/`If-Match` 와 Rate limit 은 **실제 수정 API 가 생길 때** 붙이는 게 낫습니다.
지금 만들면 쓰는 곳이 없어 검증할 수 없습니다.

---

## 참고 문서

| 문서 | 내용 |
|---|---|
| `docs/요구사항 정의서.md` | FR/NFR/BR 원문 |
| `docs/event-contract.md` | Kafka Event 규약 (서비스 간 통신) |
| `docs/schema-ownership.md` | 테이블 소유권 |
| Git 브랜치·MR 컨벤션 | API 변경 시 Breaking Change 처리 |
| Flyway 사용 가이드 | DB 변경 규칙 |
