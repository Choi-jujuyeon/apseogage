# Internal — Auth Service

> 제공: Auth Service (**최주연**) · 소비: Gateway
>
> 호출 규약은 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest)을 따른다.

| ID | 용도 | 공개 계약 | 소비자 | 상태 |
|---|---|---|---|---|
| `AUTH-I01` | 권한 캐시 miss 채우기 | — | Gateway | **미작성** |
| `AUTH-I02` | 이메일 중복 확인 | `AUTH-01` | Gateway | `READY` |
| `AUTH-I03` | 이메일 회원가입 | `AUTH-02` | Gateway | `READY` |
| `AUTH-I04` | 이메일 로그인 | `AUTH-03` | Gateway | `READY` |
| `AUTH-I05` | 토큰 재발급 | `AUTH-05` | Gateway | `READY` |
| `AUTH-I06` | 로그아웃 | `AUTH-07` | Gateway | `READY` |
| `AUTH-I07` | 재설정 메일 요청 | `AUTH-13` | Gateway | `READY` |
| `AUTH-I08` | 재설정 확정 | `AUTH-14` | Gateway | `READY` |
| `AUTH-I09` | 소셜 로그인 | `AUTH-04` | Gateway | `READY` |

> `AUTH-I01`은 아직 골격이다. 소비자(Gateway)가 무엇을 필요로 하는지만 적혀 있고 필드·경로가 정해지지 않았다.
> `AUTH-I02`~`I08`은 [S15P21A308-331](https://ssafy.atlassian.net/browse/S15P21A308-331)에서,
> `AUTH-I09`는 [S15P21A308-332](https://ssafy.atlassian.net/browse/S15P21A308-332)에서 구현했다.

---

## [AUTH-I09] 소셜 로그인

> 상태: `READY` · 구현: [S15P21A308-332](https://ssafy.atlassian.net/browse/S15P21A308-332) ·
> Spec: [소셜 로그인](../../specs/2026-09-11-social-login-auth04.md)

| ID | Method | 경로 | 성공 |
|---|---|---|---|
| `AUTH-I09` | `POST` | `/internal/auth/social/login` | `200` (최초 로그인도 `200`) |

요청·응답 본문은 [공개 계약](../endpoints/auth.md)의 `AUTH-04`와 같고, 아래만 다르다.

- **문맥 헤더를 받지 않는다.** 로그인 전이라 사용자 문맥이 없다 (§13.3).
  `X-Request-Id`·`X-Internal-Caller: gateway`는 `AUTH-I02`~`I08`과 같이 필수다.
- **`Idempotency-Key`를 받지 않는다.** 계약에 없고, 같은 요청을 다시 보내도 같은
  `(provider, providerUserId)`가 같은 사용자로 수렴한다.
- 응답에 `user.businessId`·`onboardingStep`이 없다. `AUTH-I03`·`I04`와 같은 이유다.
- Auth가 제공자를 **서버에서** 호출해 계정을 확인한다. Client가 준 인가 코드만 믿고
  세션을 열지 않는다.

### 오류

| status | code | 상황 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 미지원 `provider`(`LOCAL` 포함), `authorizationCode`·`redirectUri` 누락 |
| `401` | `SOCIAL_AUTH_FAILED` | 제공자가 인가 코드를 거절(4xx) |
| `502` | `SOCIAL_PROVIDER_UNAVAILABLE` | 제공자 장애·타임아웃, 또는 그 제공자가 아직 미연동 |

`502`는 **그 제공자의 Client ID/Secret이 비어 있을 때도** 난다. 한쪽만 발급받은 상태에서
서비스가 아예 뜨지 못하면 안 되므로 기동을 막지 않고 요청 시점에 거절한다.

어느 오류든 **사용자·`AuthIdentity`를 만들지 않는다.**

---

## [AUTH-I02] ~ [AUTH-I08] 자체 계정 인증

> 상태: `READY` · 구현: [S15P21A308-331](https://ssafy.atlassian.net/browse/S15P21A308-331) ·
> Spec: [자체 계정 인증 기반](../../specs/2026-09-09-local-auth-foundation.md)

Gateway가 공개 `/api/v1/auth/**`를 받아 아래 경로로 넘긴다. 요청·응답 본문은
[공개 계약](../endpoints/auth.md)의 `AUTH-01`·`02`·`03`·`05`·`07`·`13`·`14`와 같다.

| ID | Method | 경로 | 성공 |
|---|---|---|---|
| `AUTH-I02` | `GET` | `/internal/auth/email-availability?email=` | `200` |
| `AUTH-I03` | `POST` | `/internal/auth/signup` | `201` · 동일 요청 재시도면 `200` |
| `AUTH-I04` | `POST` | `/internal/auth/login` | `200` |
| `AUTH-I05` | `POST` | `/internal/auth/token/refresh` | `200` |
| `AUTH-I06` | `POST` | `/internal/auth/logout` | `204` |
| `AUTH-I07` | `POST` | `/internal/auth/password-reset-requests` | `202` |
| `AUTH-I08` | `POST` | `/internal/auth/password-resets` | `204` |

### 문맥 헤더

**`X-User-Id`·`X-Business-Id`·`X-Store-Id`를 받지 않는다.** 전부 사용자 문맥이 아직 없거나
문맥 자체가 조회 대상인 호출이다 (§13.3). `X-Request-Id`·`X-Internal-Caller`는 필수다.
이 계약의 소비자는 Gateway 하나이므로 `X-Internal-Caller` 값은 `gateway`여야 한다. 누락·공백·
다른 호출자 값은 Controller에 진입시키지 않고 `401 UNAUTHORIZED`로 거절한다.

`AUTH-I03`은 Gateway가 받은 UUID 형식의 `Idempotency-Key`를 그대로 전달해야 한다.
Gateway는 헤더의 존재와 형식을 검사하고, Auth Service는 같은 키의 동시 요청을 DB에서
직렬화해 실제 사용자 중복 생성을 막는다. 같은 키와 같은 본문을 다시 보내면 기존 사용자의
새 Token 쌍을 `200`으로 반환하고, 같은 키에 다른 본문이면 `409 IDEMPOTENCY_KEY_REUSED`다.
Token 원문은 멱등성 테이블에 저장하지 않는다.
재시도에서도 현재 LOCAL 자격증명을 사용자 잠금 안에서 다시 검증한다. 가입 후 비밀번호가
변경됐거나 로그인 수단이 더 이상 유효하지 않으면 과거 가입 본문으로 새 세션을 발급하지 않고
`409 IDEMPOTENCY_KEY_REUSED`로 거절한다.

`AUTH-I06` 로그아웃은 공개 계약이 `Authorization`을 요구하지만, 끊을 대상은 본문의
`refreshToken`이 정한다. Refresh Token 자체가 그 세션의 자격증명이므로 사용자 헤더가 없어도
대상이 정해지고, Gateway는 Access Token 검증만 하고 넘긴다.

### 공개 계약과 다른 점

- **응답에 `user.businessId`와 `onboardingStep`이 없다.** 대표 사업장은 사업장 조회·선택
  (`S15P21A308-333`)이, 온보딩 단계는 Financial Service의 데이터 연결 상태를 봐야 하므로
  그 연동이 채운다. **Gateway가 이 두 필드를 채워 공개 응답을 완성해야 한다.**
- `AUTH-I03`은 `Location`을 반환하지 않는다. 가입 직후 조회 가능한 공개 사용자 자원 URI가
  확정되지 않았기 때문이다. 존재하지 않는 사업장 URI를 만들지 않으며, 사용자 조회 API가
  확정되기 전에는 Gateway도 `Location`을 합성하지 않는다.
- `AUTH-I07`은 계정이 있든 없든 **완전히 같은 202 본문**을 준다. `Location`도 주지 않는다.
  발급된 Token 원문은 응답에 넣지 않고, 메일 발송 연동(`S15P21A308-416`)이 들어오면 그쪽으로 넘긴다.
  **그때까지 사용자는 재설정 링크를 받지 못한다.**
- 요청 제한(`RATE_LIMITED`)은 Redis가 필요해 `S15P21A308-230` 이후다.

### 오류

공개 API와 같은 형식·같은 `ErrorCode`를 쓴다 (§13.4). Gateway는 그대로 전달한다.

---

## [AUTH-I01] 권한 조회 (미작성)

### 소비자가 필요로 하는 것

Gateway가 Ownership을 판정할 때 **Redis 권한 캐시가 miss면 Auth에 묻는다.**

```
CLAUDE.md §5   Gateway 의 Ownership 판정: JWT claim + Redis 권한 캐시(read-only),
               miss 시 Auth Internal REST
CLAUDE.md §5   캐시 miss 를 DB 로 fallback 하지 않는다
CLAUDE.md §5   Redis·Auth 동시 장애 시 fail-closed(5xx)
```

| 항목 | 소비자 요구 |
|---|---|
| 입력 | `userId` (JWT `sub`에서 나온 값) |
| 출력 | 그 사용자가 접근할 수 있는 `businessId` 목록과 각 사업장의 `storeId` 목록, 역할. Simulation 접수 소비자는 선택 사업장의 서버 소유 `minimumReserveAmount`도 필요하며 구체 응답 위치는 Auth 소유자 검토로 확정 |
| 타임아웃 | **1초.** 모든 요청 경로에 있으므로 여기서 늦어지면 전체가 늦어진다 (§13.5) |
| 실패 시 | Gateway는 **fail-closed.** `5xx`를 반환하고 요청을 통과시키지 않는다 |
| 캐시 | Auth가 **권한 캐시의 유일한 writer**다 (`NFR-011`). Gateway는 read-only |

### 결정해야 할 것

1. **응답 형태** — 사용자의 전체 권한을 한 번에 주는가, 특정 `businessId` 하나만 확인하는가
   - 전체: 캐시 채우기에 적합. 사업장이 많으면 응답이 커진다
   - 단건: 응답이 작다. 여러 사업장을 순회하면 호출이 늘어난다
2. **캐시 TTL과 무효화** — 권한이 바뀌었을 때 Gateway의 캐시를 어떻게 지우는가 (Kafka 이벤트? TTL만?)
3. **`X-User-Id` 헤더 없이 부르는 경로인지** — 이 호출은 사용자 문맥 자체가 조회 대상이다 (§13.3)
4. **Simulation 접수 설정 전달 방식** — `AUTH-I01` 단건 권한 응답에 `minimumReserveAmount`를 포함할지 별도 Auth 내부 조회로 분리할지. 어느 방식이든 Gateway가 확인한 값을 Simulation 접수 Snapshot에 고정하고 외부 Client 값이나 0원 기본값은 사용하지 않는다.

### 골격만 남긴 이유

`core` 스키마는 Auth가 소유하고 권한 모델은 최주연 영역이다. 제가 형태를 정하면 실제 스키마와 어긋날 가능성이 높고, 그 어긋남이 인증 경로에 생기면 **fail-closed로 전체가 막힌다.**

**Gateway의 Ownership 실배선이 이 계약을 기다린다.**
