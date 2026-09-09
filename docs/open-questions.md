# Open Questions — 결정 기록

> 상위 문서끼리 충돌하거나 결정이 필요한 항목을 여기에 남긴다.
> **임의로 해결하지 않는다.** 기록하고 담당자에게 결정을 요청한다.
>
> 최초 작성: 2026-09-08 · 최종 갱신: 2026-09-09

## 이 문서를 읽는 방법

| 상태 | 의미 | 구현해도 되나 |
|---|---|---|
| `OPEN` | 담당자 결정이 필요하다 | **아니오.** 우회 설계로 진행하고 결정 후 붙인다 |
| `PROVISIONAL` | 판단은 했으나 확정이 아니다 | **조건부.** 추천안대로 진행해도 되지만 확정 사실로 인용하지 않는다 |
| `RESOLVED` | 확정됐다. 근거와 반영 위치가 적혀 있다 | 예 |

> **`PROVISIONAL`을 확정으로 읽지 않는다.** 팀 전원이 AI 도구로 작업하므로, 잠정 판단이
> 문서에 있다는 사실만으로 사실이 되어버리는 것을 막아야 한다. 상태 표기를 먼저 본다.

## OQ-001 ~ OQ-010 은 어디에 있는가

2026-08-27 ~ 09-07 사이의 결정 10건은 `.claude/harness/open-questions.md`에 있고,
**그 디렉터리는 `.gitignore` 대상이라 저장소에 없다** (`docs/harness/README.md` 참조).

결정 *내용* 자체는 아래 문서에 이미 반영돼 있어 정보 손실은 없다.

| OQ | 결정 | 반영 위치 |
|---|---|---|
| 001 | 서비스명은 `앞서가게` (`LocalFlow`는 이전 명칭) | 전 문서 |
| 002 | 서비스 6개 · Auth 별도 분리 | `CURRENT_STATE.md` §서비스 경계 |
| 004·009 | Kafka Topic 6개 (작업 큐 3 + 도메인 이벤트 3) | `event-contract.md` §2 |
| 005 | In-app Alert = P0, FCM Push = Stretch | `FR-ALERT-009` |
| 006 | 탐색 후보 상한 기본 100 / 하드 1,000 | `NFR-013`, 기획서 §39 |
| 007 | 상시 11 컨테이너 · EC2 16GB | `EC2-배포-런북.md` §1-1 |
| 008 | GitLab Container Registry 미존재 → EC2 빌드 + SHA 태깅 | `infra/build-images.sh` |
| 010 | 같은 스키마를 배포 단위 2개가 공유하는 조건 4개 | `schema-ownership.md` |

**판단 근거와 대안 비교는 하네스 파일에만 남는다.** 그 근거가 필요하면 담당자에게 요청한다.

---

## OQ-011 — AI 질의응답의 서빙 주체와 대화 저장

**상태**: `RESOLVED` (2026-09-08, 사용자 결정)

### 문제

`AI-10~13`의 담당 서비스가 세 문서에서 달랐다.

| 문서 | 표기 |
|---|---|
| `api-spec/endpoints/ai.md` | `담당 서비스: AI Orchestrator` |
| `schema-ownership.md` | `simulation.ai_conversation` 등 4테이블을 Simulation 소유로 배분 |
| `environment/AI-경계-가이드.md` §1 | "AI Orchestrator는 … 전용 저장소를 제공한다" |

AI Service는 스키마도 DB 계정도 갖지 않는다 (CLAUDE.md §6·§7, `03-roles.sh`의 계정 4개).
**대화를 저장할 수단이 없으므로 앞의 두 표기가 틀렸다.**

### 결정 1 — `AI-11`·`AI-14`는 Simulation Service가 서빙한다

AI Service는 LLM 호출·프롬프트·구조화 응답만 담당한다. 게이트·검증·조립은 Simulation에 있다.

근거 — 데이터 소유자만 (1) 권한을 판정하고 (2) 자기 스키마를 읽고 (3) **AI가 만든 숫자를
Engine 값과 대조**할 수 있다 (`FR-AI-010`, 제1원칙). 중앙 AI 게이트웨이를 두면 그 검증이
불가능해지고, 마스킹 관문(AI 경계 가이드 §4)도 우회된다.

### 결정 2 — 대화 내역을 서버에 저장하지 않는다

`FR-AI-021`·`BR-044`를 개정했다. 대화는 화면 세션 동안만 유지되고 새로고침·이탈 시 사라진다.

따라온 계약 변경:

| 대상 | 변경 |
|---|---|
| `AI-11` | `202` + Job → **동기 `200`**. 경로 `.../ai/questions` |
| `AI-14` | **신설** — 질의 가능 범위 조회 (`GET .../ai/context`) |
| `AI-10`·`AI-12`·`AI-13` | **`DEPRECATED`** |
| `AI_ANSWER` Job 유형 · `resultRef.type=AI_MESSAGE` | 삭제 |
| `AI_ANSWER_ALREADY_RUNNING` · `AI_CONVERSATION_EXPIRED` | 삭제 |
| ERD | `ai_conversation`·`ai_message`·`ai_answer_job`·`ai_answer_source` 제거 (물리 68 → 64) |

**Flyway Migration은 필요 없다** — 그 4테이블은 적용된 적이 없다.

### 남은 약점 (기록용)

Simulation 소유의 근거 3개 중 2개가 이 결정으로 사라졌다 (ERD 배분·"검증한 주체가 기록한다"·
Job 인프라 재사용). 남은 근거는 결과 설명·CFO·카드 설명이 모두 Simulation이라는 점이다.

**재검토 조건**: 챗봇 질문의 대부분이 금융 데이터만 쓰게 되면 소유를 Financial로 옮기는 편이 낫다.

**반영 위치**: `requirements/FR-AI.md`(FR-AI-021) · `requirements/BR.md`(BR-044) ·
`요구사항 정의서.md` · `api-spec/endpoints/{ai,job}.md` · `api-spec/common.md` ·
`environment/{AI-경계-가이드,API-공통규약}.md` · `ERD.sql` · `schema-ownership.md` ·
Spec `specs/2026-09-08-ai-tool-gateway.md` E1·E2·E7

---

## OQ-012 — Internal REST 계약을 담을 자리가 명세에 없다

**상태**: `OPEN` — 팀 결정 필요

### 문제

`docs/api-spec/**`에 **`/internal` 경로가 0건**이다. 등록된 API 124건이 전부 사용자용
(`/api/v1/businesses/...`)이다.

그런데 아키텍처는 Internal REST를 **요구한다.**

```
CLAUDE.md §6   데이터가 필요하면 → Internal REST · Kafka Event · 명시된 Snapshot Contract
CLAUDE.md §6   예: Scenario는 GET /internal/twins/{businessId}/versions/{twinVersion} 로 Twin을 받는다
CLAUDE.md §5   Gateway 의 Ownership 판정: 캐시 miss 시 Auth Internal REST
CLAUDE.md §5   Notification = Kafka Consumer + Internal REST
```

코드에도 자리가 있다 — `ApiPaths.INTERNAL = "/internal"`.

### 이게 막고 있는 것

| 필요한 경계 | 무엇을 위해 | 막힌 작업 |
|---|---|---|
| Gateway → Auth | 권한 캐시 miss 채우기 (`NFR-011`) | Ownership 판정 실배선 |
| Gateway → Notification | Alert 목록·읽음·Preference | `SCR-14`·`SCR-15` |
| **Simulation → Financial** | **Twin·매출·정산 Safe Context** | **챗봇의 금융 데이터 (`AI-11`)** |
| 소유 서비스 → AI Service | LLM 호출 | 모든 AI 기능 |

`S15P21A308-340`의 `StoreFinancialReadTool`이 인터페이스 + `CAPABILITY_NOT_INTEGRATED`로
멈춰 있는 실제 이유가 이것이다. `BE-018`(김민서)이 미완인 것이 아니라 **부를 계약의 종류
자체가 문서에 정의된 적이 없다.**

### 선택지

| 안 | 내용 | 영향 |
|---|---|---|
| **A** | `docs/api-spec/internal/{auth,financial,notification,ai}.md` 신설 + `common.md`에 Internal 호출 규약(인증·requestId 전파·오류) 추가 | 문서 구조 변경. 4개 경계가 다 필요해 어차피 해야 한다 |
| B | 각 endpoints 파일에 Internal 섹션 (`TWIN-I01` 같은 ID) | API 개수 체계(124/110/14)와 ID 규칙에 영향 |
| C | 명세 없이 Spec으로만 관리 | 소비자가 계약을 찾을 곳이 없다. **현재 상태** |

**추천: A.** 공개 API와 **인증 방식이 애초에 다르다** — 사용자 JWT가 아니라 서비스 간 신뢰이고,
`NFR-009`·`NFR-010`이 내부 서비스를 private으로 강제한다. 같은 파일에 섞으면 그 차이가 흐려진다.

**결정 필요**: 김민서(Twin) · 최주연(Auth) · 박재명(공통 Backend 기준)

---

## OQ-013 — 서비스 간 사용자·사업장 문맥 전달 방식

**상태**: `PROVISIONAL` — A안 제안. 최주연 확인 필요

### 문제

Gateway가 Ownership을 판정한 뒤 그 문맥을 도메인 서비스에 넘겨야 하는데, **전달 방식이
정의돼 있지 않다.** `architecture-rules.md` §1.1에 한 줄만 있다.

> ③ 라우팅 — 사용자·사업장 문맥을 붙여 도메인 서비스로 전달

헤더 이름·서명 방식·신뢰 경계가 `api-spec/common.md`에도 없다 (grep 0건).

### 왜 필요한가

Tool Gateway의 `OwnershipGuard`가 신뢰할 `businessId`의 출처다. **DB 권한은 스키마 단위이고
사업장 단위가 아니므로**, 사업장 격리(`NFR-007`)는 전적으로 이 값의 신뢰성에 달려 있다.

### 선택지

| 안 | 방식 | 문제 |
|---|---|---|
| **A** | Gateway가 `X-User-Id`·`X-Business-Id`·`X-Store-Id` 헤더로 전달 | 도메인 서비스가 **외부 직접 호출을 거부**해야 한다. private 네트워크(`NFR-009`·`NFR-010`)가 전제. 가장 단순 |
| B | JWT를 그대로 전달하고 도메인 서비스도 검증 | 인증이 이중화. Gateway 로컬 검증의 이점이 사라진다 |
| C | Gateway가 내부 전용 서명 토큰 발급 | 가장 안전하지만 키 관리·발급·만료가 붙는다 |

**추천: A.** `NFR-009`·`NFR-010`이 이미 내부 서비스를 private으로 강제한다.

### 현재 우회 방식

`AiRequestContext`를 **HTTP를 모르는 값 타입**으로 두고 헤더 해석 구현체를 만들지 않았다.
규약이 정해지면 해석기만 붙인다. Guard 로직은 이미 구현·테스트됐다.

**결정 필요**: 최주연(인증) · 전 도메인 서비스 담당

---

## OQ-014 — `twinVersion`이 두 서비스에서 다른 값을 가리킨다

**상태**: `OPEN` — 김민서·최태선 결정 필요

### 문제

`financial.financial_twin_version`에 두 값이 모두 있다.

```
twin_version_id  BIGINT   내부 PK
version_no       BIGINT   버전 번호
```

`TWIN-03`은 경로 변수 `{twinVersion}`을 **"Twin 버전 번호"**로 설명하고, `AI-11`·`AI-15`의
`basis.twinVersion`도 번호로 보인다. `FINANCIAL_TWIN_UPDATED` payload의 `twinVersion`도 같다.

그런데 `simulation.simulation_run`이 저장하는 컬럼은 **`twin_version_id` 하나뿐**이고,
Simulation은 `financial` 스키마를 읽을 수 없어 번호↔id 변환 수단이 없다 (CLAUDE.md §6).

### 현재 상태 — 두 서비스가 다르게 쓰고 있다

| 서비스 | 사용 값 | 위치 |
|---|---|---|
| financial | `version_no` | `TwinReadTool` (`S15P21A308-404`) |
| simulation | `twin_version_id` | `SimulationResultReadTool` (`S15P21A308-340`) |

**계약과 어긋난 쪽은 simulation이다.** 두 값이 다르면 조회 결과가 0건이 되어
`NO_DATA_AVAILABLE`로 안내된다 — 틀린 기준의 데이터를 주는 것보다 안전한 실패지만,
사용자에게는 "자료 없음"으로 보여 조용한 오작동처럼 느껴진다.

### 선택지

| 안 | 내용 | 비용 |
|---|---|---|
| A | Twin Internal REST에 번호→id 조회를 추가 | `OQ-012` 해결이 선행. 호출 1회 추가 |
| B | `simulation_run`에 `twin_version_no`를 함께 저장 | Flyway Migration 1개. 조회가 단순해진다 |
| C | 계약의 `twinVersion`을 `twin_version_id`로 통일 | `TWIN-03` 경로 의미가 바뀐다. 이미 공유된 계약 |

**추천 없음** — Twin 소유자(김민서)와 SimulationRun 소유자(최태선)의 판단이 필요하다.

**반영 위치**: Spec `specs/2026-09-08-ai-tool-gateway.md` E6 ·
`specs/2026-09-08-diagnostics-summary-ai.md` E4

---

## OQ-015 — AI Service 오케스트레이션 방식과 게이트 복제

**상태**: `PROVISIONAL` — 최태선 합의 필요 (복제는 `RESOLVED`)

### 결정 (사용자 승인, 2026-09-08~09) — 게이트는 소유 서비스마다 둔다

Tool Gateway는 **데이터 소유 서비스 내부 컴포넌트**다. 각 서비스가 AI Service를 직접 부른다.
중앙 AI 게이트웨이를 두지 않는다 (`OQ-011` 결정 1과 같은 근거).

`S15P21A308-404`에서 `simulation` → `financial`로 **게이트 기계 약 1,230줄을 복제**했다.

| 안 | 비용 |
|---|---|
| **복제 (채택)** | 버그 수정이 2곳. 계약값이 어긋날 위험 → 테스트로 잠금 |
| 공통 모듈 신설 | `settings.gradle` 변경 + 5개 서비스 빌드 영향. **기존 관례를 깨는 결정** |
| AI Service로 몰기 | 독립 검증 상실 (생성자 = 검증자). 금융 서비스에서 받아들이기 어렵다 |

복제를 택한 근거: `ArchUnit`이 크로스 서비스 import를 막고, 공유 라이브러리 모듈이 없으며,
이 저장소가 `PublicId`·`ErrorCode`·`BusinessException`·`RequestIdFilter`를 **5개 서비스에
각각** 두는 관례와 같다 (`PublicId`는 `package` 줄만 다르고 내용이 동일).

**세 번째 복제가 생기면 다시 판단한다.** API `AI-07`(이상변화 상세 설명)의 소유 서비스가
Notification 으로 확정되면 그때가 세 번째다.

### 잠정 판단 — 챗봇은 무상태 2회 호출, LangGraph는 Tool을 실행하지 않는다

```
소유 서비스 → AI Service ①   "이 질문에 어떤 Tool 이 필요해?"   → Tool 제안
소유 서비스   Tool Gateway 로 검증·거절·실행                    → Tool 결과
소유 서비스 → AI Service ②   "이 결과로 답 만들어"              → 문장 초안
소유 서비스   교차검증 → 불일치면 폐기
```

**AI Service는 Tool Gateway를 부르지 않는다.** 부르면 그 요청에 `businessId`가 실려야 하고,
AI Service가 주장하는 값을 신뢰할 수 없다 (CLAUDE.md §7 — "LLM은 Tool을 선택할 수 있으나
실행 권한을 갖지 않는다").

LangGraph는 **Tool 실행 없는 추론 그래프**로 쓴다 — `AI-009`의 "불일치 응답 폐기·재생성"이
조건부 분기와 상한 있는 루프를 요구하므로 그 지점에서 값을 한다.

### 최태선 합의가 필요한 이유

API `AI-08`(AI CFO Agent 대안 탐색, 최태선)은 명세 자체가 반복 호출을 요구한다 —
"조건을 만족하지 못하면 허용된 범위 안에서 탐색 전략을 변경해 다시 Tool을 호출합니다".
LangGraph가 Tool을 직접 부르는 구조가 더 맞을 수 있다. **한 AI Service에 두 오케스트레이션 방식이 공존하면
안 된다.** 같은 Sprint 3 작업이므로 지금 정해야 한다.

LangGraph가 Tool을 직접 부르려면 **불투명 Grant 토큰**이 필요하다 — 소유 서비스가
`(userId, businessId, storeId, basis, 허용 capability)`를 Redis에 묶어 UUID만 넘기고,
Tool Gateway가 그 UUID로 서버측 값을 확정한다. `businessId`가 요청에 실리지 않으므로
신뢰 문제가 사라진다 (RFC 8693 토큰 교환의 축약형).

**결정 필요**: 최태선(API `AI-08~09` · 작업 `AI-008` Orchestration PoC) · 고대영(작업 `AI-010`)

---

## 갱신 규칙

- 새 충돌·결정 필요 항목은 `OQ-###`로 추가한다 (다음 번호: **016**)
- 결정이 나오면 `RESOLVED`로 바꾸고 **결정 내용 · 근거 · 반영 위치 · 날짜**를 적는다
- `PROVISIONAL`을 확정으로 인용하지 않는다. 구현 근거로 쓰려면 먼저 담당자 확인을 받는다
- 상위 문서(요구사항·API 명세·Event Contract)를 고쳤으면 **반영 위치**에 그 경로를 적는다
