# Open Questions — 결정 기록

> 상위 문서끼리 충돌하거나 결정이 필요한 항목을 여기에 남긴다.
> **임의로 해결하지 않는다.** 기록하고 담당자에게 결정을 요청한다.
>
> 최초 작성: 2026-09-08 · 최종 갱신: 2026-09-11 (OQ-020 RESOLVED · OQ-021 신설 · OQ-022 신설 후 BE-023 으로 RESOLVED · OQ-026~030 신설 · OQ-031 신설 · OQ-032 신설 · OQ-033 신설 후 BE-023 으로 RESOLVED · OQ-034 신설 · OQ-035 신설 · OQ-036 신설 · OQ-037 신설 · OQ-038 신설 · OQ-039 신설 · OQ-040 신설)
>
> **OQ-026~030 은 원래 021~025 였다.** 227(Seed/Backtest)이 같은 번호를 쓰고 있어 2026-09-10 에 재번호했다. 그쪽 참조가 생성기(`infra/seed/tools/generate_seed.py`)와 데이터 파일(`scenario-inputs.json` 의 `openQuestion`)에 박혀 있어, 옮기면 seed 재생성이 필요하다. 내 참조는 전부 평문이라 **비켜 준 쪽이 내 쪽**이다.
>
> **OQ-031 은 처음엔 이 문서를 안 보고 026 으로 썼다가 재번호했다.** BE-021(268) 작업 중 이 문서의 다른 브랜치 참조를 확인하지 않고 "다음 번호"만 세어 026 을 붙였는데, 그 번호는 이미 위 재번호로 AI 계열(`AI-14`)이 쓰고 있었다. 아래 "갱신 규칙"의 교차 브랜치 확인 절차를 따르지 않은 대가라 여기 남긴다.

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

## OQ-012 — Internal REST 계약을 담을 자리가 없었다

**상태**: `RESOLVED` (2026-09-09, 사용자 결정 — A안)

### 문제였던 것

`docs/api-spec/**`에 `/internal` 경로가 **0건**이었다. 등록 API 124건이 전부 사용자용인데, 아키텍처는 Internal REST를 요구한다 (CLAUDE.md §5·§6). 코드에도 `ApiPaths.INTERNAL`이 있었다.

네 개 경계가 전부 여기서 막혀 있었다.

| 호출 | 막힌 것 |
|---|---|
| Gateway → Auth | Ownership 실배선 (`NFR-011`) |
| Gateway → Notification | `SCR-14`·`SCR-15` |
| Simulation → Financial | 챗봇의 금융 질문 (`STORE_FINANCIAL_READ`) |
| 소유 서비스 → AI Service | **모든 AI 기능.** 문장 생성 자체 |

`S15P21A308-340`의 Tool 2종이 `CAPABILITY_NOT_INTEGRATED`로 멈춰 있던 실제 이유가 이것이다. `BE-018`이 미완인 것이 아니라 **부를 계약의 종류 자체가 정의된 적이 없었다.**

### 결정 — `docs/api-spec/internal/` 신설

```
docs/api-spec/internal/
├── README.md        # 네 개 경계 · ID 체계 (AUTH-I / FIN-I / NOTI-I / AI-I)
├── auth.md          # 골격만 — 최주연
├── financial.md     # FIN-I01 Twin Snapshot · FIN-I02 금융 Safe Context
├── notification.md  # 골격만 — Notification 담당 · 박재명
└── ai.md            # AI-I01 Tool 제안 · AI-I02 문장 생성 · AI-I03 구조화
```

**`endpoints/`와 나눈 이유**

1. **인증 방식이 애초에 다르다.** 공개 API는 사용자 JWT, 내부는 Gateway가 판정한 문맥을 신뢰한다. 같은 파일에 섞으면 리뷰어가 "이건 누가 부르는가"를 매번 다시 판단해야 한다
2. **개수 체계가 오염된다.** 124/110/14는 프런트가 소비하는 계약의 수다. `validate-contracts.cjs`가 `## [XX-NN]` 헤딩을 세므로 같은 파일에 넣으면 검증기·`API_WORK_ASSIGNMENT.md`·`CURRENT_STATE.md`가 뜻하는 바가 달라진다

**검증**: 신설 후 `validate-contracts.cjs` → API `124` / 활성 `110` 유지. 개수가 오염되지 않았다.

### 골격만 남긴 두 파일

`auth.md`·`notification.md`는 **소비자(Gateway)가 무엇을 필요로 하는지만** 적었다. `core`·`notification` 스키마 소유자가 실제 계약을 채운다.

Auth를 제가 정하지 않은 이유가 특히 중요하다 — 권한 모델을 잘못 추측하면 그 어긋남이 인증 경로에 생기고, **fail-closed로 전체가 막힌다.**

**반영 위치**: `api-spec/internal/**`(신설) · `api-spec/common.md` §13(호출 규약) · `api-spec/README.md`(디렉터리 구성) · `.env.example`(Base URL 4개)

---

## OQ-013 — 서비스 간 사용자·사업장 문맥 전달

**상태**: `RESOLVED` (2026-09-09, A안 — 헤더. 신뢰 경계는 네트워크 격리)

### 결정

Gateway가 Ownership을 판정하고 **헤더로 넘긴다.** 도메인 서비스는 그 값을 신뢰한다.

```
X-User-Id · X-Business-Id · X-Store-Id · X-Request-Id · X-Internal-Caller
```

JWT를 그대로 전달하지 않는다 (B안 기각) — Gateway 로컬 검증(RS256 공개키)의 이점이 사라지고 인증이 이중화된다.

### 서명 토큰(C안)을 쓰지 않은 이유

**배포 상태를 확인해 판단했다.**

```
docker-compose.prod.yml — ports 를 선언하는 서비스는 nginx(80/443) 하나뿐이다.
앱 서비스 6개 전부 ports 없음 → docker 네트워크 안에서만 닿는다.
```

`NFR-009`·`NFR-010`이 요구하는 private 격리가 **배포로 실제 강제되고 있다.**

헤더를 위조하려면 먼저 그 네트워크 안에 들어와야 하고, 그 지점이면 PostgreSQL에도 직접 닿는다 (DB 비밀번호는 컨테이너 env에 있다). **서명 토큰을 추가해도 신뢰 경계가 실질적으로 바뀌지 않는데**, 오설정 시 전면 `401`이 되는 실패 모드가 새로 생긴다.

### 유지돼야 하는 두 조건

1. 내부 서비스는 **공개 포트를 갖지 않는다**
2. 도메인 서비스는 **필수 헤더가 없으면 거절한다** (fail-closed → `401`)

### 승급 조건 — 하나라도 생기면 서명 토큰으로 바꾼다

- 내부 서비스가 서로 다른 호스트·서브넷으로 흩어진다 (수평 확장으로 EC2가 늘 때)
- 내부 서비스가 공개 포트를 갖게 된다
- 팀 외부 시스템이 `/internal`을 부르게 된다

**이 조건을 문서에 못박아 둔 것이 이 결정의 핵심이다.** 지금 안 만드는 것이 아니라, 언제 만들어야 하는지를 정해 둔 것이다.

### 이미 반영된 것

`AiRequestContext`는 **HTTP를 모르는 값 타입**으로 만들어 뒀다 (`S15P21A308-340`·`-409`). 헤더 해석기만 붙이면 되고 Guard·서비스 로직은 손대지 않는다.

**반영 위치**: `api-spec/common.md` §13.2 · `.env.example`

---

## OQ-014 — `twinVersion`이 두 서비스에서 다른 값을 가리켰다

**상태**: `RESOLVED` (2026-09-09, B안 — 값 복사)

### 문제였던 것

`financial.financial_twin_version`에 두 값이 있다.

```
twin_version_id  BIGINT   내부 PK
version_no       BIGINT   버전 번호
```

계약(`TWIN-03`·`AI-11`·`AI-15`)의 `twinVersion`은 **번호**를 뜻하는데, `simulation.simulation_run`은 `twin_version_id` **하나만** 저장한다. Simulation은 `financial` 스키마를 읽을 수 없어 변환 수단이 없었다 (CLAUDE.md §6). **계약과 어긋난 쪽은 simulation이다.**

### 결정 — Twin Snapshot이 두 값을 함께 주고, Simulation이 둘 다 저장한다

`FIN-I01` 응답에 `twinVersionId`와 `versionNo`를 모두 담는다. `simulation_run`에 `twin_version_no BIGINT` 컬럼을 추가한다.

**A안(번호→id 조회 API 추가)을 택하지 않은 이유**: 챗봇 `AI-11`의 40초 예산 경로에 **실패 가능한 네트워크 호출을 하나 더** 얹는다. Snapshot에 두 값을 실으면 추가 호출이 0이다.

**C안(계약을 `twin_version_id`로 통일)을 택하지 않은 이유**: `TWIN-03`의 경로 변수 의미가 바뀐다. 이미 공유된 계약이고, 내부 PK를 URL에 노출하는 것도 좋지 않다.

**B안이 기존 관례와 같다** — `V1__init_simulation.sql:339`이 이미 정해 뒀다.

> 스키마를 넘는 참조(business_id, twin_version_id 등)는 값 복사로 둔다.

`1 SimulationRun = 1 Financial Twin Snapshot`이므로 (CLAUDE.md §6) Run은 이미 한 버전을 고정한다. 그 번호를 함께 적어 두는 것이 자연스럽다.

### 남은 작업 — Migration은 제가 쓰지 않았다

`simulation` 스키마는 **최태선 소유**다. 적용된 `V1`~`V4`는 수정하지 않고 새 버전으로 쌓는다.

```sql
-- V5__simulation_run_twin_version_no.sql (예시. 최태선이 확정)
ALTER TABLE simulation.simulation_run ADD COLUMN twin_version_no BIGINT;
COMMENT ON COLUMN simulation.simulation_run.twin_version_no
  IS 'OQ-014 계약(TWIN-03·AI-11·AI-15)의 twinVersion 은 번호다. 값 복사로 둔다';
```

`scenario_version.base_twin_version_id`도 같은 판단이 필요하다.

**반영 위치**: `api-spec/internal/financial.md` `FIN-I01` · Spec `2026-09-08-ai-tool-gateway.md` E6 · `2026-09-08-diagnostics-summary-ai.md` E4

---

## OQ-015 — AI Service 오케스트레이션 방식과 게이트 복제

**상태**: `RESOLVED` (2026-09-09)

### 결정 1 — 게이트는 소유 서비스마다 둔다 (기존 결정 유지)

Tool Gateway는 데이터 소유 서비스 내부 컴포넌트다. `S15P21A308-404`에서 `simulation` → `financial`로 기계 20개 파일을 복제했다 (`package` 선언만 다르다).

`ArchUnit`이 크로스 서비스 import를 막고, 공유 라이브러리 모듈이 없으며, 이 저장소가 `PublicId`·`ErrorCode`·`BusinessException`·`RequestIdFilter`를 5개 서비스에 각각 두는 관례와 같다.

복제 정합은 `docs/reviews/tools/validate-ai-contract-parity.cjs`가 검사한다. **세 번째 복제가 생기면 다시 판단한다.**

### 결정 2 — AI Service는 무상태 조언자다. 루프는 항상 소유 서비스가 돌린다

```
소유 서비스 → AI Service ①   "어떤 Tool 이 필요해?"    → Tool 제안 (AI-I01)
소유 서비스   Tool Gateway 로 검증·거절·실행           → Tool 결과
소유 서비스 → AI Service ②   "이 결과로 답 만들어"     → 문장 초안 (AI-I02)
소유 서비스   교차검증 → 불일치면 폐기
```

**챗봇은 N=2회, AI CFO 탐색(`AI-08`)은 상한까지 N회.** 호출 횟수만 다르고 구조는 같다.

| 이유 | 근거 |
|---|---|
| AI Service가 루프를 소유하면 **턴 간 상태를 들어야 한다.** 스키마도 DB 계정도 없고, 인메모리에 두면 Simulation A/B 수평 확장에서 깨진다 | CLAUDE.md §5·§6 |
| **탐색 상한은 숫자 판정이다.** 후보 100/하드 1,000을 AI가 정하면 안 된다 | 제1원칙, `NFR-013` |
| **LLM은 Tool을 선택할 수 있으나 실행 권한을 갖지 않는다.** AI Service가 Tool Gateway를 부르면 그 요청에 `businessId`가 실려야 하고, AI Service가 주장하는 값을 신뢰할 수 없다 | CLAUDE.md §7 |
| **생성자와 검증자가 분리된다.** 교차검증을 소유 서비스가 하므로 AI가 자기 응답을 검증하지 않는다 | `FR-AI-010` |
| `AI-08`은 이미 `202` + Job이다. **Job 워커가 루프의 자연스러운 주인이다** | `AI-08`, `JOB-01~04` |

### LangGraph를 쓸 수 있는 범위

**단일 호출 안에서만** 쓴다 — 프롬프트 체이닝, 구조화 출력 재시도, 조건부 분기, 상한 있는 재생성 루프. `FR-AI-009`의 "불일치 응답 폐기·재생성"이 그 지점이다.

**Tool 실행은 절대 하지 않는다.** LangGraph 노드에서 HTTP로 Tool Gateway나 DB를 부르지 않는다.

### Grant 토큰은 만들지 않는다

LangGraph가 Tool을 직접 부르는 구조라면 불투명 Grant 토큰이 필요했다. **이 결정으로 필요가 사라졌다** — AI Service는 범위를 알 필요가 없다. `OQ-013`도 그만큼 단순해졌다.

**반영 위치**: `api-spec/internal/ai.md`(§AI Service의 위치) · Spec `2026-09-08-ai-tool-gateway.md` E1

---

## OQ-016 — AI 장애 시 `503`인가 `200` + `UNAVAILABLE`인가

**상태**: `RESOLVED` (2026-09-09, 사용자 결정 — `200` + `UNAVAILABLE`)

### 문제였던 것

`AI-15` 명세 §4가 스스로 미결정을 남겼고, §7 검증 항목 두 개가 서로 충돌했다.

| 검증 항목 | 함의 |
|---|---|
| "AI 장애 시에도 수치·차트·탭 이동이 동작한다" | `200` + `UNAVAILABLE` |
| "응답 예산 초과 시 `503` + `Retry-After`이며 `504`가 아니다" | `503` |

### 결정

| 상황 | 응답 | 이유 |
|---|---|---|
| LLM 실패·타임아웃을 **예산 안에서 감지** | **`200` + `UNAVAILABLE` + 조회한 수치** | **수치는 이미 조회를 마쳤다.** 화면을 막을 이유가 없다 (`FR-AI-013`) |
| Twin 조회 실패 | `409 TWIN_NOT_READY` | 돌려줄 근거 자체가 없다 |
| **전체 응답 예산 초과** | `503` + `Retry-After` | 상태를 알 수 없다. 클라이언트가 재시도해야 한다 |

**`503`은 서버가 예산 안에 응답 자체를 만들 수 없을 때만이다.** 정책 선택이 아니라 전송 층의 현실이다. 검증 항목 두 개는 서로 다른 상황을 말하고 있었다.

### 프런트에 미치는 영향

**AI 장애를 오류 처리로 다루지 않는다.** `summaryStatus`·`answerStatus` 세 값(`VERIFIED`/`DISCARDED`/`UNAVAILABLE`)을 모두 **정상 응답 분기**로 그린다. `503` 처리는 예산 초과에만 남는다.

`AI-11`과 `AI-15`에 **같은 판정**을 적용했다 — 두 API가 다르게 동작하면 프런트가 분기를 두 벌 만들어야 한다.

`AI_RATE_LIMITED`(429)는 공통 `RATE_LIMITED`와 다르게 다룬다 — AI 영역만 막고 수치·차트 조회는 계속된다.

### 이미 구현돼 있다

`S15P21A308-409`의 `DiagnosticsSummaryService`가 이 판정대로 동작한다. `SummaryGenerator` 실패·타임아웃·빈 응답·**미연동**을 모두 `UNAVAILABLE` + `metrics`로 처리하고 테스트로 잠갔다.

**반영 위치**: `api-spec/endpoints/ai.md` `AI-11` §4·§7 · `AI-15` §4·§7 · `api-spec/internal/ai.md` `AI-I02` §6 · Spec `2026-09-09-diagnostics-summary-assembly.md` 설계 6

---

## OQ-017 — `simulation_job` 이 두 ID 체계 사이에 걸쳐 있다

**상태**: `RESOLVED` (2026-09-09) — 최태선 결정

### 결정

**`public_id VARCHAR(40)` 하나로 통일한다.** `public_job_id`(UUID)와 그 UNIQUE 제약을 제거했다.

| 항목 | 결정 | 근거 |
|---|---|---|
| 공개 jobId | `job_{ULID}` | `docs/api-spec/common.md` §5 접두어 표가 `job_` 을 "비동기 Job" 으로 정의한다. Job 만 UUID 로 남으면 다른 자원과 모양이 다르다 |
| 발급 주체 | Simulation (접수 commit 시점) | OQ-012. Gateway 는 받은 값을 그대로 돌려준다 |
| `operation_scope` | `VARCHAR(30) NOT NULL`, DEFAULT 제거 | `SimulationJobIntake` 가 `jobType.operationScope()` 로 항상 채운다. 상수가 들어가면 `simulation_job_intake_uq` 가 operation 을 구분하지 못한다 |
| `request_hash` | CHECK 원래 방향 복원 | 접수가 canonical JSON 의 SHA-256 을 채운다. `FR-JOB-006` 의 "같은 키·다른 본문" 보호가 이제 실제로 동작한다 |
| `retry_of_job_id` | `VARCHAR(40)` | 원본의 `public_id` 를 가리키므로 같은 타입이어야 한다 |

`PublicId.Prefix.JOB` 은 `financial.sync_job` 과 접두어를 공유한다. 명세가 그렇게 정했으므로 따르되,
**ID 만으로 두 Job 을 구분할 수 없다.** 조회 경로가 서로 다르므로 실무상 문제는 없으나,
`sync_job` 에 엔티티가 붙을 때 같은 전환이 필요하다 — 김민서 확인 필요.

### 반영 위치

`backend/simulation-service/.../db/migration/V3__job_intake_identity_and_hash.sql` ·
`SimulationJob`·`SimulationJobIntake`·`SimulationJobQuery`·`SimulationJobCancel`·`SimulationJobRetry`·
`SimulationJobExecutor`·`SimulationJobRepository`·`InternalSimulationJobController` ·
`gateway-api` 의 `JobAcceptance`·`SimulationJobAcceptor` ·
5개 서비스 `PublicId.Prefix.JOB` 주석 · `docs/ERD.sql`

### 아래는 결정 전 기록이다



### 어떻게 드러났나

2026-09-09 Migration 을 `docs/ERD.sql` 기준으로 재생성하면서 **테스트가 잡아냈다.**
ERD 와 코드가 `simulation.simulation_job` 에서 서로 다른 설계를 갖고 있었다.

| | ID 컬럼 | 상태 |
|---|---|---|
| **ERD (목적지)** | `public_id VARCHAR(40)` — `{접두어}_{ULID}` 규약 | `PublicId.JOB("job_")` 이 이미 있다 |
| **코드 (현재)** | `public_job_id UUID` | `SimulationJob` 엔티티가 이 컬럼을 쓴다 |

ERD 주석이 전환 의도를 남겨 뒀다.

> `public_id` IS 'Public API의 불투명 jobId. **기존 UUID 데이터 이전은 별도 Migration 설계가 필요하다.**'

즉 ERD 작성자는 UUID → ULID 전환을 의도했고, 코드가 아직 따라오지 않았다.

### baseline 에 넣은 잠정 조치 3개

Migration 재생성은 **현재 코드에 적용 가능해야** 하므로, 세 곳을 전환 상태로 뒀다.
전부 `docs/ERD.sql` 에 같은 내용으로 반영해 두 산출물이 어긋나지 않게 했다.

| 대상 | 잠정 상태 | 목표 |
|---|---|---|
| `public_job_id UUID NOT NULL` | **추가했다.** ERD 에 없었으나 엔티티가 필수로 쓴다 | 전환 후 제거 |
| `public_id VARCHAR(40)` | **`NULL` 허용.** 엔티티가 값을 넣지 않는다 | backfill 후 `NOT NULL` |
| `operation_scope VARCHAR(100)` | **`DEFAULT 'UNSPECIFIED'`.** 엔티티가 이 컬럼을 모른다 | 접수 경로가 job_type 별 정규화 범위를 넣고 DEFAULT 제거 |

`simulation_job.public_id` 만 `NULL` 을 허용한다. **다른 테이블의 `public_id` 는 모두 `NOT NULL` 이다.**

### 되살려야 하는 제약 하나

```sql
-- 원래 의도 (ERD)
CHECK (idempotency_key IS NULL OR request_hash IS NOT NULL)

-- 현재 (뒤집어 걸었다)
CHECK (request_hash IS NULL OR idempotency_key IS NOT NULL)
```

접수 경로가 `request_hash` 를 채우지 않아 원래 방향으로는 모든 INSERT 가 실패한다.

**상수 `DEFAULT` 로 통과시키지 않았다.** `request_hash` 는 "같은 키로 다른 요청이 오는 것"을 잡는 장치인데, 상수를 넣으면 보호는 0인데 **보호가 있는 것처럼 보인다.** 그게 없는 것보다 위험하다.

지금 뒤집은 제약도 의미는 있다 — 해시는 키가 있을 때만 뜻이 있다. 다만 원래의 보호는 아니다.

### 지금 무엇이 약해져 있나

| 항목 | 영향 |
|---|---|
| `operation_scope` 가 상수 | 멱등 판정이 `(business_id, idempotency_key)` 로 동작한다. `simulation_job_intake_uq` 는 `(business_id, operation_scope, idempotency_key)` 이므로, **operation 별 구분이 없다** — 같은 키를 다른 operation 에 재사용할 수 없다 |
| `request_hash` 를 안 채움 | **같은 키로 다른 요청이 와도 잡지 못한다.** 클라이언트가 키를 재사용하며 payload 를 바꾸면 첫 요청의 결과를 돌려준다 (`409` 가 나가야 한다) |

두 번째가 실제 위험이다. `FR-JOB-006`(중복 접수 차단)이 의도한 보호의 일부가 비어 있다.

### 결정해야 할 것

1. **`public_job_id` → `public_id` 전환을 할 것인가, UUID 를 유지할 것인가**
   - 전환: `PublicId.JOB` 규약과 일치. 다른 모든 자원과 같은 모양. 엔티티·`SimulationJobIntake`·`SimulationJobQuery`·`SimulationJobRepository` 4개 파일과 Edge 의 발급 지점이 바뀐다
   - 유지: ERD 의 `public_id` 를 `simulation_job` 에서 제거. `AI-11`·`JOB-01~04` 응답의 `jobId` 모양이 다른 자원과 달라진다
2. **`operation_scope` 를 무엇으로 채울 것인가** — `job_type` 그대로? `job_type` + 대상 자원 식별자?
3. **`request_hash` 를 무엇의 해시로 할 것인가** — 이벤트 payload 전체? 멱등성에 영향을 주는 필드만?

3번이 가장 중요하다. 해시 범위가 좁으면 다른 요청을 같다고 판정하고, 넓으면 같은 요청을 다르다고 판정한다.

> **2·3번은 2026-09-09 승인된 [Simulation Job 상세 계약](api-spec/simulation-job-contract.md)이 답을 갖고 있다.**
> `operationScope`는 서버가 `jobType`에서 결정한다(`SIMULATION` / `OPTIMIZATION` / `REEVALUATION` / `BACKTEST`). 클라이언트 지정값은 신뢰하지 않는다.
> `requestHash`는 자원 ID·조건부 시나리오 버전·Twin 버전·작업 종류·계산 입력을 정규화해 서버가 계산하며, BACKTEST는 데이터 유형·Seed 버전·평가 기준 월·고정 9→3 계약을 포함한다. 추적 ID와 인증 토큰은 제외한다.
> 1번(`public_job_id` UUID ↔ `public_id` ULID)은 아직 결정되지 않았으므로 이 항목은 `OPEN`으로 둔다.

### 영향 범위

```
backend/simulation-service/.../run/domain/SimulationJob.java
backend/simulation-service/.../run/application/SimulationJobIntake.java
backend/simulation-service/.../run/application/SimulationJobQuery.java
backend/simulation-service/.../run/infrastructure/SimulationJobRepository.java
docs/ERD.sql (simulation_job 3개 컬럼 + 제약 1개)
backend/simulation-service/.../db/migration/V2__... (새 Migration)
```

`financial.sync_job` 이 **같은 구조를 갖고 있다** (`operation_scope` · `request_hash` · `sync_job_intake_uq`). 아직 엔티티가 없어 문제가 드러나지 않았지만, 붙는 순간 같은 벽에 부딪힌다. 함께 정하는 편이 낫다.

**결정 필요**: 최태선(`simulation_job`·`JOB-01~04`) · 김민서(`sync_job`) · 박재명(멱등성 공통 규약)

**반영 위치**: `docs/ERD.sql`(잠정 조치 3개 + 제약 1개, 각 주석에 `OQ-017` 명시) · 4개 서비스 `V1__init_*.sql`

---

## OQ-018 — Job 진행률 백분율이 "필수"와 "추정 금지" 사이에 걸려 있었다

**상태**: `RESOLVED` (2026-09-09) — 최태선 결정

### 무엇이 충돌했나

| 문서 | 내용 |
|---|---|
| `api-spec/endpoints/job.md` JOB-01·JOB-02 | `progress` = 진행률 0~100 **필수** |
| `requirements/FR-JOB.md` FR-JOB-004 · `api-spec/simulation-job-contract.md` | Simulation 계열은 **추정 백분율을 만들지 않는다.** 전체 수를 모르면 `totalCount`는 `null` |

Optimization은 후보를 생성하기 전에는 전체 후보 수를 모른다. 그 단계에서 백분율을 필수로 채우려면
근거 없는 숫자를 지어내야 한다. 사용자는 그 숫자를 실제 진행으로 읽는다.

### 결정

**백분율은 같은 단위의 `totalCount`를 알 때만 채운다. 모르면 `null`이고, 프론트는 처리 건수로 표시한다.**

- `progress`를 `필수 O` → `X(nullable)`로 완화한다
- 실제 진행 정보는 `phase` · `unit` · `processedCount` · `totalCount` · `updatedAt`으로 표현한다
- `unit`은 Simulation·재평가 `PERIOD`, Optimization `CANDIDATE`, 저장 `RESULT`
- 계약이 말하는 `stage`는 **새 필드가 아니라 기존 `phase` 필드**다. 같은 개념의 필드를 두 개 만들지 않는다
- 단계 기반 고정값(PREPARING 0 / CALCULATING 50 / SAVING 90)으로 채우는 안은 **채택하지 않았다.**
  화면은 그대로지만 사용자가 보는 숫자가 실제 진행과 무관해진다 — "추정 백분율 금지"를 화면에서만 되돌리는 것이다

### 반영 위치

`docs/api-spec/endpoints/job.md`(JOB-01·JOB-02 `progress`·`phase`·`unit`·`updatedAt`) ·
`docs/api-spec/simulation-job-contract.md` §JOB-01 진행 정보 ·
`docs/requirements/FR-JOB.md` FR-JOB-004 · `docs/요구사항 정의서.md` 통합표 ·
`docs/api-spec/endpoints/opt.md` OPT-01(`unit=CANDIDATE`) · `docs/api-spec/endpoints/res.md` RES-04

**프론트 영향**: `FE-020`은 `progress`가 `null`인 상태를 렌더링할 수 있어야 한다. 백분율 대신 "40개 후보 평가 중"처럼 처리 건수를 표시한다.

---

## OQ-019 — 재평가(`REEVALUATION`) 접수가 `scenario_version_id` 를 채울 수 없다

> **참고 — `V4__job_lifecycle_lease_retry_cancel.sql` 주석은 이 항목을 `OQ-018` 로 가리킨다.**
> V3 작성 시점에는 다음 번호가 018 이었고, 그 번호는 진행률 백분율 건(OQ-018)이 먼저 가져갔다.
> V3 는 이미 적용된 Migration 이라 주석을 고치면 checksum 이 바뀌어
> `validate-on-migrate: true` 에 걸린다. **고치지 않는다** — 이 각주로 대신한다.

**상태**: `OPEN` — 최태선(Job 접수) · Scenario 도메인 담당자 결정 필요

### 어떻게 드러났나

2026-09-09 OQ-017 을 해소하며 `V1` 의 제약을 확인하다 드러났다.

```sql
simulation_job_reevaluation_basis_ck
  CHECK (job_type <> 'REEVALUATION' OR
         (scenario_version_id IS NOT NULL AND twin_version_id IS NOT NULL
          AND engine_version IS NOT NULL))
```

세 값 중 둘은 채워졌다 — `twin_version_id` 는 접수가 받고(`BR-020`),
`engine_version` 은 이번에 엔티티에 추가해 `SimulationEngine.ENGINE_VERSION` 을 넣는다.

**`scenario_version_id` 만 채울 수 없다.** 접수가 받는 것은 공개 ID(`scenario_public_id`)와
버전 번호(`scenario_version_no`)이고, 이것을 내부 PK 로 해석하는 Scenario 도메인이 아직 없다.

### 지금 상태

`SimulationJobIntake.JobType` 에 `REEVALUATION` 이 선언돼 있지만 **아무도 호출하지 않는다.**
따라서 현재 동작에는 영향이 없다. 재평가 기능을 실제로 붙이는 순간 INSERT 가 이 제약에 막힌다.

### 제약을 약화하지 않은 이유

`scenario_version_id` 조건을 빼면 재평가 Job 이 접수는 되지만 **무엇을 재평가하는지 가리키지 못한다.**
`simulation_job_reevaluation_basis_uq`(같은 기준의 재평가 중복 방지)도 함께 무력해진다.
`request_hash` 때와 같은 판단이다 — 보호가 0 인데 있는 것처럼 보이는 편이 더 위험하다.

### 결정해야 할 것

1. 공개 시나리오 ID + 버전 번호 → `scenario_version_id` 해석을 **접수 경로에 둘 것인가, 워커에 둘 것인가**
   - 접수: 존재하지 않는 시나리오를 즉시 400/404 로 거른다. 대신 접수가 Scenario 조회에 의존한다
   - 워커: 접수 가용성이 유지된다. 대신 잘못된 시나리오가 `FAILED` 로만 드러난다
2. 재평가를 **누가 트리거하는가** — 사용자 요청인가, Twin 갱신 이벤트인가 (`trigger_type` 이 갈린다)

### 영향 범위

```
backend/simulation-service/.../run/application/SimulationJobIntake.java (REEVALUATION 접수 경로)
backend/simulation-service/.../run/domain/SimulationJob.java (scenarioVersionId 채움)
docs/api-spec/endpoints/sim.md · docs/api-spec/simulation-job-contract.md
```

**반영 위치**: `backend/simulation-service/.../db/migration/V4__job_lifecycle_lease_retry_cancel.sql` 주석에 이 항목을 명시했다

---

## OQ-020 — Simulation 이 최신 Twin 버전을 스스로 확인할 수 없다

**상태**: `RESOLVED` (2026-09-09, 고대영 — `AI-11` 계약 담당)

### 문제

`AI-11`(챗봇)은 요청마다 기준 Twin 버전을 고정해야 한다 (`FR-AI-014`). 그런데 **Simulation 은 그 값을 알 방법이 없다.**

| 경로 | 상태 |
|---|---|
| `financial` 스키마 직접 조회 | **금지** (CLAUDE.md §6) |
| `FIN-I01` Twin Snapshot | 계약상 `latest` 를 허용하지만(§1) **Twin Snapshot 전체**(반복 흐름·예정 흐름·잔액)를 돌려준다. 그리고 **제공자가 없다** — `financial/twin` 이 빈 패키지다 |
| `simulation.scenario_version.base_twin_version_id` | 내부 PK만 있고 **버전 번호가 없다** (`OQ-014` 와 같은 문제) |
| `FIN-I02` 응답의 `basis.versionNo` | 있지만 **조회를 해봐야 안다** — 조회 전에 고정할 수 없다 |

### 조치

1. **요청이 기준 버전을 주도록 했다.** `AI-11` 계약은 `expectedBasis`를 선택으로 두지만, 이 구현은 `expectedBasis.twinVersion`이 없으면 `400`이다. `AI-14`(질의 가능 범위)가 돌려준 `basis`를 그대로 넘기면 된다 — 계약이 그렇게 쓰도록 정의한다 (`AI-14` §5).

2. **조회 후에 확인한다.** `FIN-I02`가 돌려준 `basis.versionNo`가 고정한 값과 다르면 `409 VERSION_CONFLICT`다. 사용자 화면이 오래된 것이므로 새로고침을 유도한다.

이 조합이 **틀린 답을 만들지는 않는다.** 화면과 답변의 버전이 어긋나는 경우를 잡아내기 때문이다. 다만 두 가지가 남는다.

- 클라이언트가 버전을 주지 않으면 질문 자체가 안 된다 (계약상 선택 필드인데 필수가 됐다)
- 확인이 조회 뒤에 오므로, 어긋난 요청도 조회 비용을 한 번 쓴다

### 검토한 선택지

| 안 | 내용 | 판단 |
|---|---|---|
| A | `FIN-I01` 로 최신 버전을 묻는다 | **지금은 쓸 수 없다.** 계약은 `latest` 를 허용하지만(§1) **제공자가 없고**(`financial/twin` 이 빈 패키지, `TWIN-01~06` 김민서), 돌려주는 것이 Twin Snapshot 전체라 진입 화면이 쓰기에 무겁다 |
| B | `scenario_version.base_twin_version_no` Migration | **부분해.** 계획을 지정하지 않은 질문은 여전히 해결되지 않는다 |
| C | 요청이 기준 버전을 준다 — 계약에서 `expectedBasis`를 **필수**로 확정 | **채택** |

### 결정 — C. `expectedBasis.twinVersion` 을 필수로 한다

**서버가 고정할 수 없는 값을 선택 필드로 두면 "안 주면 무엇을 기준으로 답하는가"에 답이 없다.** 지금 구현이 이미 필수로 동작하므로, 계약을 그에 맞춰 코드–문서 불일치를 없앤다.

값의 출처는 이미 정해져 있다 — `AI-14`(질의 가능 범위)의 `basis`를 그대로 넘긴다. `AI-14` §5가 그렇게 쓰도록 정의한다.

**임의의 버전을 보내도 안전하다.** 범위는 헤더가 정하고(`OQ-013`), 조회 후 `FIN-I02`가 보고한 버전과 대조해 다르면 `409 VERSION_CONFLICT`다. 남의 데이터를 볼 수단이 되지 않는다.

**`FIN-I01` 이 구현돼도 이 결정은 바뀌지 않는다.** 그 계약이 돌려주는 것은 계산 입력용 Twin Snapshot 전체이고, 챗봇 요청마다 그것을 받을 이유가 없다. **최신 버전을 아는 주체는 화면이고, 그 값은 `AI-14` 가 준다.**

> [!NOTE]
> 2026-09-10 정정 — 이 항목의 초안은 `BR-020` 을 "서버가 최신을 해석하지 않는다"로 읽었다. **`BR-020` 은 그런 말을 하지 않는다** (원문: "장기 Job 은 시작 시점 Twin 버전으로 완료한다"). `FIN-I01` 은 계약상 `latest` 를 허용한다 (`api-spec/internal/financial.md` §1). 같은 오독이 `TwinSnapshotPort` javadoc 에도 있었고 함께 고쳤다. 결정 C 자체는 유효하다 — 근거만 사실로 바꿨다.

남은 개선 여지는 `409` 왕복뿐이다. 조회 전에 버전을 대조하려면 "최신 버전만 돌려주는" 계약이 따로 필요한데, 지금 그것을 만들 이유가 없다 — 어긋난 요청은 드물고(화면이 방금 `AI-14` 를 불렀다) 잘못된 답을 내지도 않는다.

> [!WARNING]
> **위 마지막 문단의 전제가 틀렸다** (2026-09-10 확인). `AI-14` 도 Simulation Service 소관이라 최신 Twin 버전을 스스로 알 수 없다. "최신 버전만 돌려주는 계약"은 선택적 최적화가 아니라 `AI-14` 의 **전제 조건**이며, `FIN-I04` 로 신설했다 — [`OQ-026`](#oq-026--ai-14-도-최신-twin-버전을-알-수-없다-oq-020-의-전제-오류).
>
> `expectedBasis.twinVersion` 을 필수로 한 결정(C)과 조회 후 `409 VERSION_CONFLICT` 로 대조하는 설계는 **그대로 유효하다.** 바뀐 것은 "그 값을 `AI-14` 가 어떻게 얻는가"뿐이다.

**반영 위치**: `docs/api-spec/endpoints/ai.md`(`AI-11` §1 요청 표 + 오류 표) · `docs/specs/2026-09-09-chatbot-answer-orchestration.md`(설계 9) · `backend/simulation-service/.../ai/chat/presentation/ChatQuestionRequest.java`


---

## OQ-026 — `AI-14` 도 최신 Twin 버전을 알 수 없다 (`OQ-020` 의 전제 오류)

**상태**: `RESOLVED` (2026-09-10, 고대영 — `AI-14` 계약 담당)

### 문제

`OQ-020` 은 `AI-11` 의 `expectedBasis.twinVersion` 을 필수로 확정하면서 그 값의 출처를 `AI-14`(질의 가능 범위 조회)로 지정했다. 그리고 이렇게 끝냈다.

> 조회 전에 버전을 대조하려면 "최신 버전만 돌려주는" 계약이 따로 필요한데, 지금 그것을 만들 이유가 없다

**이 문장은 `AI-14` 가 최신 버전을 이미 안다고 전제했다. 그 전제가 틀렸다.**

`AI-14` 도 Simulation Service 소관이고(`docs/api-spec/endpoints/ai.md` — "담당 서비스: Simulation Service"), Simulation 은 `financial` 스키마를 읽을 수 없다 (CLAUDE.md §6). `OQ-020` 이 검토한 경로가 그대로 다시 막힌다.

| 경로 | 상태 |
|---|---|
| `financial` 스키마 직접 조회 | **금지** (CLAUDE.md §6) |
| `FIN-I01` Twin Snapshot | 계약상 `latest` 를 허용한다(§1). 다만 **제공자가 없고**, 돌려주는 것이 반복 흐름·예정 흐름·잔액까지 담은 **계산 입력 전체**라 진입 화면용이 아니다 |
| `FIN-I02` 챗봇용 Safe Context | 버전을 돌려주지만 **월별 집계를 함께 계산한다.** 버전 하나 때문에 부르기엔 무겁고, `from`·`to` 를 억지로 지어내야 한다 |
| `FIN-I03` 진단 요약 | 25초 예산의 AI 호출까지 포함한다. 논외 |

두 번째 문제도 있다. `AI-14` 의 `basis.stale` 판정에는 **계획이 딛고 선 Twin 의 버전 번호**가 필요한데, `simulation.scenario_version.base_twin_version_id` 는 내부 PK 만 들고 있다 (`OQ-014` 와 같은 뿌리).

### 검토한 선택지

| 안 | 내용 | 판단 |
|---|---|---|
| A | `FIN-I02` 를 1개월 구간으로 불러 `basis` 만 꺼내 쓴다 | **채택하지 않음.** 쓰지도 않을 월별 집계를 매번 계산시킨다. 그리고 `from`·`to` 에 의미 없는 값을 넣어야 하는데, 그 값이 로그·감사에 남으면 "왜 이 기간을 조회했는가"가 설명되지 않는다 |
| B | `AI-14` 를 Financial Service 로 옮긴다 | **채택하지 않음.** `capabilities`·`suggestedQuestions`·계획 권한 판정은 전부 `simulation` 스키마와 Tool Registry 에 있다. 옮기면 Financial 이 시나리오를 알아야 한다 |
| C | `scenario_version` 에 `base_twin_version_no` 컬럼 추가 (Migration) | **부분해.** 계획을 지정하지 않은 경우의 최신 버전 문제는 그대로 남는다. `OQ-020` 의 B안과 같은 한계 |
| D | **경량 내부 계약 `FIN-I04` 신설** — 최신 확정 Twin 의 `version_no`·`as_of_at`, 그리고 지정한 `twin_version_id` 의 번호를 돌려준다 | **채택** |

### 결정 — D. `FIN-I04` 를 만든다

`OQ-020` 이 "만들 이유가 없다"고 판단한 것은 **`409` 왕복을 줄이는 최적화**로서였다. 그 판단은 그 맥락에서 옳았다. 하지만 지금 필요한 것은 최적화가 아니라 **`AI-14` 의 전제 조건**이다 — 이 계약이 없으면 챗봇 진입 자체가 불가능하다.

`FIN-I04` 는 **버전 번호와 시각만** 돌려준다. 금액을 하나도 담지 않아 `FIN-I01`(계산 입력)·`FIN-I02`(설명 근거)와 책임이 겹치지 않는다.

`versionId` 선택 파라미터로 PK → 번호 변환을 함께 제공해 `OQ-014` 의 잔여물을 해소한다. **`stale` 판정 자체는 Financial 이 하지 않는다** — Financial 은 시나리오를 모른다. 두 숫자를 주고 비교는 Simulation 이 한다.

### 함께 결정 — `basis.stale` 의 뜻

계약의 정의는 "최신 Twin 보다 오래됐는지"다. 그런데 `AI-14` 는 **항상 최신을 고정**하므로 글자 그대로 읽으면 이 필드는 언제나 `false` 이고, 계약 §4 의 프런트 처리("`stale=true` 이면 오래된 기준임을 표시하고 최신 기준으로 다시 조회")는 **도달할 수 없는 분기**가 된다.

의미가 성립하는 유일한 읽기는 `basis` 전체(Twin + Scenario)를 대상으로 보는 것이다.

```
stale = (scenarioId 를 지정했고) && (그 계획의 base twin version < 최신 twin version)
```

계획을 지정하지 않으면 `basis` 는 최신 Twin 그 자체이므로 `false` 다. 이 판정은 실제로 쓸모가 있다 — "이 계획의 숫자는 오래된 자료로 계산됐다"를 알리고 `RES-04` 재평가로 유도한다.

### 남는 한계 — `reasonCode` 에 맞는 값이 없다

`scenarioId` 를 지정하지 않아 `PLAN_RESULT_READ` 를 쓸 수 없을 때, 계약이 못박은 6개 값 중 "조회할 대상을 지정하지 않았다"에 해당하는 것이 없다. 가장 가까운 `NO_DATA_AVAILABLE` 을 쓴다.

**값을 늘리지 않는다.** 프런트가 모르는 코드를 받으면 안내 문구를 분기할 수 없다. 외부 상권 Adapter(`INF-001`)가 붙을 때 이 목록을 다시 본다.

**반영 위치**: `docs/api-spec/internal/financial.md`(`FIN-I04` 신설) · `docs/api-spec/internal/README.md`(목록) · `docs/api-spec/endpoints/ai.md`(`AI-14` §2 `stale`·`reasonCode` 매핑·오류표) · `docs/specs/2026-09-10-ai-query-context.md` · `OQ-020`(전제 정정 링크)

---

## OQ-027 — `AI-11` 이 `409 TWIN_NOT_READY` 를 반환할 수 없다 (계약 둘이 정면 충돌)

**상태**: `OPEN` — **김민서**(`FIN-I02` 제공자) · **고대영**(`AI-11` 계약) 공동 결정 필요

### 문제

같은 상황에 대해 두 계약이 반대를 규정한다.

| 문서 | 규정 |
|---|---|
| `api-spec/endpoints/ai.md` (`AI-11` 오류표) | `409 TWIN_NOT_READY` — "확정 Twin 이 없어 질의 근거를 고정할 수 없음" |
| Spec `2026-09-09-chatbot-answer-orchestration.md` E14 | "확정 Twin 없음 → `409 TWIN_NOT_READY`" |
| `api-spec/internal/financial.md` (`FIN-I02` §4) | **"`409`·타임아웃은 오류로 전달하지 않는다."** `409 TWIN_NOT_READY` → `UNAVAILABLE` + `NO_DATA_AVAILABLE` |

구현은 `FIN-I02` §4 를 따른다 — `StoreFinancialReadTool` 이 `409` 를 "데이터 없음"으로 삼키고 빈 payload 를 돌려준다. 따라서 **`AI-11` 은 `TWIN_NOT_READY` 를 절대 반환하지 않는다.** Spec E14 는 구현되지 않았고 그것을 검증하는 테스트도 없다.

### 왜 그냥 두면 안 되는가

`AI-15`(진단 요약)는 같은 상황에 `409` 를 쓴다. 그런데 같은 문서 `ai.md` 가 **"두 API 가 다르게 동작하면 프런트가 분기를 두 벌 만들어야 한다"** 는 원칙을 선언해 놓았다. 지금 그 원칙이 깨진 상태다.

### 선택지

| 안 | 내용 | 영향 |
|---|---|---|
| A | `AI-11` 오류표에서 `409` 행을 삭제하고 Spec E14 를 정정 | 문서 3곳. **코드 변경 없음.** 다만 `AI-15` 와 동작이 갈라진 채 남는다 |
| B | `FIN-I02` §4 를 고쳐 `409` 를 그대로 올리고 `AI-11` 도 `409` 를 낸다 | `FIN-I02` 계약 + `StoreFinancialReadTool` + 테스트. `AI-15` 와 일치한다. 대신 **다른 근거로 답할 수 있는 질문도 실패**한다 |
| C | Twin 부재를 `AI-14` 에서 미리 잡는다 — 진입 시 `409`, 질문 시에는 `200` | `AI-14`(`FIN-I04`)가 이미 `409 TWIN_NOT_READY` 를 낸다. 화면이 챗봇에 들어오지도 못하므로 `AI-11` 의 `409` 는 실제로 도달 불가능한 경로가 된다 |

### 추천 — C 를 사실로 인정하고 A 로 문서를 맞춘다

`AI-14` 가 진입 시 `409` 를 내므로 사용자는 Twin 이 없는 상태로 질문 화면에 도달하지 않는다. `AI-11` 의 `409` 는 이미 죽은 분기다. B 는 "재료비는 못 보지만 계획 위험은 답할 수 있는" 질문까지 실패시켜 `FR-AI-017`·`FR-AI-018` 과 어긋난다.

**결정 전에는 구현을 바꾸지 않는다.** 현재 동작(`FIN-I02` §4 준수)을 유지한다.

---

## OQ-028 — `AI-11` 응답이 계약 필드 여러 개를 담지 않는다

**상태**: `OPEN` — **박재명**(FE 소비자) · **고대영**(계약) 확인 필요

### 문제

`ai.md` `AI-11` §2 응답 표와 `ChatAnswerResponse` 구현이 어긋난다.

| 계약 필드 | 구현 | 비고 |
|---|---|---|
| `basis.asOf` · `basis.stale` | **없음** | `ai.md` 프런트 처리(§5)가 명시적으로 요구한다 |
| `warnings[].message` | **없음** | 코드만 나가고 문구가 없다 |
| `sources[].provider` · `dataset` · `region` · `period` · `updatedAt` · `retrievedAt` · `freshness` | **없음** | 외부 상권 자료용. `BR-045` 가 "제공 기관·지역·기간·갱신 시점을 표시" 를 요구한다 |
| `sources[].navigation` | **의도적으로 삭제** | 코드 주석에만 근거가 있고 Spec 에는 없다 |

`navigation` 삭제 근거는 타당하다 — "화면 경로는 프런트 라우팅이고, 서버가 문자열로 만들면 라우팅을 바꿀 때마다 배포가 묶인다". 그러나 `ai.md` §6 백엔드 메모는 반대로 **"Backend 가 생성한 허용된 내부 경로 또는 외부 제공기관 URL만 반환하며 LLM 이 임의 URL 을 만들지 못하게 한다"** 고 못박았다. **둘 중 하나를 고쳐야 한다.**

### 선택지

| 안 | 내용 |
|---|---|
| A | 계약을 구현에 맞춘다 — `navigation`·외부 자료 필드를 `AI-11` §2 에서 삭제하고, 외부 Adapter(`INF-001`)가 붙을 때 다시 넣는다. `basis.asOf`·`stale` 과 `warnings[].message` 는 **지금 채운다** (값의 출처가 이미 있다) |
| B | 계약을 전부 구현한다 |

### 추천 — A

`sources[].navigation` 을 서버가 만들면 프런트 라우팅 변경이 백엔드 배포에 묶인다. 외부 자료 필드는 **채울 데이터 자체가 없다**(`COMMERCIAL_AREA_READ` 미연동) — 지금 넣으면 전부 `null` 인 필드가 계약에 남는다. 반대로 `basis.asOf`·`stale` 은 `FIN-I02` 응답에 이미 있고 `AI-14`(`FIN-I04`)가 같은 값을 만들므로 채우는 편이 낫다.

**FE 소비자 확인이 필요한 이유**: `navigation` 이 없으면 프런트가 `resourceType` + `referenceId` 로 경로를 만들어야 한다. 그 조합이 화면에서 실제로 충분한지는 소비자가 판단한다.

---

## OQ-029 — `FIN-I02` 의 `cashIn` 이 POS 매출을 현금 유입으로 셀 수 있다 (`BR-001`)

**상태**: `OPEN` — **김민서**(`financial` 스키마·데이터 규칙 소유) 결정 필요

### 문제

`BR-001` — "POS 매출은 매출 발생 정보이며 실제 계좌 현금 유입으로 간주하지 않는다."
`BR-003` — "실제 입금이 확인되면 계좌 거래가 현금 잔액 계산의 기준이다."

스키마도 같은 말을 한다.

```
V1__init_financial.sql:1265
COMMENT ON COLUMN financial.cash_flow_event.affects_cash_balance IS
  'BR-001 POS 매출은 매출 발생 정보이며 계좌 현금 유입이 아니다. BR-003 실제 입금이 잔액 기준'
```

그런데 `FinancialContextReader` 의 집계 SQL 은 `affects_cash_balance = TRUE` 인 행만 읽고, 그 안에서 `direction = 'IN'` 이면 `event_type` 과 무관하게 전부 `cashIn` 에 더한다. 두 가지 중 하나가 된다.

- `POS_SALE` 이 `affects_cash_balance = TRUE` 면 → **`cashIn` 이 매출과 정산 입금을 이중으로 센다** (`BR-001` 위반)
- `POS_SALE` 이 `affects_cash_balance = FALSE` 면 → SQL 조건에 걸려 **`sales` 가 항상 0** 이 된다

`sales`(손익 축)와 `cashIn`(현금 축)이 같은 필터를 공유하는 것이 원인이다.

### 테스트가 잘못된 쪽을 정답으로 고정했다

`FinancialContextReaderTest` 의 `salesAndMaterialCost` 가 `POS_SALE` + `direction=IN` + `affects_cash_balance=TRUE` 행을 넣고 `cashIn == sales == 32,400,000` 을 단언한다. **`BR-001` 을 지키는 데이터로는 이 테스트가 통과하지 않는다.**

### 선택지

| 안 | 내용 |
|---|---|
| A | 손익 축(`sales`·`materialCost`·`laborCost`·`rent`)과 현금 축(`cashIn`·`cashOut`·`netCashFlow`)의 필터를 분리한다. 현금 축만 `affects_cash_balance = TRUE` 를 건다 |
| B | Twin 생성 시 `POS_SALE` 에 `affects_cash_balance = FALSE` 를 넣도록 정하고, 그 전제 위에서 A 를 적용한다 |
| C | 현재 동작을 정본으로 인정하고 `BR-001` 을 개정한다 |

### 추천 — B (A 포함)

`affects_cash_balance` 컬럼이 존재하는 이유가 `BR-001` 이고 주석이 그렇게 적혀 있다. 다만 **Twin 을 만드는 코드가 아직 없어**(`financial/twin` 이 빈 패키지, `TWIN-01~06`) 실제로 어떤 값이 들어갈지 정해지지 않았다. 그 값을 정하는 것이 김민서의 결정이고, `FIN-I02` 의 집계는 그 결정을 따라야 한다.

**지금 고치지 않는 이유**: 어느 쪽으로 고쳐도 Twin 생성 규칙과 어긋나면 다시 고쳐야 한다. 골든 픽스처가 잘못된 전제를 굳히고 있다는 사실만 먼저 기록한다.

---

## OQ-030 — `warnings` 가 실제로는 절대 채워지지 않는다 (`FR-AI-017` 미충족)

**상태**: `OPEN` — **고대영** (설계 판단. 다음 작업 범위 결정용)

### 문제

`ChatAnswerService.availableTools()` 는 `AVAILABLE` 인 Tool 만 계획 대상으로 넘기고, `planTools()` 가 그 목록에 없는 제안을 버린다. 그래서 **비가용 기능은 `ToolExecutor` 에 도달하지 못하고**, `CapabilityGate.blockReason()` 이 호출되지 않으며, `warnings` 는 항상 빈 배열이다.

따라오는 결과:

- `FR-AI-017` 인수 조건 "**연동 불가 시 이용 불가를 명확히 안내한다**" 미충족 — 사용자는 외부 상권 자료가 왜 안 쓰였는지 알 수 없다
- Spec 설계 7 의 "동의 없음이 미연동보다 먼저 판정된다" 는 **도달 불가능한 코드**다
- `CapabilityResolver` 는 `CapabilityStatus` 만 만들고 `CapabilityReason` 을 만들지 않아 사유를 담을 수단 자체가 없다

`ChatAnswerServiceTest` 의 "일부 근거만 있어도 답한다" 는 `ToolExecutor` 를 통째로 스텁하고 `unavailable` 결과를 직접 주입해 통과한다 — **실배선에 존재하지 않는 동작을 증명하고 있다.**

### 선택지

| 안 | 내용 |
|---|---|
| A | `CapabilityResolver` 가 `reasonCode` 를 함께 산출하고, `ChatAnswerService` 가 비가용 기능을 **경고로 직접 만든다** (게이트를 거치지 않는다) |
| B | 비가용 Tool 도 계획에 넣어 게이트까지 보내고 거기서 경고를 받는다 |

### 추천 — A

`AI-14` 작업(`S15P21A308-391`)이 어차피 `CapabilityResolver` 에 `reasonCode` 산출을 추가한다. 그 결과를 챗봇 경로에서도 쓰면 A 는 작은 변경이다. B 는 "쓸 수 없는 줄 알면서 실행을 시도한다"는 낭비를 되살린다.

**`AI-14` 구현 후에 착수한다** — 같은 재료를 두 번 만들지 않기 위해서다.

---

## OQ-021 — 고정 Seed 기준월(`2026-09`)과 실행 시점 `asOf`가 어긋난다

**상태**: `OPEN` — 최태선(INF-003 Seed) · 김민서(BE-020 기본 예상 / BE-024 Dashboard 기준월) 결정 필요

**관련 요구사항**: FR-DATA-022(고정된 12개월 기간·불변 버전), FR-TWIN-012 / BR-030(기본 예상), FR-BT-004(평가 기준 월 명시), NFR-001(동일 입력 동일 결과)

### 어떻게 드러났나

2026-09-10 INF-003 Spec(`docs/specs/2026-09-09-golden-seed-fixture.md`) 기획 검토 중.

- Seed 1.0.0은 `2025-09-01~2026-08-31` 고정, Simulation 기준월 `2026-09` 고정이다 (FR-DATA-022가 "고정된 12개월 기간"을 요구).
- Twin 생성·Dashboard·기본 예상은 `forecastBasis.asOf / baseMonth`를 쓰며(`docs/api-spec/financial-calculation.md`), 현재 구현·명세는 실행 시점을 기준으로 한다.
- 기존 `SeedDataset`은 기준월을 "생성 시점의 지난달 말일"로 잡아 이 문제를 회피했지만, 날짜가 이동하면 골든 정답이 성립하지 않는다.

시연이 2026-10 이후면 MOCK 사업장은 마지막 실제 데이터(2026-08)와 오늘 사이에 공백 월이 생긴다. Dashboard "실제 12개월"에 빈 달이 보이고 기본 예상 입력 기간도 밀린다.

### 선택지와 영향

1. **MOCK DataSource는 `asOf`를 Seed manifest의 기준월로 고정한다.** Twin·Dashboard·기본 예상이 DataSource의 `adapterMode=MOCK`이면 실행 시점 대신 `seedVersion`의 기준월을 쓴다. 골든 정답이 날짜와 무관하게 유효하다. BE-020/BE-024·TWIN 계약에 "기준 시각 출처" 필드 또는 규칙이 추가된다. 화면에 "시연 데이터 기준월 2026-09" 표기가 필요하다.
2. **Seed 날짜를 적재 시점에 상대 이동한다.** 화면은 자연스럽지만 FR-DATA-022의 "고정 기간"과 골든 정답(원 단위 일치)이 깨진다. 영업일·공휴일·정산 지연 같은 달력 의존 사례가 이동하면 값이 달라진다. 비추천.
3. **시연 시점에 맞춘 새 Seed 버전(예: 1.1.0, 기간 `2025-11~2026-10`)을 추가로 만든다.** Fixture 규칙은 지키지만 골든 정답을 두 벌 유지해야 하고, 시연 날짜가 바뀌면 또 만든다.

**추천**: 1번. Seed의 존재 이유가 "같은 Engine 버전에서 같은 시연 결과 재현"(기획서 §대체 경로)이므로 데이터가 아니라 기준 시각을 고정하는 쪽이 맞다.

**결정 전 구현 방침**: INF-003은 Fixture 날짜를 고정한 채 만든다. 기준 시각을 어디서 읽을지는 결정 후 BE-020/BE-024 쪽 Spec으로 붙인다.

**반영해야 할 곳(결정 시)**: `docs/api-spec/financial-calculation.md` §forecastBasis, `docs/api-spec/endpoints/twin.md`, `docs/requirements/FR-TWIN.md` 영향 확인, `docs/specs/2026-09-09-golden-seed-fixture.md` §기준월과 실행 시점.

---

## OQ-022 — 프로덕션이 30일 축 뒤에 12개월을 붙여 13개월을 만든다

**상태**: `RESOLVED` (2026-09-10) — **BE-023 에서 함께 고친다.** 결정 사항이 아니라 구현 부채다.

**관련 요구사항**: FR-SIM-003, FR-TWIN-007 (둘 다 Highest), `docs/FINANCIAL_SIMULATION_POLICY.md` §36·§259

### 어떻게 드러났나

2026-09-10 INF-003 골든 Fixture 리뷰 중. 골든이 Engine 을 그대로 복제해 만들어졌던 탓에
**요구사항 위반을 정답으로 굳히고 있었다.**

`PlanningPeriod.buckets()` 는 커서 하나로 일단위와 월단위를 이어 만든다. 일단위 30칸이
9월을 다 쓰고 커서를 10월로 옮겨 두기 때문에 월단위가 10월부터 시작한다.

```java
// SimulationJobWorker.java:273 — 두 축을 한 번에 부른다
PlanningPeriod period = new PlanningPeriod(fetched.baseDate(),
        PlanningPeriod.DEFAULT_DAILY_DAYS, input.horizonMonths());
```

기준일 2026-09-01 이면 월단위 축이 **2026-10~2027-09** 가 된다. 기준월(2026-09)이 월별 결과에
없고, 일단위 30일과 합쳐 사실상 13개월이다.

### 왜 결정 사항이 아닌가

요구사항과 API 계약이 **이미 두 축 분리를 정해 뒀다.** 고를 것이 없다.

| 정본 | 문구 |
|---|---|
| `FR-TWIN-007` 인수조건 | "2026-09 기준이면 **2026-09~2027-08 의 12칸**이다. 30일 뒤에 12개월을 붙이지 않고…" |
| `FR-SIM-003` 인수조건 | "12개월 축에 30일을 추가하지 않고…" |
| `FINANCIAL_SIMULATION_POLICY.md` §259 | "월별 2026-09~2027-08, **13개월 생성 금지**" |
| `api-spec/endpoints/sim.md` (Develop) | "이 상세는 기준월 포함 12개월 시뮬레이션과 **기간이 겹치며 앞에 붙는 추가 30일이 아니다**" |

두 축은 **겹치는 것이 정상**이다. 같은 9월을 "다음 30일 상세" 로도 보고 "12개월 중 첫 달" 로도 본다.
코드가 하나의 연속 타임라인으로 취급한 것이 오류다.

### 어디를 고치나 (BE-023)

**Engine 은 고치지 않는다.** `new PlanningPeriod(baseDate, 0, 12)` 가 이미 `2026-09~2027-08` 을
정확히 만든다. 잘못된 것은 두 축을 한 번에 부르는 호출부다.

1. `SimulationJobWorker` — 한 번 호출을 두 번으로 나눈다.

   ```java
   SimulationOutcome daily   = engine.run(snapshot, new PlanningPeriod(baseDate, 30, 0), List.of());
   SimulationOutcome monthly = engine.run(snapshot, new PlanningPeriod(baseDate, 0, input.horizonMonths()), List.of());
   ```

   진행 표시용 구간 수는 30+12=42 로 지금과 같다.

2. `SimulationResult` — 판정 컬럼이 한 벌뿐인데 계약(`SIM-02` 의 `dailyRisk`·`monthlyRisk`)은
   두 벌을 요구한다. `granularity` 컬럼을 추가해 Run 당 DAILY/MONTHLY 2행으로 두는 것을 권한다
   (새 Migration 1개). 조회 시 재계산하는 방식은 `simulation_result` 의 "Engine 값을 그대로 옮긴다"
   원칙과 NFR-001 재현성을 깨므로 쓰지 않는다.

   `api-spec/financial-calculation.md` 가 `minimumReserveMargin` 을 **30일 일별** 최저 잔액 기준으로
   못박고 "월말 값을 일별 위험으로 덮어쓰지 않는다" 고 하므로 두 벌을 따로 보관하는 것이 계약에 맞다.

### INF-003 에서 고치지 않은 이유

`SimulationResult` 저장 구조와 `SIM-02` 응답은 BE-023·BE-024 소유다. Fixture 업무인 INF-003 에서
Migration 을 추가하고 Job Worker 를 고치면 최소 변경 원칙(CLAUDE.md §8)을 어긴다.

대신 골든이 요구사항 축으로 서 있다. `GoldenBaselineTest` 가 "월단위 축은 기준월 포함 12칸,
2027-08-31 에 끝난다" 를 테스트로 고정했으므로 BE-023 이 따라오면 그대로 맞고,
그 전까지는 **차이 자체가 이 부채의 증거**로 남는다. 손검산 근거는
`infra/seed/hand-check/1.0.0.md` §4 에 있다.

**2026-09-10 사용자 확인**: `sim.md` 를 포함한 Simulation 영역이 모두 같은 담당(최태선)이며
BE-023 에서 위 2단계를 함께 반영하기로 했다.

**2026-09-10 추가 제약 (BE-023 범위 정리 중 확인)**: 위 2단계의 "Run 당 DAILY/MONTHLY 2행"
권고는 **`resultId` 계약과 충돌한다.** `simulation.simulation_result.public_id` 가 API 의
`resultId`(`res_ULID`)이고, `SIM-02` 는 **하나의 `resultId` 응답에 `dailyRisk` 와 `monthlyRisk`
를 함께** 담는다. `SIM-03` 도 `/simulation-results/{resultId}/daily` 로 같은 id 를 쓴다.
2행으로 나누면 `resultId` 가 둘이 되어 두 계약이 깨진다.

따라서 저장 형태는 **① 한 행에 일별·월별 지표를 서로 다른 컬럼으로 두기** 또는
**② 2행 + 대표 행 하나만 `public_id` 보유** 중에서 BE-023 Spec 이 고른다. 이 OQ 의 결정
(축 분리·조회 시 재계산 금지)은 그대로 유지되며 바뀌는 것은 물리 저장 형태뿐이다.

함께 확인된 것: `simulation_result.safety_margin` 의 COMMENT 가
`BR-007 최저 예상 잔액 - 최소 유지 잔액 (FR-SIM-009)` 인데, 확정 계약에서 **BR-007 은 월별
목표 마진(`minimumGoalMargin`)** 이고 `최저 잔액 - 최소 유지 잔액` 은 **일별
`minimumReserveMargin`** 이다. 한 컬럼이 서로 다른 두 지표를 가리키므로 BE-023 에서
컬럼과 주석을 함께 분리한다.

---

## OQ-034 — `recurringFlows`에 시각이 없어 `asOf` 당일 발생분의 반영 여부를 가릴 수 없다

**상태**: `OPEN` — 최태선(BE-022) 결정, Financial(FIN-I01 소유) 확인 필요

**관련 요구사항**: FR-TWIN-007("잔액 기준 **시각** 이전의 당월 실제 누적과 그 이후 잔여 예상을
중복 없이 결합"), `docs/api-spec/endpoints/twin.md`·`sim.md`("같은 흐름을 두 번 세지 않는다"),
BR-002, BR-003, NFR-001

### 어떻게 드러났나

2026-09-10~11 BE-022 REVIEW 2·3차. 기준월 칸은 `monthToDate`(= `[기준월 1일, asOf]`의 실제
누적)와 `entries`(= `asOf` 이후 잔여 예상)를 합쳐 만든다. 그 경계가 `asOf`인데, 초기 구현은
어댑터가 `asOf`와 `expectedAt`을 `.toLocalDate()`로 잘라 **시각을 버리고** 있었다. 그래서
당일 흐름이 실제 누적에 이미 잡혔는지 가릴 수 없었고, 세 번에 걸쳐 방향만 바뀌었다 —
당일 포함(이중 계산) → 당일 전체 제외(누락).

3차 검토에서 전제 자체가 틀렸음이 확인됐다: `docs/api-spec/internal/financial.md` §2는
`asOf`와 `expectedFlows[].expectedAt`을 **datetime**으로 정의하고 "첫 버킷은 **이 시각 이후**
흐름부터 합산한다"고 못박는다. 응답 예시의 `asOf`도 `09:00`·`10:00` 같은 **일 중간** 값이라
"하루의 끝"으로 볼 수도 없다. 즉 경계 정보는 계약에 **이미 있었고 구현이 버린 것**이었다.

**해결된 부분**: 어댑터(`RestTwinSnapshotClient.monthlyEntries`)가 instant끼리 비교하도록
고쳤다. `expectedFlows`는 `expectedAt <= asOf`면 버리고 그 이후면 남긴다 — 같은 날이어도
원 단위로 정확하다(중복도 누락도 없다). 엔진은 시각을 갖고 있지 않으므로 판정을 하지 않고
`date < balanceAsOf`만 방어적 하한으로 둔다.

**남은 것 — 이 OQ의 실제 범위**: `recurringFlows`는 `dayOfMonth`만 주고 **시각이 없다.**
발생일이 `asOf` 당일이면 이미 실제 누적에 잡혔는지 가릴 방법이 계약에 없다. 현재 구현은
`monthToDate`가 `[기준월 1일, asOf]`를 담당한다는 계약에 맞춰 **그 날 발생분을 버린다.**
그 결과 그날 늦게 잡힌 반복비를 놓칠 수 있다.

**주의 — 어느 쪽도 "안전한 방향"이 아니다.** 버려지는 것이 유입이면 잔액을 과소평가하지만,
**유출이면 과대평가**해 Cash Gap·최소 유지 잔액 위반을 늦게 잡거나 놓친다. 반대로 포함시키면
그 반대로 틀린다. 어느 쪽으로 틀릴지는 그날의 순부호에 달렸으므로 한쪽을 "보수적"이라고
정당화할 수 없다.

### 선택지와 영향

1. **현행 유지 — `recurringFlows`의 `asOf` 당일 발생분을 버린다.** 추가 작업 없음.
   `monthToDate` 계약과 일관되지만, 그날 늦게 잡힌 반복비를 놓친다(부호에 따라 양방향 오차).
2. **FIN-I01 `recurringFlows`에 시각 또는 "이미 반영됨" 플래그를 추가한다.** 근본 해결이다.
   Financial 소유 계약 개정이 필요하고 `FIN-I01`·`TWIN-05`·`SIM-02` 검증 항목이 함께 바뀐다.
3. **`monthToDate`에 "반복비 포함 여부"를 명시하도록 계약을 좁힌다.** 시각을 추가하지 않고도
   경계를 확정할 수 있다. 2번보다 변경 폭이 작지만 여전히 Financial 합의가 필요하다.

**추천**: 3번. 시각 필드를 새로 만들지 않고도 "그 날 반복비를 `monthToDate`가 셌는가"만
계약에 적으면 모호성이 사라진다. 결정 전까지는 1번(현행)을 유지하되, 이 한계를 결과
`limitations`에 남길지도 함께 정한다.

**일별 축(BE-021)에 대하여**: `runDaily`는 `actualCashIn` 같은 별도 누적 필드 없이
`openingBalance` 하나로 시작하지만, 그 값 역시 `asOf` 시점 잔액이므로 당일 흐름을 첫 칸에
접으면 같은 종류의 겹침이 생길 수 있다. 3차 검토가 이 점을 지적했다 — 일별 축에도 같은
경계 규칙을 적용할지는 이 OQ의 결정과 함께 판단한다(BE-021 Spec도 미Merge다).

**번호 부여 근거**: 처음엔 `OQ-032` 로 신설했다(당시 `origin/Develop` 의 다음 번호가 032였고
교차 브랜치 확인도 했다). 그런데 그 사이 `AI-06`(`S15P21A308-294`) 브랜치가 **먼저 머지**되며
032 를 가져가, 병합 시점에 `OQ-034` 로 재번호했다 — 이미 머지된 쪽이 우선이다. OQ-033 은
같은 작업 트리의 BE-023 건이 쓰고 있어 건너뛰었다. "갱신 규칙" 의 교차 브랜치 확인을 해도
**확인 시점 이후 머지되는 브랜치**는 잡히지 않는다는 사례로 남긴다.

**반영해야 할 곳(결정 시)**: `docs/api-spec/internal/financial.md` §FIN-I01,
`docs/specs/2026-09-10-monthly-projection-engine.md` §핵심 설계 5·§8,
`docs/specs/2026-09-10-daily-cashflow-engine.md`(일별 축에도 적용 시),
`RestTwinSnapshotClient.monthlyEntries`.

---

## 갱신 규칙

- 새 충돌·결정 필요 항목은 `OQ-###`로 추가한다 (다음 번호: **041**)
- **번호를 붙이기 전에 미병합 브랜치까지 확인한다.** `origin/Develop` 만 보면 다른 사람의
  작업 브랜치에 있는 번호가 보이지 않아 2026-09-10 에 실제로 겹쳤다:
  ```bash
  git fetch origin --prune
  for b in $(git branch -r | grep -v HEAD); do
    git show "$b:docs/open-questions.md" 2>/dev/null | grep '^## OQ-'
  done | sort -u
  ```
- 결정이 나오면 `RESOLVED`로 바꾸고 **결정 내용 · 근거 · 반영 위치 · 날짜**를 적는다
- `PROVISIONAL`을 확정으로 인용하지 않는다. 구현 근거로 쓰려면 먼저 담당자 확인을 받는다
- 상위 문서(요구사항·API 명세·Event Contract)를 고쳤으면 **반영 위치**에 그 경로를 적는다

---

## OQ-031 — 12개월 월별 전망 숫자를 Financial 이 만드는가 Simulation 이 만드는가

**상태**: `OPEN` — 김민서(BE-020 기본 예상 / TWIN-05) · 최태선(BE-022 월별 시뮬레이션) 결정 필요

**관련 요구사항**: FR-TWIN-007(기준월 포함 12칸), FR-TWIN-012 / BR-030(기본 예상 전망·계절성), FR-SIM-003(두 축 분리), BR-008, CLAUDE.md §5·§6

### 어떻게 드러났나

2026-09-10 BE-022 범위 정리 중. 월별 축의 **입력이 어디서 오는지**가 계약에 없다.

- `TWIN-05`(담당 서비스 **Financial**)가 `monthly[]` 의 `revenue`·`cost`·`cashIn`·`cashOut`·`endingBalance` 를 반환한다. FR-TWIN-012 의 계절성·추세 전망은 BE-020(Financial) 업무다.
- `SIM-02`(담당 **Simulation**)는 같은 축의 `scenarioMonthly`·`baselineMonthly` 를 반환한다.
- 그런데 `FIN-I01`(Simulation 이 받는 유일한 입력)은 `asOf` 이후 ~ `baseDate + 29일` 로 **일별 축 전용**이다. 반복·예정 흐름만 있고 월별 매출·비용 전망, 기준월 실제 누적, 부채 상환 스케줄이 없다.

즉 Simulation 은 지금 계약으로는 12개월을 계산할 입력이 없고, Financial 은 이미 같은 숫자를 만든다.

### 선택지와 영향

1. **Financial 이 월별 baseline 전망을 Snapshot 으로 넘긴다.** `FIN-I01` 에 `monthlyBaseline[]`·`monthToDate`·`debtSchedule` 을 추가한다. FR-TWIN-012 가 BE-020 업무이고 `TWIN-05` 소유가 Financial 인 현 계약과 일치한다. Simulation 은 카드 효과·잔액 연쇄·위험 판정만 한다. `FIN-I01` 계약 변경과 Financial 합의가 필요하다.
2. **Simulation 이 가정에서 직접 12개월을 전개한다.** `FIN-I01` 변경이 작지만 `TWIN-05` 와 `SIM-02` 가 같은 월을 **각자 계산**하게 되어 두 화면의 같은 달 값이 어긋날 수 있다. NFR-002(동일 결과 일관성)와 충돌한다.
3. **전망 산출을 공유 모듈로 두고 양쪽이 호출한다.** 값 일치는 보장되지만 계산 책임이 두 서비스에 걸쳐 CLAUDE.md §5 의 경계를 흐린다.

**추천**: 1번. 전망 숫자는 매출·원가 자료를 소유한 Financial 이 만들고, Simulation 은 그 Snapshot 위에서 카드 효과와 위험만 판정한다. `1 SimulationRun = 1 Twin Snapshot`(CLAUDE.md §6) 원칙과도 맞는다.

**결정 전 구현 방침**: BE-022 는 월별 전망 입력을 **필수 입력으로 요구**만 하고 출처를 정하지 않는다. 값이 없으면 0원이나 추정으로 채우지 않고 거부한다. `docs/api-spec/internal/financial.md` 의 월별 축 입력 3개는 `REVIEW` 소비자 요구로만 기재했다.

**반영해야 할 곳(결정 시)**: `docs/api-spec/internal/financial.md` §FIN-I01, `docs/api-spec/endpoints/twin.md` §TWIN-05, `docs/api-spec/endpoints/sim.md` §SIM-02, `docs/요구사항 정의서.md#work-be-022`, BE-022 Spec.

**번호 부여 근거**: 처음엔 이 문서의 다른 브랜치 참조를 확인하지 않고 `OQ-026`을 썼다가, `origin/Develop`이 이미 그 번호를 AI 계열(`AI-14`)에 쓰고 있어 `OQ-031`로 재번호했다 — "갱신 규칙"이 요구하는 교차 브랜치 확인을 건너뛴 결과다.

---

## OQ-032 — 계약상 필수인 `why[]`·`assumptions` 를 생산자 없이 어떻게 응답할 것인가

**상태**: `OPEN` — 최태선(BE-025 원인 기여도 계산) · 팀 결정 필요

**관련 요구사항**: FR-SIM-012(카드·요인별 기여도 계산), FR-SIM-022(미제공 근거는 상태·사유 표시), FR-AI-010(불일치 시 AI 응답 폐기), FR-AI-013(AI 장애 시에도 경로 유지), FR-AI-014(가정·기준 시점 표시)

### 어떻게 드러났나

2026-09-10 `AI-004`(=`AI-06` 시뮬레이션 결과 설명, `S15P21A308-294`) Spec 작성 중.

`AI-06` 응답의 네 구획 중 **둘은 채울 데이터의 생산자가 없다.**

| 구획 | 출처 컬럼 | 상태 |
|---|---|---|
| `why[]` (필수 `O`) | `simulation.simulation_result.cause_contributions` | 컬럼은 있으나 **쓰는 코드가 없다** |
| `basis.assumptions` (필수 `O`) | `simulation.simulation_result.assumption_snapshot` | 같음 |
| `whatIf` (선택 `X`) | `simulation.simulation_suggestion` | 테이블을 참조하는 main 소스가 **없다** |

확인: `SimulationResult` 엔티티가 저장하는 컬럼은 16개이고 위 둘은 포함되지 않는다. `simulation_suggestion` 은 main 소스 어디에서도 참조되지 않는다.

`why[]`·`assumption_snapshot` 의 생산자는 **`BE-025` 기본 예상·계획 1개 비교와 원인 기여도 계산 구현**(최태선 · Highest · 3 SP)이고 착수 전이다. `whatIf` 의 근거인 Engine 개선안은 **어느 업무에도 명시적으로 잡혀 있지 않다.**

### 선택지와 영향

1. **빈 값 + 사유 표시.** `why: []`, `assumptions: []`, `whatIf: null` 로 두고 `notice` 에 미연동 사유를 담는다. FR-SIM-022 의 "미제공 근거는 원래 위치에 상태/사유를 표시한다"와 일치한다. `when`·`howMuch` 는 정상 동작하므로 엔드포인트가 지금 쓸모 있고, `BE-025` 가 들어오면 **코드 변경 없이** 채워진다. 다만 계약상 필수(`O`) 필드가 빈 배열로 나가는 것을 계약 위반으로 볼 여지가 있다.
2. **`BE-025` 완료까지 엔드포인트를 내지 않는다.** 계약을 100% 만족하는 시점에만 공개한다. 대신 `AI-005`(`296`)·`AI-009`(`298`)가 `AI-004` 를 선행으로 걸고 있어 AI 계열 전체가 `BE-025` 에 묶인다.
3. **`AI-004` 범위에서 기여도를 계산한다.** `BE-025` 와 계산 주체가 둘이 되어 같은 결과에 대해 다른 값이 나올 수 있다. CLAUDE.md §5(숫자 판정은 Engine)와 충돌한다. **추천하지 않는다.**

**추천**: 1번. 근거는 FR-SIM-022 가 이미 "미연동 구획은 지우지 말고 사유를 표시하라"는 규칙을 갖고 있다는 점, 그리고 `when`·`howMuch` 만으로도 사용자에게 의미가 있다는 점이다.

### 함께 결정할 것 — `503 AI_UNAVAILABLE` 의 자리

`AI-06` 상태표에 `503 AI_UNAVAILABLE` 이 있으나, 내부 계약 `AI-I02` §6(`OQ-016` `RESOLVED`)은 AI 장애를 **`200` + `UNAVAILABLE` + 수치만**으로 흡수하라고 정한다. FR-AI-013(AI 장애 시에도 경로 유지)에 비추면 후자가 맞다. `AI-06` 의 `503` 행이 **결과 자체를 못 읽는 경우**를 뜻하는지, 아니면 계약 간 모순인지 확인이 필요하다.

**결정 전 구현 방침**: 1번으로 구현하되 읽는 자리를 미리 만들어 둔다 — `cause_contributions` 가 채워지면 코드 변경 없이 나가야 한다. **0원이나 추정으로 채우지 않고, AI 에게 원인을 추정하게 하지도 않는다** (FR-AI-010). `503` 은 이 경로에서 쓰지 않고 `UNAVAILABLE` 로 흡수한다.

**반영해야 할 곳(결정 시)**: `docs/api-spec/endpoints/ai.md` §AI-06(필수 여부·`503` 행), `docs/요구사항 정의서.md#work-be-025`, `docs/specs/2026-09-10-simulation-result-explanation.md`, 그리고 `whatIf` 생산자를 정할 업무 이슈.

**번호 부여 근거**: `origin/Develop` 의 `docs/open-questions.md` 를 확인해 다음 번호가 032 임을 보고 붙였다 (갱신 규칙의 교차 브랜치 확인).

---

## OQ-033 — `BR-006` 위반 판정이 엔진 안에서 두 갈래로 갈려 있다 (계산 규칙 vs 표시 규칙)

**상태**: `RESOLVED` (2026-09-11) — **BE-023 에서 함께 고친다.** 결정 사항이 아니라 구현 부채다.

**관련 요구사항**: BR-006, FR-SIM-006 (Highest), FR-RES-014 (Highest), FR-SIM-010, NFR-002

### 어떻게 드러났나

2026-09-11 QA-003 Phase A 리뷰 중. 같은 `simulation-service` 안에서 같은 개념(BR-006)을
서로 다른 술어로 판정하는 구현이 **둘** 있다.

```java
// CashflowTimeline.Point:73 — engine.run() 경로. 프로덕션 Worker 가 쓰고 DB 에 저장하는 값
return !closingBalance.isNegative() && closingBalance.isLessThan(minimumReserve);  // 음수 제외

// DailyLedger.Day:69 · MonthlyProjection.Month:90 — runDaily·runMonthly (BE-021·022 신규 API)
return endingBalance.isLessThan(minimumReserve);                                   // 음수 포함
```

`SimulationJobWorker:281` 이 `engine.run()` 을 호출하고 그 결과가 `SimulationResult.from()` 으로
저장되므로, **현재 DB 에 들어가는 `first_reserve_breach_at` 은 실제 최초 위반보다 늦을 수 있다.**
골든 Fixture 로 계산하면 CASE-09 월별 축에서 실제 최초 위반은 `2026-11` 인데 배타 규칙은
`2027-02`(Cash Gap 시작월)로 잡는다 — 3개월 지연이다.

### 왜 결정 사항이 아닌가

요구사항 둘이 충돌하는 것처럼 보이지만 **고도가 다르다.** 읽어 보면 갈라지지 않는다.

| 정본 | 문구 | 무엇을 규정하나 |
|---|---|---|
| `BR-006` | "예상 종료 잔액이 고정된 `minimumReserveAmount` 미만인 상태이며 Cash Gap 과 별도다" | 상태 정의 — 하한 조건 없음 |
| `FR-SIM-006` | "`minimumReserveAmount` 미만인 가장 이른 날을 반환한다 … **양수 잔액 위반을 Cash Gap 으로 표시하지** 않는다" | **계산**. 마지막 절은 라벨링 금지이지 음수를 위반에서 빼라는 말이 아니다 |
| `FR-RES-014` | "**결과 화면의 '부족' 용어**는 … 0원 미만일 때만 Cash Gap 이고, 0원 이상이지만 미만이면 위반으로 표시한다" | **화면 표시 범주**. 여기서만 배타다 |

즉 **계산은 음수 포함(BR-006·FR-SIM-006), 표시 범주만 배타(FR-RES-014)** 가 정본의 일관된 독해다.
`CashflowTimeline.Point:73` 은 표시 규칙을 계산 계층에 내려 쓴 것이고, 그 Javadoc 이 근거로
`FR-RES-014` 를 인용하는 것이 바로 그 고도 오류의 흔적이다. 고를 것이 없다.

### 같은 오독이 번진 곳

1. `infra/seed/hand-check/1.0.0.md:121` — "위반의 정의가 `0원 이상`이기 때문이다". `BR-006` 문언에
   없는 하한을 정의로 서술한다. **동결 문서라 이 작업에서 고치지 않는다** — INF-003 으로 넘긴다.
2. `GoldenBaselineTest:195` — DisplayName 이 배타 규칙을 **`FR-SIM-006` 근거로** 초록 고정한다.
   근거 오귀속이다. `engine.run()` 경로를 검증하므로 지금은 통과하지만, 그 경로가 정리되면 함께 정리한다.
3. 골든 `scenario-results.json` 의 `reserveBreach` 필드도 같은 배타 규칙으로 생성돼 있어,
   Cash Gap 이 있는 케이스에서는 개정 규칙의 정답과 다르다. QA-003 이 이 필드를 직접 대조하지 않고
   독립 재계산값으로 교차검증하는 이유다 (`GoldenScenarioRegressionTest`).

### 어디를 고치나 (BE-023)

**신규 API 는 고치지 않는다.** `DailyLedger`·`MonthlyProjection` 이 이미 정본대로다.
잘못된 것은 `engine.run()` 경로이며, BE-023 이 Worker 를 `runDaily`·`runMonthly` 로 옮기면서
함께 정리한다 (`docs/specs/2026-09-10-simulation-result-persistence.md` §구현 범위 1).

1. `SimulationJobWorker` 가 두 축을 각각 호출하도록 바뀌면 `CashflowTimeline.Point.isReserveBreach`
   는 저장 경로에서 빠진다. 남겨 둘 경우 이름을 표시 범주임이 드러나게 바꾸고(예: `isReserveBreachOnly`)
   Javadoc 의 `FR-RES-014` 인용을 "표시 범주" 로 한정한다.
2. 표시 배타 규칙이 필요한 곳은 화면 계층이다. 계산 결과(포함)에서 화면이 분기한다 — FR-RES-014 는
   그 분기를 요구하는 것이지 계산을 바꾸라는 것이 아니다.
3. `GoldenBaselineTest:195` 와 `hand-check.md:121` 의 근거 오귀속을 정정 대상으로 인계한다.

**QA-003 범위에서는 고치지 않았다.** 테스트는 이미 정본대로(포함) 단언하며, 이 OQ 는 그 판단의
근거와 남은 정리 대상을 기록한 것이다.

---

## OQ-035 — `DASH-01 forecastSummary` 와 `SIM-02 monthlyRisk` 가 같은 값을 다른 이름으로 정의한다

**상태**: `OPEN` — 박재명(DASH-01 소유) 확인 필요 · 제기: 2026-09-11 (BE-024 문서 감사)

**관련 Requirement**: `FR-TWIN-014`(같은 기준월·Result 사용) · `FR-SIM-007`(최저 잔액과 해상도) ·
`FR-SIM-010`(두 회복 시점 **각각** 계산) · `BR-007`(월별 목표 안전마진) · `BR-008`(두 해상도 분리) · `NFR-035`(용어 일관성)

**관련 문서**: `docs/api-spec/endpoints/dash.md` §2 · `docs/api-spec/endpoints/sim.md` [SIM-02] ·
`backend/simulation-service/.../engine/domain/MonthlyRisk.java`

### 문제

`DASH-01` 은 `forecastSummary` 가 `SIM-02` 의 같은 저장값이라고 못박으면서도(§6 검증 항목)
필드 이름을 다르게 정의하고 있었다.

| DASH-01 (이전) | SIM-02 `monthlyRisk` = 코드 `MonthlyRisk` |
|---|---|
| `minimumBalance` / `minimumBalanceAt` | `minimumMonthEndBalance` / `minimumMonthEndBalanceMonth` |
| `firstCashGapAt` / `firstReserveBreachAt` | `firstCashGapMonth` / `firstReserveBreachMonth` |
| `maximumShortfall` | `maximumMonthEndShortfall` |
| `safetyMargin` | `minimumGoalMargin` |
| `recoveryAt` (1개) | `cashGapRecoveryMonth` / `reserveRecoveryMonth` (2개) |

세 가지가 걸린다.

1. `minimumBalance`·`firstCashGapAt`·`maximumShortfall` 은 **일별 축(`dailyRisk`)에 같은 이름이 이미 있다.**
   월말 배열 평가값을 그 이름으로 부르면 `BR-008` 의 해상도 분리가 이름 층위에서 무너진다.
2. `recoveryAt` 하나로는 Cash Gap 회복과 최소 유지 잔액 회복을 구분할 수 없다 — `FR-SIM-010` 이
   둘을 **각각** 계산하도록 요구한다.
3. `safetyMargin` 은 `BR-007` 의 `min(월말 잔액 - 해당 월 목표)` 인데, 이름만 보면 최소 유지 잔액
   마진(`dailyRisk.minimumReserveMargin`)으로 읽힌다.

### 선택지

| 안 | 내용 | 영향 |
|---|---|---|
| 1 | `DASH-01` 이름을 `SIM-02`·코드에 맞춘다 | DASH-01 소비자 수정. 현재 DASH-01 은 `REVIEW` 이고 **서버 구현·FE 연동이 없어** 실제 파급은 문서뿐 |
| 2 | `SIM-02`·`MonthlyRisk` 를 `DASH-01` 이름으로 바꾼다 | 구현된 코드(`MonthlyRisk`)·BE-022 Spec·골든 테스트를 바꿔야 하고 일별 축과 이름이 충돌한다 |
| 3 | 두 이름을 모두 유지하고 매핑만 문서화 | 같은 값이 두 이름으로 계속 돌아다닌다. `NFR-035` 취지에 반한다 |

### 잠정 조치 (2026-09-11)

**1안으로 `dash.md` 를 정정하고 매핑 표를 같은 문서에 남겼다.** DASH-01 상태는 `REVIEW` 를 유지한다.
소유자가 2안·3안을 택하면 되돌린다. 코드는 건드리지 않았다.

**추천**: 1안. 이름 충돌이 실제 값 오독으로 이어지는 쪽이고, 바꾸는 비용이 가장 낮은 시점이다.

---

## OQ-036 — 엔진이 매출·비용을 만들지 않아 공헌이익 비교와 `MAX_REVENUE` 평가를 할 수 없다

**상태**: `OPEN` — Financial(김민서) · 팀 결정 필요 · 제기: 2026-09-11 (BE-024·BE-025 문서 감사)

**관련 Requirement**: `FR-SIM-011`(매출·변동비·공헌이익·운영비 차이) · `FR-SCN-027`·`BR-040`
(MAX_REVENUE는 12개월 계획 매출 합계로 평가) · `BR-046`(목표선 분모 = 기본 예상 해당 월 매출) ·
`BR-001`(POS 매출은 현금 유입이 아니다)

**관련 문서**: `docs/api-spec/financial-calculation.md` §4 · `docs/api-spec/endpoints/sim.md` [SIM-02] ·
`docs/api-spec/internal/financial.md` [FIN-I01] · `backend/simulation-service/.../engine/domain/MonthlyProjection.java`

**관련 OQ**: `OQ-031`(월별 전망 숫자의 생산자). 이 항목은 그 결정의 **하위 항목**이며 따로 결정할 수 없다.

### 문제

엔진의 월별 결과(`MonthlyProjection.Month`)는 `startingBalance`·`cashIn`·`cashOut`·`endingBalance`뿐이다.
**`revenue`·`operatingExpense`가 없다.** 그런데 계약 세 곳이 그 값을 요구한다.

| 요구 위치 | 필요한 값 | 없으면 |
|---|---|---|
| `SIM-02` `scenarioMonthly[]`·`baselineMonthly[]` | `revenue`, `operatingExpense` | 필수 필드를 채울 수 없다 |
| `financial-calculation.md` §4 `profitabilityMonthly[]`·`effectImpacts[]` | `revenue`, `variableCost`, `contributionMargin`, `operatingExpense`, `operatingResult` | **BE-025의 공헌이익 비교(FR-SIM-011)가 불가능** |
| `prototype-v6.md` §3 `goalEvaluation` | `monthly[].baselineRevenue`, `totalRevenue`, `totalOperatingResult` | **BE-024의 `KEEP_RESERVE` 목표선과 `MAX_REVENUE` 평가가 불가능** |

`MAX_REVENUE`는 특히 심각하다 — 평가 기준 **자체**가 "12개월 계획 매출 합계"인데 그 값을 만들 수 없어
운영 유형 두 개 중 하나가 통째로 성립하지 않는다.

`cashIn`으로 대체할 수 없다. `BR-001`이 POS 매출과 현금 유입을 구분하고, `sim.md` §4가
"`revenue`/`operatingExpense`를 현금 유입/유출로 대신 쓰지 않음"을 명시했다. 정산 주기 때문에
같은 달의 매출과 입금이 애초에 다른 값이다.

### 선택지

| 안 | 내용 | 영향 |
|---|---|---|
| 1 | **Financial이 `FIN-I01.monthlyBaseline[]`에 `revenue`·`variableCost`·`operatingExpense`를 함께 내려준다** | `OQ-031`과 한 번에 결정된다. Financial이 이미 매출 원본(POS·정산)을 갖고 있어 출처가 자연스럽다. Financial 담당자 확인 필요 |
| 2 | Simulation이 `CashflowEntry.category`로 매출을 역산한다 | `BR-001` 위반 위험. 정산 지연 때문에 발생 매출과 시점이 어긋나 `contributionMargin`이 틀린다 |
| 3 | 손익 축을 MVP에서 빼고 현금 축만 남긴다 | `FR-SIM-011`·`FR-SCN-027`을 충족하지 못한다. 요구사항 약화이므로 팀 결정이 필요하다 |

### 결정 전 구현 방침

BE-022의 `coverageThrough`와 같다 — **필수 입력으로 요구하고 없으면 0원·추정으로 채우지 않는다.**

- `goalEvaluation.totalRevenue`·`totalOperatingResult`는 `null`로 둔다.
- `KEEP_RESERVE`에서 `baselineRevenue`가 없으면 `monthlyGoals=null` → `minimumGoalMargin=null`,
  `goalEvaluation.status=NOT_EVALUABLE` + `limitations`에 사유. **0원으로 채우지 않는다** (`BR-007`).
- `MAX_REVENUE`의 목표선은 `max(storeReserveWish, 0) = storeReserveWish`로 만들 수 있다.
  막히는 것은 **순위 평가** 쪽이지 목표선 쪽이 아니다.
- BE-025의 공헌이익 비교(`profitabilityMonthly`·`effectImpacts`)는 착수하지 않고 현금 축 비교
  (`netCashFlow` 차이·`causeContributions`)만 만든다.

**추천**: 1안. `OQ-031`을 결정할 때 같은 자리에서 필드까지 확정한다 — 두 번 물을 일이 아니다.

---

## OQ-037 — BE-023 이후 SIMULATION Job이 실제 FIN-I01 응답으로는 항상 실패한다

**상태**: `OPEN` — 최태선(BE-022/BE-023) · Financial 담당자(FIN-I01, OQ-031) 결정 필요

**관련 요구사항**: `OQ-031`(선행), FR-SIM-003, BR-020, CLAUDE.md §10

### 어떻게 드러났나

2026-09-11 BE-023 REVIEW MODE(architecture-reviewer)에서 지적. `RestTwinSnapshotClient.toMonthlyProjectionInputOrThrow`는 `coverageThrough`를 `baseDate + 29일`로 **정직하게** 선언하는데(OQ-031 미결 — FIN-I01이 아직 `monthlyBaseline`을 안 준다), `MonthlyProjectionInput`은 `coverageThrough`가 `baseMonth+11` 말일에 못 미치면 거부한다. 그 결과 `toMonthlyProjectionInput`은 **현재 FIN-I01 계약 응답으로는 항상 `IllegalArgumentException`을 던진다** — 이 사실 자체는 `RestTwinSnapshotClientMonthlyNormalizationTest`에 이미 테스트로 고정돼 있었다(BE-022 때부터).

BE-023 이전에는 `SimulationJobWorker`가 이 메서드를 부르지 않았다(구 경로는 `fetch()`+`engine.run()`이었다 — OQ-022로 폐기됨). BE-023이 Worker를 `fetchProjectionInputs()`(내부에서 `toMonthlyProjectionInput`을 호출)로 옮기면서, **이 거부가 처음으로 프로덕션 Job 실행 경로에 연결됐다.** 그 결과 실제 Financial 서버를 붙이면 `SIMULATION` 타입 Job이 전부 `INVALID_JOB_INPUT`(재시도 불가)으로 FAILED 한다. Worker·저장 계층(Timeline/Result 컬럼)은 Stub로만 검증됐고, 이 경로로는 검증할 수 없다.

### 선택지와 영향

1. **`OQ-031`이 해결(Financial이 `monthlyBaseline` 등 12개월 입력을 FIN-I01에 추가)될 때까지 BE-023을 Develop에 머지하지 않는다.** 가장 안전하지만 BE-023의 저장 계층 자체는 완성돼 있어 머지를 늦추는 비용이 있다.
2. **머지하되, 이 거부를 `INVALID_JOB_INPUT`과 구분되는 실패 코드(예: `TWIN_PROJECTION_INCOMPLETE`, `retryable=false`)로 분리한다.** 운영이 "사용자 입력이 잘못됨"과 "Financial 계약이 아직 미완성"을 구분할 수 있다. `JobFailure` enum에 값 추가는 API로 노출되는 값 집합을 넓히므로 `docs/api-spec/endpoints/sim.md` §실패와 결과에 반영이 필요하다(BE-023 Spec의 "API 응답 필드 추가·변경 금지" 제외범위와 충돌 여부를 팀이 판단해야 한다).
3. **머지하고 현재 메시지(`OQ-031` 문구 포함)로 둔다.** 코드 변경은 없지만 운영 로그에서 원인 구분이 `INVALID_JOB_INPUT` 뒤 원인 메시지 문자열 검색에 의존한다.

**추천**: 없음 — Financial 쪽 일정(OQ-031 해결 시점)을 모르고 결정하면 안 되는 사안이라 팀 판단이 필요하다. 다만 2번을 택하더라도 OQ-031 자체는 별도로 해결돼야 근본 문제(Job이 실제로 성공)가 풀린다.

**결정 전 구현 방침**: 코드는 현재 상태(정직한 `coverageThrough` 선언, `INVALID_JOB_INPUT`으로 거부)를 유지한다 — 값을 추정해 통과시키지 않는다(FR-TWIN-008 정신과 동일).

**반영해야 할 곳(결정 시)**: `docs/specs/2026-09-10-simulation-result-persistence.md`(머지 조건), `docs/specs/2026-09-10-monthly-projection-engine.md`(OQ-031 해결 반영), 2번 선택 시 `run/domain/JobFailure.java`·`docs/api-spec/endpoints/sim.md` §실패와 결과.

---

## OQ-038 — SIM-01 `horizonMonths`(1~12)가 BE-023 이후 조용히 무시된다

**상태**: `OPEN` — 최태선(BE-023/시뮬레이션 API) 결정 필요

**관련 요구사항**: FR-SIM-003(월별 축은 기준월 포함 **12개월** 고정), `docs/api-spec/endpoints/sim.md` §SIM-01(`horizonMonths` 1~12, 기본 12)

### 어떻게 드러났나

2026-09-11 BE-023 REVIEW MODE(requirement-reviewer)에서 지적. BE-023 이전 `SimulationJobWorker`는 `PlanningPeriod(baseDate, 30, input.horizonMonths())`로 `horizonMonths`를 실제 계산 구간에 반영했다(구 결합 축 `engine.run()` 경로). BE-023이 Worker를 `runDaily`/`runMonthly` 분리 호출로 옮기면서, 월별 축은 FR-SIM-003이 못박은 대로 **항상 정확히 12개월**(`MonthlyProjectionInput`이 `baseMonth+11` 말일을 요구)만 계산한다. `input.horizonMonths()`는 이제 `simulation_run.input_snapshot`에 **기록만 되고 계산에 쓰이지 않는다** — `SimulationInput.parse`는 여전히 1~12 범위를 검증하고, SIM-01 계약도 `horizonMonths`를 그대로 허용한다.

즉 `horizonMonths=6`을 보내도 12개월치가 계산·저장되고, 재현 메타데이터(`input_snapshot.horizonMonths`)에는 6이 남는다 — 저장된 값이 실제로 쓰인 계산 범위를 더 이상 설명하지 못한다(FR-SIM-001 "Engine 입력을 실행 기록에 Snapshot으로 저장"의 취지와 어긋난다).

### 선택지와 영향

1. **SIM-01 계약에서 `horizonMonths`를 월별 축과 무관한 필드로 재정의한다** — 예: 일별 축(30일 고정)에도 월별 축(12개월 고정)에도 쓰이지 않는, 향후 가변 축 도입 전까지의 vestigial 필드로 문서화하고 `docs/api-spec/endpoints/sim.md`에 그 사실을 명시한다. 코드 변경 없음. 계약 문서만 갱신한다.
2. **`horizonMonths != 12`를 접수 시점에 거부한다.** SIM-01 필드의 "1~12 허용"을 사실상 "12만 허용"으로 좁히는 계약 변경이라 BE-023 Spec의 "API 응답 필드 추가·변경 금지" 제외범위를 넘어선다 — 별도 Spec·승인이 필요하다.
3. **월별 축이 `horizonMonths`만큼 가변 개월을 계산하도록 Engine을 바꾼다.** FR-SIM-003("기준월 포함 12개월")을 요구사항 자체에서 다시 여는 것이라 가장 크다. BE-022 소유 범위다.

**추천**: 1번을 최소 조치로 우선 반영하고(문서만 갱신, 코드 변경 없음), 가변 월별 축 필요 여부는 별도로 논의한다.

**결정 전 구현 방침**: 코드는 바꾸지 않는다 — 월별 축은 FR-SIM-003대로 항상 12개월을 계산하고, `input_snapshot.horizonMonths`는 "접수된 요청값"으로만 읽는다(계산에 쓰인 값이라고 문서 어디에도 주장하지 않는다).

**반영해야 할 곳(결정 시)**: `docs/api-spec/endpoints/sim.md` §SIM-01, `docs/specs/2026-09-10-simulation-result-persistence.md` §구현범위 7.

---

## OQ-039 — `simulation_run.scenario_version_id`가 저장 경로에서 항상 NULL이라 AI 조회 JOIN이 매칭되지 않는다

**상태**: `OPEN` — 최태선(BE-023/시뮬레이션 결과 저장) · AI 조회 경로 담당자 결정 필요

**관련 요구사항**: FR-AI-005, FR-AI-016, FR-SIM-019, CLAUDE.md §10

### 어떻게 드러났나

2026-09-11 BE-023 REVIEW MODE(architecture-reviewer)에서 지적. `simulation_run.scenario_version_id`는 `V1__init_simulation.sql`에서 `BIGINT NULL`로 정의돼 있는데, `SimulationRun` 엔티티(`run/domain/SimulationRun.java`)에는 이 필드에 대한 매핑 자체가 없다 — `SimulationJobWorker`가 저장하는 모든 Run은 이 컬럼이 `NULL`이다.

`SimulationResultReadTool.RESULT_SQL`은 `JOIN simulation.scenario_version sv ON run.scenario_version_id = sv.scenario_version_id`를 쓰는데 이건 INNER JOIN이라, `run.scenario_version_id`가 항상 NULL이면 **한 행도 매칭되지 않는다.** `ResultExplanationReader`의 유사 질의도 같은 문제를 가질 가능성이 있다(미확인 — 확인 필요).

**별도로 존재하던 `twin_version_id`의 PK/버전번호 혼용 문제와 `granularity='MONTH'` 오타는 이 발견과 무관하게 이미 브랜치 `S15P21A308-421`(커밋 `67e4566`, "완료된 AI 경로 결함 5건")이 고쳐 Develop에 머지돼 있다.** 그 수정은 `simulation_job`으로 JOIN해 공개 버전 번호를 읽는 방식으로 twin 버전 문제를 해결했지만 `scenario_version_id` 문제는 건드리지 않았다 — Develop 최신 상태에서도 이 OQ의 문제는 그대로 남아 있다(직접 확인: `git show origin/Develop:.../SimulationRun.java`에 매핑 없음).

### 선택지와 영향

1. **`SimulationRun`에 `scenarioVersionId` 필드를 추가하고 Worker가 저장 시점에 채운다.** 값의 출처는 `SimulationJob.scenarioVersionNo`(또는 그에 대응하는 PK)다 — 정확한 대응 관계는 `simulation_job`·`scenario_version` 스키마를 다시 확인해야 한다(공개 번호 vs PK 혼용이 여기서도 반복될 위험이 있다 — S15P21A308-421의 교훈을 그대로 적용해야 한다). Migration 필요 없음(컬럼은 이미 있다), 엔티티·Worker 저장 코드만 수정.
2. **조회 SQL의 JOIN 조건을 다른 경로로 바꾼다** — 예: `simulation_job`을 거쳐 `scenario_version_id`를 얻는다(1번의 twin_version_id 수정과 같은 패턴). 스키마 변경이 없다는 장점이 있지만, 왜 `simulation_run` 자체가 이 값을 저장하지 못하는지 근본 원인은 남는다.

**추천**: 없음 — 두 선택지 모두 AI 조회 경로(`SimulationResultReadTool`)와 `SimulationRun` 저장 경로(BE-023 소유) 양쪽에 걸쳐 있어 담당자 간 조율이 필요하다. 1번이 데이터 모델을 정직하게 만든다는 점에서 선호되지만, `S15P21A308-421`이 이미 2번 패턴(다른 테이블로 JOIN)을 twin_version 문제에 적용했으므로 일관성 관점에서 2번도 고려 대상이다.

**결정 전 구현 방침**: 코드를 바꾸지 않는다. AI 조회 경로가 저장된 SIMULATION 결과를 못 찾는 상태가 계속되지만, 값을 추정해 임시로 채우지 않는다.

**반영해야 할 곳(결정 시)**: `backend/simulation-service/src/main/java/com/ssafy/apseogage/simulation/run/domain/SimulationRun.java`, `run/application/SimulationJobWorker.java`(저장 시점), `ai/toolgateway/infrastructure/SimulationResultReadTool.java`(1번 선택 시 조건 불변, 2번 선택 시 JOIN 변경), `ai/explanation/infrastructure/ResultExplanationReader.java`(같은 패턴 여부 확인).

---

## OQ-040 — `minimumReserve`에 승인된 출처가 없어 프로덕션에서 항상 0원이다 (`BR-006` 무력화)

**상태**: `OPEN` — Auth(`core.store` 소유) · Gateway · Simulation 합의 필요 · 제기: 2026-09-11 (BE-027 문서 감사)

**관련 Requirement**: `FR-SIM-006`(최소 유지 잔액 위반 최초 시점) · `FR-SIM-007` · `BR-006`(위반은
`minimumReserveAmount` 미만) · `BR-007`(월별 보유 목표) · `BR-046`(목표 = `max(희망 잔액, 매출×비율)`) ·
`FR-TWIN-020`(30일 최소 유지 잔액 선과 최초 위반일)

**관련 문서**: `backend/simulation-service/.../run/application/SimulationInput.java` ·
`docs/api-spec/endpoints/sim.md` [SIM-01] · `docs/api-spec/internal/financial.md` [FIN-I01] ·
`docs/api-spec/endpoints/store.md` · `docs/schema-ownership.md`

### 문제

`SimulationInput.parse`가 접수 Snapshot의 `input.minimumReserve`를 읽고 **없으면 0원**으로 채운다.
javadoc도 그렇게 적어 뒀다 — *"SIM-01·FIN-I01 어디에도 없어 `input.minimumReserve`로 받고, 없으면
0원이다 — Scenario/Store 설정 도메인이 붙기 전까지의 **잠정 경로**"*.

그런데 **SIM-01 Body에 그 필드가 없고 FIN-I01 응답에도 없다.** 클라이언트가 보낼 자리가 계약에
없으므로 프로덕션 경로에서 이 값은 **항상 0원**이다. 결과는 조용하다.

| 지표 | `minimumReserve = 0` 일 때 |
|---|---|
| `firstReserveBreachAt` / `firstReserveBreachMonth` | **언제나 `null`** — 위반이 영원히 발생하지 않는다 |
| `reserveBreachMonthCount` | **언제나 0** |
| `minimumReserveMargin` | 최저 잔액과 **같은 값**이 되어 별도 지표의 의미를 잃는다 |
| `reserveRecoveryAt` / `reserveRecoveryMonth` | 언제나 `null` |
| BE-024의 월별 목표 (`BR-046`) | `max(0, revenue×ratio)` 가 되어 희망 잔액 항이 사라진다 |

**틀린 값이 아니라 "안전하다"는 답을 낸다.** 화면은 최소 유지 잔액 선이 0원인 상태로 "위반 없음"을
보여주고, 사용자는 그것을 판정으로 받아들인다. `BR-006`·`FR-SIM-006`이 실질적으로 무력화된다.

이 항목이 BE-027(`입력 무결성`)에 걸리는 이유: 승인된 출처가 없는 값을 **기본값으로 조용히 채우는
것**이 바로 그 업무가 막아야 할 패턴이다.

### 경계 제약

승인된 출처는 `core.store.minimumReserveAmount`다 (`store.md` — 담당 서비스 **Auth / Identity**,
소유 스키마 `core`). **Simulation도 Financial도 `core`를 읽을 수 없다** (CLAUDE.md §6,
`infra/postgres/init/03-roles.sh`의 DB 계정 4개). 그래서 "그냥 조회하면 된다"가 성립하지 않는다.

### 선택지

| 안 | 내용 | 영향 |
|---|---|---|
| 1 | **SIM-01 Body에 `minimumReserve`를 필수 필드로 추가**하고 클라이언트가 보낸다 | 계약 변경 1곳으로 끝난다. 다만 값이 **클라이언트발**이라 변조 가능하고, 화면이 최신 Store 설정을 안 갖고 있으면 낡은 값으로 실행된다 |
| 2 | **Gateway가 접수 중계 시 Auth Internal REST로 조회해 붙인다** | Gateway는 이미 Ownership 판정에 Auth Internal REST를 쓴다. 값 전달은 금융 계산이 아니므로 §5 경계를 넘지 않는다. 접수 가용성이 Auth 장애에 묶인다 |
| 3 | **Simulation이 접수 시 Auth Internal REST를 1회 호출해 Snapshot에 굳힌다** | 서비스 경계상 허용(Internal REST). 접수 트랜잭션 밖 외부 호출이 하나 늘어 `SIM-01`의 `twinVersion` 필수 승격 때 피하려던 것과 같은 문제가 생긴다 |
| 4 | 현행 유지 (0원) | `BR-006`·`FR-SIM-006`·`FR-TWIN-020`을 충족하지 못한 채 시연한다. **위험 지표가 항상 안전하다고 답한다** |

### 결정 전 구현 방침

`SimulationInput`의 현재 동작(없으면 0원)을 임의로 바꾸지 않는다. 대신 **0원이 "설정하지 않음"인지
"정말 0원"인지 구분되지 않는다는 사실**을 결과 `limitations`에 남기는 것을 BE-027 범위로 본다.
값을 추정해 채우지 않는다.

**추천**: **2안.** `twinVersion`·`scenarioVersion`을 클라이언트 필수로 올린 2026-09-09 결정과 달리,
`minimumReserve`는 **사용자가 화면에서 고른 값이 아니라 매장 설정값**이라 클라이언트가 정본을 쥘
이유가 없다. Gateway는 이미 같은 요청에서 Auth를 부르므로 호출이 늘지 않는다.
