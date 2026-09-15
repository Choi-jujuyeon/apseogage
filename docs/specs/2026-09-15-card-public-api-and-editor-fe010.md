# CARD-01~05 공개 API 배선 · FE-010 카드·복수 효과·잠금·타임라인 편집기 구현

작성일: 2026-09-15
Jira: S15P21A308-300 (Sprint 3) — FE-010
백엔드 배선분: **별도 이슈로 분리한다 (2026-09-15 결정 ①)** — `[BE] CARD-01~08 공개 API 및 Gateway 라우팅 구현`.
FE-010 은 그 이슈를 **선행**으로 두고 화면·상태·REST 어댑터 소비자 역할만 갖는다.
MR 범위와 테스트가 섞이지 않도록 §구현 범위 1~2(백엔드)와 3(FE)을 **다른 MR 로 낸다.**

근거 Requirement:
- FR-SCN-003 (고정 조건·추천 가능 시점 범위·선호·제외를 구분해 입력)
- FR-SCN-004 (필수값 누락 시 누락 항목과 입력 방법을 안내 · 미완성으로 Simulation 실행 금지)
- FR-SCN-006 (직접 구성한 카드·효과를 수정·저장·취소 · 저장하지 않은 변경으로 실행하지 않음)
- FR-SCN-007 (카테고리·검색 기반 라이브러리 또는 사용자 정의로 복수 카드 선택·금액 입력)
- FR-SCN-009 (카드 삭제·비활성 · 비활성 카드는 계산에서 제외)
- FR-SCN-013 (사용자 정의 카드 생성)
- FR-SCN-014 (켠 나비효과의 단일 비율과 적용 기간을 사용자가 직접 확정 · AI 자동 수치 입력 없음)
- FR-SCN-015 (한 번에 하나의 계획 초안 · 다른 계획의 카드·잠금·타임라인이 섞이지 않음)
- FR-SCN-016 (초안 이름 변경·전환·임시 저장 · 편집 세션 메모와 영속 초안을 구분)
- FR-SCN-017 (카드 잠금 — 자동 배치·탐색에서 변경되지 않음)
- FR-SCN-020 (한 카드 안에서 직접 효과와 나비효과를 구분해 금액·비율·분모·기간 기준·출처·켜짐 상태를 저장)
- FR-SCN-026 (카드·금액 → 회차 시작 월·기간 → 운영 유형 → 배치·나비효과 편집 → 결과의 5단계)
- FR-SIM-021 (편집기 상단 12개월 예상 월말 잔액·목표선·최저 잔액·목표 미달·잠금을 `PREVIEW` 로 표시)
- NFR-034 (요청·응답·로그에 불필요한 개인정보를 남기지 않음)

관련 API:
- `CARD-01` 기본 카드 프리셋 조회 · `CARD-02` 카드 추가 · `CARD-03` 카드 수정·비활성·잠금 · `CARD-04` 카드 삭제 · `CARD-05` 탐색 정책 수정 (`docs/api-spec/endpoints/card.md`, 모두 상태 `REVIEW`) — **이 작업이 공개 경로를 신설 배선한다.** 계약 자체는 바꾸지 않는다
- `CARD-06` 운영 유형 적용·자동 배치 · `CARD-07` 타임라인 실행 월 편집 · `CARD-08` 편집기 미리보기 — **내부 Controller 는 이미 있다.** 이 작업은 Gateway 공개 경로만 얹는다
- `CARD-09` 저장 전 영향 요약 — 레인 A(`docs/specs/2026-09-15-ai002-card-impact-summary.md`)가 담당한다. FE 는 소비만 한다

관련 Event:
- 없음 (카드 편집은 동기 저장이다. Job 접수는 `CARD-06`·`SIM-01` 경로이며 이 작업 범위 밖)

이전 Spec:
- `docs/specs/2026-09-15-rec-gateway-routing.md` (`S15P21A308-438` — REC-01~03 Gateway 공개 라우팅. **이 Spec 의 Gateway 부분은 이것을 복제한다**)
- `docs/specs/2026-09-14-be032-operating-policy-and-card-schedule-storage.md` (BE-032 — `scheduleMode`·실행 월·OperatingPolicy 저장)
- `docs/specs/2026-09-14-be044-editor-preview-and-result-kind.md` (BE-044 — `CARD-08` Preview 계산·`previewStatus`·`inputVersion`. **이 Spec은 그 결정을 따르고 바꾸지 않는다**)
- `docs/specs/2026-09-15-ai002-card-impact-summary.md` (레인 A — 같은 카드 입력 모델을 공유한다)

요구사항과 차이:
- **내부 호출 문맥 전달 방식의 편차가 정리됐다 (2026-09-15 결정 ②).** `common.md §13.2` 는 `X-Business-Id`·`X-Store-Id` **헤더**를 규정한다. `docs/api-spec/internal/simulation.md` 는 `InternalSimulationJobController` 의 `@RequestParam businessId` 를 "알려진 편차"로 적고 결정을 열어 뒀다. **정본(`common.md §13.2`)을 따른다.** 다만 실제 코드를 보면 CARD 계열의 편차는 작다 — `CARD-07`(`InternalTimelineController`)·`CARD-08`(`InternalScenarioPreviewController`)은 **이미 `InternalContext` 헤더 방식**이고, 쿼리 파라미터는 `OptimizationResultController` 쪽이며, `CARD-06`(`OperatingProfileController`)만 `businessId` 를 **요청 본문 필드**로 받는다. 신규 `CARD-01~05` 는 헤더, `CARD-06` 본문 계약은 이번 범위에서 유지, 전면 통일은 별도 이슈. §핵심 설계 2

API 변경 여부:
- 있음 — 공개 경로 신설 배선과 `internal/simulation.md` 에 CARD 내부 계약 추가. `endpoints/card.md` 의 CARD-01~08 **외부 계약은 변경하지 않는다**

Event Contract 변경 여부:
- 없음

---

## 목표

카드 편집기가 Mock 이 아니라 **실제 서버**를 보고 동작하게 만든다.

지금 상태는 한쪽으로만 완성돼 있다 — `CardStorageService`·`CardPresetService`·`CardValidationService`·
`ScenarioPreviewService` 와 `simulation` 스키마의 카드 테이블은 **다 있는데 공개 HTTP 표면이 없다.**
`CardStorageService` 자신이 그렇게 적어 뒀다: *"BE-029 internal use cases. Caller must already
possess verified Auth/Gateway scope; **no public route is registered**."*
`internal/simulation.md` 도 *"Gateway 프록시는 아직 없다"* 를 명시해 뒀다.

이 작업이 그 표면을 만들고, 그 위에 5단계 편집기를 얹는다.

## 구현 범위

### 1. Scenario(`simulation-service`) 내부 Controller — CARD-01~05

이미 있는 응용 서비스를 HTTP 로 노출하기만 한다. **응용·도메인 로직을 새로 쓰지 않는다.**

| CARD | 기존 응용 서비스 | 신설 내부 경로 |
|---|---|---|
| `CARD-01` 프리셋 조회 | `CardPresetService.list` | `GET /internal/card-presets` |
| `CARD-02` 카드 추가 | `CardStorageService.add` | `POST /internal/scenarios/{scenarioId}/cards` |
| `CARD-03` 수정·비활성·잠금 | `CardStorageService.update` | `PATCH /internal/scenarios/{scenarioId}/cards/{cardId}` |
| `CARD-04` 삭제 | `CardStorageService.delete` | `DELETE /internal/scenarios/{scenarioId}/cards/{cardId}` |
| `CARD-05` 탐색 정책 수정 | (BE-032 저장 계층) | `PUT /internal/scenarios/{scenarioId}/search-policy` |

`/internal/scenarios` 는 `InternalTimelineController`(CARD-07)·`InternalScenarioPreviewController`
(CARD-08)가 이미 쓰는 접두사다. **같은 접두사에 붙인다.**

다섯 Controller 모두 시그니처에 `InternalContext` 를 받아 문맥을 헤더로 얻는다(§핵심 설계 2).
`CardStorageService.Scope(userId, businessId, storeId)` 는 그 값으로 만든다.

### 2. Gateway 공개 라우트 — CARD-01~08

| CARD | 공개 경로 | Ownership |
|---|---|---|
| `CARD-01` | `GET /api/v1/card-presets` | 인증만. 사업장을 지목하지 않는다 |
| `CARD-02` | `POST /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards` | 사업장 + 매장 |
| `CARD-03` | `PATCH .../cards/{cardId}` | 사업장 + 매장 |
| `CARD-04` | `DELETE .../cards/{cardId}` | 사업장 + 매장 |
| `CARD-05` | `PUT .../search-policy` | 사업장 + 매장 |
| `CARD-06` | `POST .../operating-profile` | 사업장 + 매장 |
| `CARD-07` | `PATCH .../timeline` | 사업장 + 매장 |
| `CARD-08` | `POST .../preview` | 사업장 + 매장 |

### 2-1. `InternalRestSupport` 추출 (결정 ③)

`gateway/common/web/InternalRestSupport` 에 `client(...)` · `mapped(...)` · `publicMessage(...)` ·
`publicValidationDetails(...)` 를 옮기고, `RestRecurringCandidateClient`(438)와 신설 `RestCardClient`
둘이 쓴다. `Scope` · 헤더 조립 · `PUBLIC_*_ERRORS` · 경로 검증은 각 클라이언트에 남는다.
상세와 조건은 §결정 기록 ③.

### 3. FE-010 — 카드·복수 효과·잠금·타임라인 편집기

- `scenario-editor.tsx`(현재 230줄)를 실제 API 어댑터 위로 올린다
- 5단계 진행(FR-SCN-026): 카드·금액 → 회차 시작 월·기간 → 운영 유형 → 배치·나비효과 편집 → 결과
- 한 카드 안에서 **직접 효과와 나비효과를 시각적으로 구분**하고 각각의 금액·비율·분모·기간 기준·출처·켜짐 상태를 보존한다(FR-SCN-020)
- 잠금 토글(FR-SCN-017), 비활성(FR-SCN-009), 필수값 누락 안내(FR-SCN-004)
- 편집기 상단 12개월 예상 월말 잔액 그래프 — `CARD-08` 응답의 `monthly[].endingBalance` 를 쓴다(FR-SIM-021)
- `openapi` 재생성으로 `schema.d.ts` 갱신

## 제외 범위

- **`CARD-09` 영향 요약** — 레인 A 다. FE 는 붙기만 하고 이 Spec 이 계약을 정하지 않는다
- **`CARD-10` 정성 추천** — 별개 API
- **`CARD-06`·`CARD-07`·`CARD-08` 의 계산·저장 로직** — BE-032·BE-033·BE-044 가 이미 했다. **Gateway 경로만 얹는다**
- **Preview 결과의 저장·TTL·`prv_` 접두사** — BE-044(OQ-046)가 저장하지 않기로 확정했다. **되돌리지 않는다**
- **FE-011(최종 확인 화면)·FE-013(실행 월·운영 유형 선택 화면)** — 이 작업 결과를 받아 시작한다
- **DB Schema 변경** — 카드 테이블은 `V1`·`V2`·`V7`·`V10` 에 이미 있다
- **`common.md §13.2` 헤더 규약 전면 통일** — 결정 ②가 별도 이슈로 넘겼다 (§후속 작업)
- **`RestDeliveryImportClient`(240)의 `InternalRestSupport` 이관** — 결정 ③ 조건 2. 담당자에게 공유만 한다

## 핵심 설계

### 1. Ownership 은 Gateway 에서만 판정한다

`RecurringCandidateGatewayController`(438)가 확립한 방식을 그대로 쓴다 —
`permissions.access(businessId).orElseThrow(notFound)` → `access.storeIds().contains(storeId)` →
`internalStoreIds.get(storeId)` → `Scope(userId, internalBusinessId, internalStoreId, requestId)`.
`DeliveryImportGatewayController.storeScope`(240)도 같은 판정이지만 438 이 더 최근이고
`Scope` 에 `requestId` 까지 싣는다.

```
JWT → GatewayUserContext.permissions(request)   (Redis 권한 캐시 · miss 시 Auth Internal REST)
    → permissions.access(businessId) 비었으면 404
    → access.business().storeIds().contains(storeId) 아니면 404
    → internalStoreIds.get(storeId) 로 내부 숫자 ID 획득
    → Scope 를 내부 호출에 넘긴다
```

- **없는 사업장·매장과 남의 것을 구분하지 않는다.** 둘 다 `404 RESOURCE_NOT_FOUND` 다. `403` 은 존재 여부를 알려 준다
- **Gateway 는 DB 를 보지 않는다.** 캐시 miss 를 DB 로 fallback 하지 않고, Redis·Auth 동시 장애면 fail-closed 로 `5xx` 다 (CLAUDE.md §5)
- **Scenario 내부 Controller 는 Ownership 을 다시 판정하지 않는다.** `CardStorageService.Scope(userId, businessId, storeId)` 를 이미 검증된 값으로 받는다 — 서비스 주석이 요구하는 전제가 그것이다

### 2. 내부 호출 문맥 — 신규는 헤더, 기존 계약은 손대지 않는다 (결정 ②)

```text
신규 CARD-01~05        : X-User-Id · X-Business-Id · X-Store-Id · X-Internal-Caller · X-Request-Id 헤더
기존 CARD-07 · CARD-08 : 이미 헤더(InternalContext). 그대로 부른다
기존 CARD-06           : businessId·storeId·scenarioId 가 요청 본문 필드. 이번 범위에서 바꾸지 않는다
전면 통일              : 별도 마이그레이션 이슈 (쿼리 파라미터는 OptimizationResultController·Job 계열)
```

정본은 `common.md §13.2` 다. **신규 내부 API 에 헤더 이외의 관례를 늘리지 않는다.**
`CARD-06` 의 본문 계약을 같이 바꾸면 이 작업의 MR 에 회귀 위험이 섞이므로 손대지 않고,
`RestCardClient` 는 `CARD-06` 호출에만 본문에 범위를 함께 싣는다. 이 과도기 규칙을
`internal/simulation.md` 에 남긴다.

**처음 적었던 "기존 CARD-06~08 은 쿼리 파라미터 유지"는 틀렸다.** 07·08 은 이미 헤더다.
그 문장대로 클라이언트를 만들면 07·08 을 잘못된 모양으로 부른다.

**필요한 것이 이미 다 있다.** `simulation-service` 의 `common/web/InternalContextResolver` 가
`X-User-Id`·`X-Business-Id`·`X-Store-Id`·`X-Internal-Caller` 를 `InternalContext` 로 해석하고
**누락·형식 오류를 `401` 로 fail-closed** 처리한다. CARD-01~05 Controller 는 시그니처에
`InternalContext` 를 받기만 하면 된다 — 새 해석기를 만들지 않는다.

#### 외부에서 온 동명 헤더는 판정에 닿지 않는다

Gateway 는 들어온 헤더를 **지우는 대신 애초에 복사하지 않는다.** `RestAuthServiceClient.forward`
가 나갈 헤더를 직접 만들고, 문맥은 `토큰 → PermissionLookup → 내부 숫자 ID` 로만 생긴다.
**제거 목록을 두면 새 헤더가 늘 때 빠뜨리지만, 화이트리스트는 빠뜨릴 자리가 없다.**

CARD 용 내부 클라이언트(`RestCardClient`)는 **`RestRecurringCandidateClient`(438)를 복제한다** —
`exchange(...)` 가 `X-Internal-Caller: gateway-api` · `X-User-Id` · `X-Business-Id` · `X-Store-Id` ·
`X-Request-Id` 다섯을 `Scope` 값으로만 조립한다. 요청에서 헤더를 복사하는 코드를 쓰지 않는다.
타임아웃도 그대로다 — connect 5s · read 15s · bulk read 30s. 4xx 는 `PUBLIC_*_ERRORS` 화이트리스트에
있는 코드만 통과시키고 `VALIDATION_ERROR` 에만 메시지·정제된 `details` 를 싣는다.
이것이 `X-Business-Id` 를 신뢰 가능하게 만드는 유일한 근거다.

#### ⚠ `ContextHeaderSpoofingTest` 는 **깨지지 않는다** — 그래서 직접 넓혀야 한다

`gateway-api` 의 `ContextHeaderSpoofingTest`(OQ-013 · `S15P21A308-418`)에 이런 주석이 있다.

> `X-Business-Id`·`X-Store-Id` 는 **아직 어느 내부 호출에도 싣지 않는다. 싣게 되는 날 이
> 테스트가 먼저 깨지도록 지금 고정해 둔다 — 그때가 위험이 생기는 시점이다.**

**이 작업이 그날이다. 그런데 그 테스트는 자동으로 깨지지 않는다.**
`standaloneSetup(new BusinessGatewayController(...))` 로 **BusinessGatewayController 하나만**
엮고, 단언도 `/api/v1/businesses/{businessId}` 경로의 **인바운드** 위조만 본다.
새 `CardGatewayController` 는 이 테스트를 아예 지나가지 않는다.

**즉 주석이 약속한 안전장치가 실제로는 동작하지 않는다.** 아무것도 실패하지 않은 채
주석만 거짓이 된다 — 조용히 틀리는 종류다. 따라서 구현자는:

- 기존 단언을 **지우지 않는다.** 그대로 두고 **CARD 경로용 케이스를 추가한다**
- `CardGatewayController` 를 `standaloneSetup` 에 엮은 케이스에서, 위조 `X-Business-Id`·`X-Store-Id` 를
  실은 요청이 `404` 를 받고 **토큰이 가리키는 사업장으로만** 판정되는지 확인한다
- **나가는 헤더를 직접 검증한다 — 새로 설계하지 않는다.** 438 의
  `RecurringCandidateGatewayTest.listUsesVerifiedScopeAndIgnoresForgedInternalHeaders` 가 이미
  정확히 이 일을 한다: 위조 `X-User-Id`·`X-Business-Id`·`X-Store-Id`=`999` 와 잘못된 `X-Request-Id` 를
  보내고, 실제로 나간 다섯 헤더가 **Gateway 판정값**(`7`·`31`·`41`·`gateway-api`·서버 발급 ID)인지
  단언한다. **그 테스트를 CARD 경로로 옮겨 쓴다**
- 실제 `GatewayAuthenticationFilter` 와 RS256 토큰을 계속 쓴다. 스텁으로 바꾸면
  "토큰이 헤더를 이긴다"를 증명하지 못한다
- 418 의 주석을 현재 사실에 맞게 고친다 — "CARD 경로가 싣는다. 그 경로의 단언은 여기 있다"

**이 지점이 이 작업에서 가장 위험하다.** 빠뜨리면 토큰 없이 헤더만 바꿔 남의 사업장 카드를
조회할 수 있게 되는데, **어떤 테스트도 실패하지 않는다.**

### 3. 버전 충돌 — 낙관적 동시성은 이미 구현돼 있다

`CardStorageService` 의 모든 쓰기 메서드가 `expectedVersion` 을 받는다
(`add` / `update` / `delete` / `applyTimeline`). **새 동시성 기법을 도입하지 않는다.**

| 계층 | 표현 |
|---|---|
| 클라이언트 → Gateway | `If-Match` 헤더 (ETag) |
| Gateway → Scenario | `expectedVersion` |
| 불일치 | `409 VERSION_CONFLICT` |

FE 는 `409` 를 **에러 토스트로 끝내지 않는다.** 최신 스냅샷을 다시 읽어 사용자의 미저장 입력과
나란히 보여 준다 — 편집기에서 충돌은 예외가 아니라 정상 흐름이다.

### 4. 잠금·복수 효과 충돌 응답을 새로 만들지 않는다

`endpoints/card.md` 가 이미 정의한 코드를 그대로 쓴다. **새 코드를 신설하지 않는다.**

| HTTP | code | 조건 |
|---|---|---|
| `409` | `VERSION_CONFLICT` | `If-Match`·기준 버전 충돌 |
| `409` | `IDEMPOTENCY_KEY_REUSED` | 같은 키를 다른 본문에 재사용 (`common.md`) |
| `422` | `CARD_LOCKED` | 잠긴 카드를 자동 이동하려 함 (FR-SCN-017) |
| `422` | `OVERLAPPING_EFFECTS_REQUIRE_CONFIRMATION` | 같은 대상·기간 효과의 확인 없는 합산 (BR-042) |
| `422` | `INVALID_EXECUTION_MONTHS` | 회차 중복·기간 초과·실행 월 규칙 위반 |
| `422` | `LEGACY_CARD_RECONFIRMATION_REQUIRED` | 구형 분모·기간 재확인 필요 |
| `422` | `CARD_LIMIT_EXCEEDED` | 시나리오당 카드 제한 초과 |

**`400` 과 `422` 는 다르다.** 형식이 틀린 금액·분모는 `400` 이고, 일정 미선택 초안은 오류가 아니라
`INCOMPLETE` 카드로 저장되며 `missingFields` 를 돌려준다(CARD-02 처리 규칙). FE 는 이 둘을 다르게
보여 준다 — 미완성은 "아직 안 채웠다"이고 `400` 은 "잘못 채웠다"다.

### 5. `Idempotency-Key` — 생성 POST 에만, 재시도는 기존 응답 재사용

- `CARD-02`(카드 추가)에 **필수**다. 누락은 `400 VALIDATION_ERROR` (`common.md §7·§8`)
- 같은 키 + 같은 본문 재시도 → **기존 카드와 기존 응답을 그대로 돌려준다.** 카드가 둘 생기지 않는다
- 같은 키 + 다른 본문 → `409 IDEMPOTENCY_KEY_REUSED`
- `CARD-03`·`CARD-04`·`CARD-05` 는 `If-Match` 로 충분하다. **멱등 키를 붙이지 않는다** — 대상 자원이 이미 식별돼 있어 중복이 새 자원을 만들지 않는다
- `CARD-08` Preview 는 쓰기가 없다. 멱등 키도 `If-Match` 도 없다

### 6. Preview 의 `STALE → 진행 중 → 최신` 전이는 프런트가 소유한다

BE-044 가 정한 서버 동작은 단순하다 — **서버는 항상 현재 저장된 최신 상태로 계산하고 `200` 을
돌려준다.** `STALE` 은 "네가 말한 기준과 내가 계산한 기준이 다르다"는 **표시일 뿐 오류가 아니다.**
`inputVersion` 은 서버가 **해석하지 않고 그대로 되돌려 준다.**

그래서 전이는 이렇게 된다.

| 화면 상태 | 조건 | 표시 |
|---|---|---|
| 최신 | 응답의 `inputVersion` == 내 현재 `inputVersion`, `previewStatus=READY` | 그래프 적용 |
| 진행 중 | 요청 보냄, 응답 아직 없음 | 직전 그래프를 흐리게 유지. **비우지 않는다** |
| STALE | 입력이 바뀌어 내 `inputVersion` 이 올라감 | 직전 그래프에 "변경됨" 표시 + 재계산 요청 |
| 폐기 | 응답의 `inputVersion` != 내 현재 값 | **적용하지 않고 버린다** |

마지막 줄이 이 설계의 이유다. 카드를 빠르게 여러 번 옮기면 늦게 도착한 과거 응답이 최신 그래프를
덮어쓴다 — 조용히 틀리는 종류다. **`inputVersion` 이 다른 응답은 무조건 버린다.**

`STALE` 이어도 그래프를 지우지 않는다. 편집 중 화면이 빈 상태로 깜빡이면 FR-SIM-021 의
"편집기 상단에 항상 12개월 잔액을 표시"가 깨진다.

### 7. Mock 을 제품 경로에 넣지 않는다

`frontend/src/entities/prototype-data.ts` 는 **프로토타입 화면 전용**이다. FE-010 의 제품 경로는
`schema.d.ts` 로 생성된 타입과 실제 어댑터만 쓴다.

- Gateway 라우트(§구현 범위 2)가 **먼저** 머지된다. 그 뒤에 FE 어댑터를 붙인다
- 라우트가 늦어지면 FE 는 **화면·상태 모델·테스트까지만** 만들고 어댑터를 비워 둔다. `if (import.meta.env.DEV) return fakeCards()` 같은 분기를 제품 코드에 두지 않는다
- 이유: FE-006(`S15P21A308-247`)이 REC/TX 공개 라우트가 0개인 상태에서 화면을 먼저 만들어 재작업이 생겼다. 같은 실수를 반복하지 않는다

## API 영향

| 대상 | 변경 |
|---|---|
| `endpoints/card.md` CARD-01~08 | **외부 계약 변경 없음.** 상태 표기만 구현 반영 |
| `internal/simulation.md` | CARD-01~05 내부 계약 추가(헤더 방식). "Gateway 프록시는 아직 없다" 문단을 **실제 상태로 갱신**. **과도기 규칙 명시** — "CARD-01~05·07·08 은 헤더(`InternalContext`), CARD-06 은 본문 필드 유지, 전면 통일은 별도 이슈" |
| Gateway | 공개 라우트 8개 신설 |
| `frontend/src/shared/api/schema.d.ts` | 재생성 (레인 B 소유 — 레인 A 는 건드리지 않는다) |

## DB 영향

**없음.** 카드 테이블·인덱스는 `V1__init_simulation.sql` · `V2__add_v6_storage_mapping.sql` ·
`V7__card_effect_snapshot_metadata.sql` · `V10__version_scoped_card_identity.sql` 에 이미 있다.
**새 Migration 을 만들지 않는다** — 만들면 지금 경합 중인 `V6` 번호 싸움에 하나를 더 얹게 된다.

## Event 영향

없음. Topic·Producer·Consumer·Outbox 어느 것도 추가하지 않는다.

## 예외 상황

| 상황 | 처리 |
|---|---|
| 인증 실패·만료 | `401 UNAUTHORIZED` |
| 남의 사업장·매장, 없는 사업장·매장 | `404 RESOURCE_NOT_FOUND` (구분하지 않는다) |
| Redis 권한 캐시 miss | Auth Internal REST 조회. **DB fallback 없음** |
| Redis·Auth 동시 장애 | fail-closed `5xx`. 통과시키지 않는다 |
| `Idempotency-Key` 누락 (CARD-02) | `400 VALIDATION_ERROR` |
| 같은 키 재시도 | 기존 카드·응답 재사용. 새로 만들지 않는다 |
| `If-Match` 불일치 | `409 VERSION_CONFLICT`. FE 는 최신 스냅샷을 다시 읽어 나란히 보여 준다 |
| 잠긴 카드 자동 이동 | `422 CARD_LOCKED` |
| 일정 미선택 | 오류가 아니다. `INCOMPLETE` 저장 + `missingFields` |
| 형식이 틀린 금액·분모 | `400`. 미완성과 구분한다 |
| Preview 응답이 뒤늦게 도착 | `inputVersion` 불일치면 **버린다** |
| Scenario 서비스 장애 | 편집기는 저장 실패를 알리고 **미저장 입력을 유지한다.** 입력을 날리지 않는다 |

## 테스트 기준

**정상 흐름 (백엔드)**
- [ ] CARD-02 로 복수 효과(직접 1 + 나비 1) 카드를 저장하고 `scenarioVersion` 이 1 증가한다
- [ ] CARD-03 으로 잠금을 켜면 이후 자동 배치가 그 카드를 옮기지 않는다 (FR-SCN-017)
- [ ] CARD-03 비활성 카드가 Preview 계산에서 제외된다 (FR-SCN-009)
- [ ] CARD-01 프리셋 목록이 카테고리·검색으로 필터된다
- [ ] CARD-08 이 `resultKind=PREVIEW` 와 12개월 `monthly[]` 를 돌려주고 **`simulation_run`·`simulation_result` 행을 만들지 않는다** (BE-044 결정)

**실패 흐름 (백엔드)**
- [ ] 남의 `businessId` → `404`. 없는 `businessId` 와 **응답이 구별되지 않는다**
- [ ] 사업장은 맞고 `storeId` 가 남의 것 → `404`
- [ ] `If-Match` 를 낡은 버전으로 → `409 VERSION_CONFLICT`, 저장되지 않는다
- [ ] 같은 `Idempotency-Key` 2회 → 카드가 **하나만** 생성되고 두 응답이 같다
- [ ] 같은 키 + 다른 본문 → `409 IDEMPOTENCY_KEY_REUSED`
- [ ] 잠긴 카드 자동 이동 → `422 CARD_LOCKED`
- [ ] `Idempotency-Key` 누락 → `400`
- [ ] Redis·Auth 동시 장애 → `5xx`. **통과하지 않는다**

**내부 문맥 헤더 (결정 ②)**
- [ ] CARD-01~05 내부 Controller 가 `X-Business-Id` 누락 시 `401` 로 거절한다 (fail-closed)
- [ ] `X-Internal-Caller` 누락 시 `401`
- [ ] **외부 클라이언트가 보낸 `X-Business-Id` 가 Gateway 의 나가는 헤더에 반영되지 않는다.** 토큰이 가리키는 사업장으로만 판정된다
- [ ] 위조 `X-Business-Id` 로 남의 사업장 카드를 조회하면 `404`
- [ ] `ContextHeaderSpoofingTest` 의 **기존 단언이 그대로 있고**, CARD 경로용 케이스가 **추가**돼 있다 (§핵심 설계 2)
- [ ] `RestCardClient` 가 보낸 `X-Business-Id` 가 **Gateway 판정값**이고 인바운드 헤더 값이 아님을 단언한다
- [ ] CARD-07·08 은 기존 `InternalContext` 헤더 계약으로, CARD-06 은 기존 본문 계약으로 **그대로** 동작한다 (회귀)

**`InternalRestSupport` 단위 (결정 ③) — 새로 둔다**
- [ ] 화이트리스트 밖 코드 → `503 SERVICE_UNAVAILABLE`
- [ ] 코드는 화이트리스트 안인데 HTTP 상태가 그 코드의 상태와 다르다 → `503`
- [ ] `VALIDATION_ERROR` 만 메시지·`details` 를 싣고, 그 외 공개 코드는 표준 문구만
- [ ] 메시지 240자 초과 → 표준 문구로 대체 · details 21건째부터 버림 · field 80자 / reason 240자 초과 항목 폐기
- [ ] `details[].value` 는 어떤 경우에도 응답에 실리지 않는다
- [ ] 빈 `field` 또는 빈 `reason` 항목은 폐기
- [ ] 본문이 JSON 이 아니거나 `code` 가 없는 4xx → `503`. 원문을 되돌려 주지 않는다
- [ ] `RecurringCandidateGatewayTest` 12건이 **수정 없이** 그대로 통과한다 (438 회귀 — 이관이 동작을 바꾸지 않았다는 증거)

**정상 흐름 (FE-010)**
- [ ] 5단계를 순서대로 진행하고 각 단계에서 이전 단계로 돌아가도 입력이 보존된다 (FR-SCN-026)
- [ ] 한 카드 안에서 직접 효과와 나비효과가 구분돼 보이고, 각각의 분모·기간 기준·출처가 저장·복원된다 (FR-SCN-020)
- [ ] 필수값 누락 시 누락 항목과 입력 방법을 안내하고 Simulation 실행 버튼이 막힌다 (FR-SCN-004)
- [ ] 편집기 상단 그래프가 `monthly[].endingBalance` 를 쓴다. `netCashFlow` 를 잔액으로 대신 표시하지 않는다 (FR-SIM-021)

**Edge Case (FE-010)**
- [ ] 카드를 빠르게 3번 옮겨 Preview 요청이 겹칠 때, **늦게 도착한 과거 응답이 최신 그래프를 덮지 않는다**
- [ ] `previewStatus=STALE` 응답에서 그래프를 **비우지 않고** 변경됨 표시만 한다
- [ ] `409 VERSION_CONFLICT` 시 사용자의 미저장 입력이 사라지지 않는다
- [ ] 저장 실패(네트워크 끊김) 후 재시도로 카드가 **둘 생기지 않는다** (같은 `Idempotency-Key` 재사용)
- [ ] 제품 경로 코드에 `prototype-data` import 가 없다 (§핵심 설계 7)

---

## 결정 기록 (2026-09-15)

① **백엔드 배선과 FE 를 별도 이슈로 분리한다.**
`[BE] CARD-01~08 공개 API 및 Gateway 라우팅 구현` 을 신설한다 — 범위는 CARD-01~05 내부 Controller
신설, CARD-01~08 Gateway 공개 라우팅, Gateway Ownership 검증, 내부 호출 계약 테스트. **DB 변경 없음.**
FE-010(300)은 이 이슈를 선행으로 두고 실제 API 연결만 한다.
이유: FE-010 은 화면·상태·어댑터 소비자이고 Controller·라우팅은 백엔드 책임이다. 한 이슈로 합치면
MR 범위와 테스트가 섞인다.

② **신규 CARD-01~05 부터 `X-Business-Id` 헤더를 표준으로 적용한다.**
정본 `common.md §13.2` 를 따르고 신규 내부 API 에 쿼리 파라미터 관례를 늘리지 않는다.
Gateway 가 Ownership 을 검증한 뒤 **신뢰 가능한** 값을 헤더로 넣고, 외부 클라이언트의 동명 헤더는
그대로 전달하지 않는다. `CARD-07`·`08` 은 이미 헤더 방식이라 그대로 부르고, `CARD-06` 의 본문 계약은
이번 범위에서 바꾸지 않는다. 전면 통일은 별도 마이그레이션 이슈다. 상세와 위험은 §핵심 설계 2.

③ **내부 REST 공통 지원을 뺀다 — `gateway/common/web/InternalRestSupport` (2026-09-15).**
소비자가 REC(438) · CARD(이 작업) · CARD-09(레인 A)로 **셋**이 된다. "요청 없는 공통화"가 아니라
세 번째 복제를 막는 일이고, 빼는 대상이 **순수 함수**라 동작 변경 위험이 없다. 범위는 좁게 잡는다.

| 뺀다 (`InternalRestSupport`) | 클라이언트마다 남긴다 |
|---|---|
| `client(baseUrl, connectTimeout, readTimeout)` — `JdkClientHttpRequestFactory` 팩토리 | `Scope` 레코드와 **헤더 조립** — REC 는 `long storeId` 필수, 240 은 `Long storeId` nullable + `forStore()`. 모양이 달라 억지로 합치면 일반화가 앞선다 |
| `mapped(HttpClientErrorException, ObjectMapper, Set<ErrorCode> publicCodes)` — 화이트리스트는 **파라미터**. 화이트리스트 밖 코드 · 상태 불일치 → `503`. `VALIDATION_ERROR` 만 메시지·정제 `details`, 그 외 공개 코드는 표준 문구 | 도메인별 `PUBLIC_*_ERRORS` 집합과 경로 검증(`segment` 정규식) |
| `publicMessage(JsonNode)` · `publicValidationDetails(JsonNode)` — 메시지 240자 · details 20건 · field 80자 · reason 240자 상한. `value` 는 싣지 않는다 | |

조건 셋:
1. **같은 MR 에서 `RestRecurringCandidateClient`(438)도 이 헬퍼로 옮긴다.** 안 옮기면 복제가 그대로 남는다. 438 의 12건 테스트가 동작 보존을 지킨다
2. **`RestDeliveryImportClient`(240)는 건드리지 않는다.** 그쪽 `mapped` 는 화이트리스트 없이 `ErrorCode.valueOf(name)` 에 상태 일치만 보므로, Financial 의 배선 오류 `401` 이 공개 `401` 로 그대로 나가 프런트가 로그아웃한다. 같은 헬퍼로 옮기면 닫히는 구멍이다 — 담당자에게 **공유**한다
3. `gateway/common` 은 Gateway 공통 영역이라 **418 담당자에게 공유**한다. 추가만 하고 기존 것을 바꾸지 않으니 승인 대기가 아니다

헬퍼의 단위 테스트는 **새로 둔다** — REC 테스트에서 옮기지 않는다. REC 테스트는 경로 전체를
지키는 역할이 따로 있다.

## 후속 작업

- **`[BE] 내부 호출 문맥 전달 방식 전면 통일`** (미생성) — `OptimizationResultController`·
  `InternalSimulationJobController` 계열의 쿼리 파라미터와 `CARD-06`(`OperatingProfileController`)의
  본문 범위 필드를 `common.md §13.2` 헤더로 수렴시킨다. 이 Spec 은 과도기 규칙만 남긴다
- FE-011(최종 확인 화면) · FE-013(실행 월·운영 유형 선택 화면) — 이 Spec 의 결과를 받아 시작한다
