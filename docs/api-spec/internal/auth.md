# Internal — Auth Service

> 제공: Auth Service (**최주연**) · 소비: Gateway
>
> 호출 규약은 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest)을 따른다.

> [!WARNING]
> **이 파일은 골격이다.** 소비자(Gateway)가 무엇을 필요로 하는지만 적혀 있다.
> 실제 계약은 `core` 스키마 소유자인 **최주연**이 채운다.
>
> 아래 요구는 CLAUDE.md·`NFR`에서 읽어낸 것이고, 필드·경로·형태는 정해지지 않았다.

| ID | 용도 | 소비자 | 상태 |
|---|---|---|---|
| `AUTH-I01` | 권한 캐시 miss 채우기 | Gateway | **미작성** |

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
