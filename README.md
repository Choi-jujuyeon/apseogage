# 앞서가게

> 자영업자의 금융·매출 데이터를 Cashflow 중심 **Financial Twin** 으로 복제하고,
> 앞으로의 계획을 **Decision Card** 로 구조화한 뒤 여러 미래를 시뮬레이션해
> **언제·얼마가 부족한지와 그때의 대안**을 계산하는 AI CFO 서비스.

**배포** · <https://j15a308.p.ssafy.io/>
**기간** · 2026-08-27 ~ 2026-09-18 (3주)
**팀** · 6명 (Backend · Frontend · AI · Infra)

---

## 목차

1. [무엇을 푸는가](#1-무엇을-푸는가)
2. [어떻게 푸는가 — 세 개의 축](#2-어떻게-푸는가--세-개의-축)
3. [모든 설계의 기준이 된 한 문장](#3-모든-설계의-기준이-된-한-문장)
4. [사용자 흐름과 그때 내부에서 일어나는 일](#4-사용자-흐름과-그때-내부에서-일어나는-일)
5. [아키텍처](#5-아키텍처)
6. [구현 하이라이트 — 무엇을 왜 이렇게 만들었나](#6-구현-하이라이트--무엇을-왜-이렇게-만들었나)
7. [기술 스택과 선택 이유](#7-기술-스택과-선택-이유)
8. [품질 — 규칙을 문서가 아니라 테스트가 막는다](#8-품질--규칙을-문서가-아니라-테스트가-막는다)
9. [일하는 방식 — 코드보다 Spec이 먼저 있었다](#9-일하는-방식--코드보다-spec이-먼저-있었다)
10. [빠른 실행](#10-빠른-실행)
11. [문서 지도](#11-문서-지도)
12. [팀](#12-팀)

---

## 1. 무엇을 푸는가

자영업자가 사업을 결정하기 전에 던지는 질문은 대체로 이런 모양이다.

> "직원 한 명 더 뽑고 11월에 인테리어를 하면, 우리 가게 자금이 버티나?"

이 질문에 답하려면 **미래 현금흐름**을 알아야 한다. 그런데 현실은 이렇다.

| 현실 | 결과 |
|---|---|
| 데이터가 은행 앱·POS·배달 정산 엑셀에 흩어져 있다 | 현재 잔액은 알아도 **3개월 뒤 잔액**은 모른다 |
| 계획은 머릿속에 자연어로 있다 | 숫자로 검증할 대상이 없다 |
| "안 될 것 같다"는 답은 들어도 **언제·얼마가** 부족한지는 못 듣는다 | 대응할 수가 없다 |

그래서 결정은 감으로 내려지고, 자금이 바닥나는 건 이미 늦은 다음에 알게 된다.

**앞서가게는 이 질문에 날짜와 금액으로 답한다.**
"11월 14일에 최대 2,180,000원이 부족합니다. 인테리어를 12월로 미루면 부족이 사라집니다."

---

## 2. 어떻게 푸는가 — 세 개의 축

### ① Financial Twin — 가게의 돈 흐름을 복제한다

계좌·카드·POS·배달 정산 데이터를 모아 **일 단위 현금흐름 원장**으로 정규화하고,
반복 거래(월세·급여·구독)를 탐지해 **12개월 기본 예상**을 만든다.
이 복제본에는 **버전**이 붙는다. 데이터가 갱신될 때마다 새 버전이 생기고, 과거 버전은 그대로 남는다.

> 버전을 남기는 이유는 6-①에서 설명한다.

### ② Decision Card — 계획을 계산 가능한 형태로 만든다

"직원 채용", "인테리어", "가격 인상" 같은 계획을 **카드**로 고른다.
카드는 실행 월(비연속 선택 가능), 금액, 반복 여부, 효과 기간을 가진 구조화된 입력이다.
자유 서술이 아니라 **필드가 정해진 객체**이기 때문에 Engine이 그대로 계산할 수 있다.

### ③ Simulation — 여러 미래를 돌려 부족 시점을 찾는다

카드 조합을 Twin 위에 얹어 12개월을 일 단위로 굴린다. 그리고 계산한다.

- **Cash Gap** — 최소 유지 잔액을 깨는 시점과 최대 부족액
- **Safety Margin** — 그 계획이 얼마나 여유 있는가
- **Rescue Plan** — 제약을 지키면서 부족을 없애는 대안 배치

---

## 3. 모든 설계의 기준이 된 한 문장

> ### 숫자 판정은 Backend, 의미 해석은 AI.

AI CFO라는 이름 때문에 "LLM이 재무 상담을 해준다"로 오해되기 쉽지만, 우리는 정반대로 설계했다.

**왜 이 선을 그었나.** LLM은 같은 질문에 다른 답을 준다. 산수를 틀린다. 그럴듯하게 틀린다.
사용자가 이 숫자를 보고 대출을 받거나 채용을 결정한다면, **재현되지 않는 숫자는 기능이 아니라 사고다.**

**그래서 이렇게 나눴다.**

| | Backend (Java Engine) | AI (FastAPI + LLM) |
|---|---|---|
| 하는 일 | 잔액·부족액·시점·Cash Gap·제약 검증 | 의도 파악, 카드 효과 요약, 결과 설명, 근거 기반 질의응답 |
| 결정론 | **보장한다.** 같은 입력 → 항상 같은 출력 | 보장하지 않는다 |
| 권한 | 계산 결과의 유일한 출처 | 계산 결과를 **읽을 수만** 있다 |

이 원칙이 코드에 실제로 박혀 있는 방식:

- AI 응답의 모든 금액·날짜는 Engine 결과나 사용자 승인값으로 **역추적 가능**해야 한다
- AI 응답과 Engine 값이 다르면 **AI 응답을 폐기**하고 Engine 값을 표시한다
- 외부 LLM에는 계좌·거래 원본을 보내지 않는다 — 구조화된 **Safe Context**만 보낸다
- LLM은 Tool을 *선택*할 수 있지만 *실행*할 수 없다. Allowlist는 Backend에 고정돼 있다

---

## 4. 사용자 흐름과 그때 내부에서 일어나는 일

<!-- 화면 캡처 자리: 각 STEP마다 1장씩 넣으면 흐름이 훨씬 잘 읽힌다 -->

### STEP 1 · 데이터 연결
사용자는 계좌·카드·POS를 연결하거나 배달 정산 엑셀을 업로드한다.

> **내부** — Gateway가 소유권을 검증하고 Financial에 수집 Job을 접수한다.
> 원본 파일은 S3(로컬은 MinIO)에 올라가고, `FINANCIAL_SYNC_REQUESTED`가 Batch 컨테이너로 넘어간다.
> **연결 즉시 응답하고 수집은 비동기다** — 최대 3년치 수집이 HTTP 타임아웃에 걸리면 안 되기 때문이다.

### STEP 2 · 거래 확인과 Twin 생성
반복 거래 후보가 뜨고 사용자가 확정·수정·제외한다.

> **내부** — 정규화된 거래에서 패턴을 탐지해 `DETECTED` 후보를 만들고,
> 사용자가 손대면 `CONFIRMED` / `MODIFIED` / `EXCLUDED`로 바뀐다.
> 확정 결과로 **Twin 새 버전**이 생기고 이전 버전은 보존된다.

### STEP 3 · 계획 구성
카드 라이브러리에서 카드를 고르고, 실행 월과 금액을 채운다.

> **내부** — 시나리오는 `DRAFT`로 저장된다. 사용자·사업장·매장당 미삭제 DRAFT는 1개로 제한하고,
> 같은 요청이 두 번 와도 **요청 해시로 하나의 초안만** 만든다.

### STEP 4 · 계산 실행
"계산하기"를 누르면 진행 상태가 뜬다.

> **내부** — Gateway가 인증·소유권을 검증한 뒤 Simulation에 접수를 중계한다.
> Simulation이 Job과 요청 해시와 Outbox 레코드를 **같은 트랜잭션으로 커밋한 다음에야**
> Gateway가 `202 Accepted` + `jobId`를 돌려준다. 워커가 Job을 집어 Engine을 돌린다.
> Job 상태는 `QUEUED → RUNNING → SUCCEEDED / FAILED / CANCELLED`.

### STEP 5 · 결과와 대안
12개월 잔액 곡선, 부족 시점과 금액, 개선안이 나온다.

> **내부** — 이 Run은 **하나의 Twin Snapshot**에 고정돼 있다.
> 후보를 여러 개 계산해도 Twin을 다시 읽지 않는다 — 비교 대상이 달라지면 비교가 무의미해지기 때문이다.
> AI는 이 결과를 읽어 문장으로 풀지만, 문장 속 숫자는 전부 Engine 값 그대로다.

### STEP 6 · 저장과 재평가
계획을 저장하고, 나중에 최신 데이터로 다시 계산한다.

> **내부** — 저장 당시 결과는 **바뀌지 않는다.** 최신 Twin보다 오래되면 `stale`로 표시할 뿐이다.
> 사용자가 "최신 데이터로 다시 계산"을 누르면 재평가 Job이 돌고,
> `scenarioId + scenarioVersion + twinVersion + engineVersion`이 같으면 기존 결과를 재사용한다.
> `ACTIVE` 계획만 자동 재평가 대상이다 — 모든 저장 계획을 매일 돌리면 보지도 않는 계획에 Job 비용이 든다.

---

## 5. 아키텍처

### 5.1 서비스 6개, 운영 컨테이너 11개

| 서비스 | 책임 | 하지 않는 것 |
|---|---|---|
| **Gateway API** | 유일한 외부 진입점. JWT 로컬 검증(RS256), Ownership 판정, 라우팅, Health 집계 | **DB 커넥션을 갖지 않는다.** 금융 계산도 하지 않는다 |
| **Auth** | 로그인 3종, JWT 발급·갱신(개인키 보유), 본인인증 CI 계정 통합, `core` 스키마 소유 | Kafka를 쓰지 않는다. 공개 엔드포인트가 없다 |
| **Financial** | 수집·정규화·Ledger·Twin Snapshot/버전·정산 대사·이상탐지·Outbox·배치 | 남의 스키마를 소유하지 않는다 |
| **Simulation** | Decision Card, 시나리오/버전, Engine, Job 워커, 재평가, 비교 | Financial 스키마를 직접 SELECT 하지 않는다 |
| **AI** | 자연어 구조화, 설명 생성, Tool Calling, 탐색공간 축소 제안 | **금액을 계산하지 않는다.** DB에 직접 붙지 않는다 |
| **Notification** | Kafka Consumer + 알림 조회·읽음·설정, Dedup·Cooldown | 알림 외 도메인 데이터를 갖지 않는다 |

**배포 단위는 서비스 수와 다르다.** `financial`과 `simulation`은 **같은 코드를 Spring 프로파일로 나눠** 두 컨테이너로 뜬다.

| 컨테이너 | 프로파일 | Flyway | Outbox 발행 | 이유 |
|---|---|---|---|---|
| `financial-service` | `api` | **ON** | ✕ | API 응답 담당 |
| `financial-batch` | `batch` | OFF | **○** | 수집·정산·이상탐지 배치 |
| `simulation-service` | `api,worker` | **ON** | ○ | API + Job 워커 |
| `simulation-b` | `worker` | OFF | ○ | 워커 증설 전용 (`scale` 프로파일) |

**Flyway와 Outbox 스케줄러를 한쪽에서만 켜는 이유는 같다 — 양쪽에서 돌면 충돌한다.**
Flyway는 같은 마이그레이션을 동시에 잡고, Outbox는 같은 행을 두 번 발행한다.

운영 기본 기동은 `nginx` + 애플리케이션 7개 + `postgres`·`redis`·`kafka` = **11개 컨테이너**이고,
`simulation-b`는 필요할 때만 `scale` 프로파일로 붙인다.

### 5.2 데이터 소유 — 스키마를 가진 서비스만 DB 계정을 갖는다

```
PostgreSQL
├── core          ← auth-service          (마이그레이션 14)
├── financial     ← financial-service     (마이그레이션 75)
├── simulation    ← simulation-service    (마이그레이션 84)
└── notification  ← notification-service  (마이그레이션  6)
```

DB 계정은 **정확히 4개**다. Gateway와 AI는 스키마를 소유하지 않으므로 **계정 자체가 없다.**

> **왜 Gateway에 DB를 안 붙였나.** 진입점에 DB 커넥션이 있으면 "이번만 편하게" 조회하는 코드가 반드시 생긴다.
> 그 순간 서비스 경계는 이름만 남는다. 커넥션이 아예 없으면 그런 코드는 **애초에 작성될 수 없다.**
> Ownership 판정은 JWT claim + Redis 권한 캐시로 하고, 캐시 miss는 Auth Internal REST로 간다.
> **캐시 miss를 DB로 fallback하지 않는다.** Redis·Auth 동시 장애면 **fail-closed(5xx)** 다 — 권한을 모르면 열지 않는다.

다른 서비스의 데이터가 필요하면 경로는 셋뿐이다: **Internal REST · Kafka Event · 명시된 Snapshot Contract.**

### 5.3 이벤트 — Topic 6개 + DLT 6개

| Topic | 방향 | 성격 |
|---|---|---|
| `SIMULATION_JOB_REQUESTED` | Simulation → Simulation Worker | 작업 큐 |
| `FINANCIAL_SYNC_REQUESTED` | Financial API → Financial Batch | 작업 큐 |
| `AI_EXPLANATION_REQUESTED` | Simulation → AI | 작업 큐 (계약만 고정, Producer/Consumer 미구현) |
| `FINANCIAL_TWIN_UPDATED` | Financial Batch → Simulation | 도메인 이벤트 |
| `ANOMALY_DETECTED` | Financial Batch → Notification | 도메인 이벤트 |
| `SCENARIO_RISK_CHANGED` | Simulation → Notification | 도메인 이벤트 |

설계에서 지킨 것 세 가지.

1. **모든 토픽이 같은 Envelope를 쓴다** (`eventId` · `eventType` · `schemaVersion` · `occurredAt` · `businessId` · `payload`).
   토픽마다 다른 파싱을 만들지 않고, 멱등성·Replay·추적을 한 곳에서 처리하기 위해서다.
2. **Kafka Key = `businessId`.** 같은 사업자의 이벤트는 항상 같은 파티션으로 가므로 파티션이 3개여도 순서가 보장된다.
3. **같은 현실 변화를 두 토픽으로 흘리지 않는다.** 거래 분류 정정도 결국 Twin을 바꾸므로
   별도 토픽 대신 `FINANCIAL_TWIN_UPDATED`의 `changeReason`으로 표현한다.
   두 경로로 퍼지면 순서 보장이 깨진다.

> `auto.create.topics.enable=false`다. 오타 난 토픽이 조용히 생기면
> **Producer는 성공하고 Consumer는 영원히 기다린다.** 그 상황은 로그만으로 찾기가 거의 불가능하다.

---

## 6. 구현 하이라이트 — 무엇을 왜 이렇게 만들었나

### ① Twin Snapshot 버전 고정 — `1 SimulationRun = 1 Twin Snapshot`

**문제** · 계산은 몇 초에서 몇십 초가 걸린다. 그 사이에 정산 데이터가 들어오면 Twin이 바뀐다.
후보 A는 옛 Twin으로, 후보 B는 새 Twin으로 계산되면 **A와 B를 비교한 결과가 거짓말이 된다.**

**선택** · Run 시작 시점에 Twin 버전을 고정하고, 그 Run의 모든 후보가 같은 Snapshot을 쓴다.
Simulation은 `GET /internal/twins/{businessId}/versions/{twinVersion}`으로 스냅샷을 **한 번만** 받는다.

**그래서** · 같은 Run의 결과는 며칠 뒤 다시 열어도 같은 값이다. 저장된 결과가 소급 변경되지 않는다.
최신 데이터가 필요하면 "재평가"라는 **명시적 행위**로만 새 버전이 붙는다.

---

### ② Engine을 순수 도메인으로 격리 — 프레임워크 의존 0

**문제** · 재무 계산에 Spring이 섞이면 테스트에 컨테이너가 필요해지고,
`LocalDate.now()`가 하나만 들어가도 **어제와 오늘의 결과가 달라진다.**

**선택** · `simulation/engine/domain/`은 순수 자바만 쓴다. 시각은 항상 인자로 주입한다.

**그래서** · 결정론(NFR-001/002)이 지켜진다. 그리고 이 규칙들은 리뷰어의 선의가 아니라 **테스트가 막는다.**

```java
@Test void engineDomainHasNoSpringDependency()      // Spring 금지
@Test void engineDomainHasNoJpaDependency()         // JPA 금지
@Test void engineDomainDoesNotCallRepositories()    // Repository 금지
@Test void engineDomainDoesNotReadCurrentTime()     // now() 금지
@Test void engineDomainUsesNoFloatingPointTypes()   // double 금지
@Test void engineDomainUsesNoBigDecimalForAmounts() // 금액은 원 단위 정수
```

**금액에 `double`을 금지한 이유**는 부동소수 오차고, **`BigDecimal`까지 금지한 이유**는
소수점이 생길 수 있는 타입을 허용하면 "원 단위 정수"라는 도메인 규칙이 타입에서 사라지기 때문이다.
모든 금액은 원 단위 정수다.

---

### ③ Transactional Outbox — "커밋된 사실만, 정확히 한 번"

**문제** · DB에 저장하고 Kafka로 보내는 두 동작은 하나의 트랜잭션이 아니다.
저장 후 발행 전에 죽으면 **다른 서비스가 영원히 모른다.** 발행 후 롤백되면 **없던 일이 전파된다.**

**선택** · 도메인 변경과 이벤트 레코드를 **같은 트랜잭션**으로 커밋하고, 별도 스케줄러가 Outbox를 읽어 발행한다.

**그래서** · Job 접수가 대표적이다. Simulation이 Job·요청 해시·Outbox를 함께 커밋한 **뒤에야**
Gateway가 `202 + jobId`를 반환한다. 사용자가 `jobId`를 받았다면 그 Job은 **반드시 DB에 있다.**
`occurredAt`은 발행 시각이 아니라 **도메인 사건 시각**이라, Outbox에 쌓였다 늦게 나가도 값이 흔들리지 않는다.

---

### ④ 멱등성 — 두 번 눌러도 하나

**문제** · 사용자는 버튼을 두 번 누른다. 네트워크는 재시도한다. 그런데 계산은 비싸다.

**선택** · 요청 본문을 해시해 **요청 영수증**으로 저장하고, 같은 해시의 재요청은 기존 Job/결과를 돌려준다.
재평가도 `scenarioId + scenarioVersion + twinVersion + engineVersion`이 같으면 재사용한다.
예정 수입·지출 등록에도 같은 방식을 적용했다.

**그래서** · 같은 요청이 여러 번 와도 Job은 하나고 계산 비용이 중복되지 않는다.
실패한 Job을 재시도할 때도 **원본 입력·버전·실패 이력을 보존**하면서 새 시도를 쌓는다.

---

### ⑤ AI 경계 — 관문을 하나로 만든다

**문제** · 외부 LLM으로 계좌번호가 나가면 끝이다. 그런데 LLM을 부르는 코드는 서비스 여러 곳에 생긴다.

**선택** · **모든 외부 LLM 호출은 AI Service 한 곳을 지난다.** Java 쪽 클라이언트가 3개로 늘어나도
외부로 나가는 관문은 하나다. 그 관문에서:

- **Safe Context** — 구조화된 수치만 보낸다. 거래 원본·계좌를 보내지 않는다 (근본 방어)
- **Redaction** — 자유 텍스트(질문·대화 이력)에서 이메일·전화·주민번호·토큰·계좌 형태를 지운다 (보조 방어)
- **Structured Output** — 응답 스키마를 고정하고 `extra="forbid"`로 모르는 필드를 거부한다
- **에러 메시지에 프롬프트·응답 본문을 담지 않는다**

**그래서** · AI Service는 private 네트워크 안에 있고 공개 포트가 없다.
LLM 장애는 `503`, 제공자 사용량 제한은 `429`로 소비자에게 구분돼 전달된다.

> Redaction은 **부분 방어라고 코드에 명시**돼 있다. 정규식이 이름·주소까지 잡지는 못한다.
> 근본 방어는 Safe Context 설계이고, Redaction은 자유 텍스트 경로의 보조 장치다.
> 막을 수 있는 것과 막지 못하는 것을 구분해 적어 두는 편이, 다 막힌다고 적는 것보다 안전하다.

---

### ⑥ 탐색공간 축소 — LLM은 제안만, 계산은 결정론 함수

**문제** · 카드 N장에 각각 허용 월이 있으면 조합 수는 곱으로 커진다.
전수 탐색은 Job 예산을 넘긴다. 그렇다고 LLM에게 "몇 개 남았는지" 세게 하면 **산수를 틀린다.**

**선택** · 역할을 쪼갰다.

| | 담당 | 내용 |
|---|---|---|
| 제안 | LLM | "어느 카드의 어느 월을 후보에서 뺄까" |
| **판정** | **순수 함수** | 제안이 유효한가, 실제로 몇 개가 남았는가, 더 돌 가치가 있는가 |

`N = Π(잠기지 않은 카드별 허용월 수)`를 파이썬 순수 함수가 계산하고,
직전 라운드 대비 10% 미만으로 줄면 라운드를 끝낸다.
이 임계값은 **환경변수로 빼지 않았다** — 설정으로 흔들리면 결정론이 깨지기 때문이다.

**그래서** · LLM이 잘못 세서 "목표 달성"으로 오판하는 경로가 없다.
같은 정의(`AutoPlacementSearch.searchSpaceSize`)를 Java 쪽과 맞춰 두 구현이 같은 답을 낸다.

---

### ⑦ 장애 격리 — 남의 서비스가 죽었을 때 무엇을 돌려주나

**문제** · Financial이 죽으면 Simulation Job 조회는 어떻게 되나?
무심코 `404`를 돌려주면 **"그런 Job 없음"** 이 되어 사용자는 자기 작업이 사라진 줄 안다.
반대로 전부 `503`을 돌려주면 **남의 매장 Job의 존재 여부가 새어 나간다.**

**선택** · 소유권을 판정할 수 없으면 `503`, 판정했는데 남의 것이면 `404`로 고정했다.

**그래서** · 장애 중에도 권한 오류를 다른 소유자에게 넘기지 않는다.
복구 후 같은 멱등 키로 재요청하면 이어서 진행된다.
이 흐름은 **실제로 컨테이너를 내리고 E2E로 검증**했다 — 대기 Job 재시작, 장애 중 Job·과거 결과 조회,
복구 후 재시도, 원본 실패 Job과 저장된 Snapshot 보존까지 확인했다.

---

### ⑧ 요청 추적 — `requestId` 하나로 끝까지 따라간다

**문제** · Gateway → Kafka → 워커 → AI Service로 넘어가면 문맥이 끊긴다.
비동기 경계를 넘는 순간 "이 사용자의 이 요청이 왜 실패했나"를 로그로 따라갈 수 없다.

**선택** · `requestId`를 Kafka 메시지와 Job 레코드에 실어 보내고, 워커가 실행 시작 시 **이전 문맥을 복원**한다.
AI Service의 파이썬 로그와 응답 헤더까지 같은 ID로 연결했다.

**그래서** · 실제 검증에서 Gateway 요청 하나가 워커 Job 로그와,
별도로 뜬 AI 서버의 200/400 응답 헤더·로그까지 한 줄로 이어지는 것을 확인했다.
추적 자료가 없는 과거 Job은 Job ID로만 조회하고, **복원된 것처럼 표시하지 않는다.**

---

## 7. 기술 스택과 선택 이유

| 영역 | 선택 | 왜 |
|---|---|---|
| Backend | **Java 21 (Temurin) · Spring Boot 4.0.8** | 멀티모듈 Gradle로 5개 서비스를 한 저장소에서 관리. 프로파일로 API/Batch 분리 |
| 계산 Engine | **순수 Java, 프레임워크 의존 0** | 결정론과 컨테이너 없는 테스트 |
| DB | **PostgreSQL + Flyway** (논리 스키마 4개) | 스키마 소유자는 Flyway 하나. Hibernate는 `ddl-auto: none` |
| 메시징 | **Kafka** (Topic 6 + DLT 6) | Key = `businessId` 로 사업자 단위 순서 보장, DLT로 실패 격리 |
| 캐시 | **Redis** | 권한 캐시, 세션, 멱등 키, 알림 Dedup·Cooldown |
| 파일 | **S3 (로컬 MinIO)** | 정산 엑셀·POS CSV 원본 보존 |
| Frontend | **React 18 · TypeScript 5.9 · Vite 8** | |
| FE 상태 | **TanStack Query + Zustand** | 서버 상태와 클라이언트 상태를 섞지 않는다 |
| FE 타입 | **openapi-typescript** | Gateway OpenAPI → `schema.d.ts` **자동 생성**. 계약이 바뀌면 빌드가 깨져서 드러난다 |
| AI | **Python 3.12 · FastAPI · uv** | Pydantic으로 LLM 구조화 출력 스키마를 강제 |
| LLM | **SSAFY GMS (OpenAI 호환) · `httpx` 직접 호출** | 쓰는 API가 `chat/completions` 하나뿐이라 SDK 의존성을 들이지 않았다 |
| 배포 | **Docker Compose · Nginx · GitLab CI · Jenkins** | 공개/비공개 네트워크 분리, Gateway만 외부 노출 |

> **`/api/**` 는 Gateway만, 나머지는 `/internal/**` 만 명세에 담는다.**
> `/api/**`는 프론트와의 계약이고 프론트 타입이 그 명세에서 생성되므로 내부 경로가 섞이면 안 된다.
> 운영 프로파일에서는 Swagger가 전부 꺼진다.

---

## 8. 품질 — 규칙을 문서가 아니라 테스트가 막는다

### 아키텍처 규칙을 ArchUnit으로 강제

| 규칙 | 왜 |
|---|---|
| 다른 서비스 패키지를 import 하지 않는다 | 서비스를 나눈 이유(독립 배포)가 컴파일 의존성으로 다시 붙는다 |
| 서비스 최상위에 `domain` · `application` 패키지 금지 | 레이어 우선 구조는 기능 하나 고칠 때 4개 폴더를 오가게 만들고, 여러 명이 같은 폴더에서 충돌한다 |
| Auth에 Kafka 의존성 금지 | Auth는 이벤트를 발행하지 않는 서비스다 |
| Engine 도메인에 Spring · JPA · Repository · `now()` · `double` · `BigDecimal` 금지 | 결정론 (6-②) |
| Engine 입력 경로가 AI에 의존하지 않는다 | 제1원칙(3절)을 컴파일 단계에서 지킨다 |
| 카드 포함 판정은 한 곳에서만 | 같은 규칙이 두 곳에 있으면 반드시 갈라진다 |
| DataSource 계층은 Credential Resolver를 통과한다 | 인증정보 접근 경로를 하나로 고정 |
| 패턴 도메인은 시계를 읽지 않는다 | 반복 거래 탐지도 결정론이어야 한다 |

**문서로만 적힌 규칙은 지켜지지 않는다.** 그래서 `./gradlew test`가 막게 만들었다.

### 테스트 구성

| | 규모 |
|---|---|
| 백엔드 프로덕션 파일 | 1,016개 |
| 백엔드 테스트 파일 | 408개 |
| 프론트엔드 소스 | 278개 |
| 프론트엔드 테스트 파일 | 98개 |
| Flyway 마이그레이션 | 179개 |

- **Testcontainers** 로 실제 PostgreSQL · Redis · Kafka를 띄워 통합 테스트를 돌린다
- **실제 HTTP E2E** — 빌드된 JAR를 실행해 로그인 → 연결 → Twin → 카드 → 계산 → 저장 → 재평가를 실제 요청으로 확인한다
- **브라우저 검증** — 390px 모바일 폭 접근성까지 확인한다
- **골든 데이터셋 / 백테스트** — 과거 데이터로 Engine 결과를 역검증한다

> 2026-09-16 시점 전체 회귀는 중복 실행을 제외하고 **3,077건**이었다.
> 이 저장소에서는 **"테스트를 안 돌렸지만 아마 될 것"을 완료로 인정하지 않는다.**
> 검증 기록은 [`docs/verification/`](docs/verification/)에 실행 결과와 **검증하지 못한 범위**까지 함께 남긴다.

---

## 9. 일하는 방식 — 코드보다 Spec이 먼저 있었다

3주 동안 6명이 6개 서비스를 병렬로 만들면서 경계를 지키려면, 구두 합의로는 안 된다.

| 산출물 | 수량 | 역할 |
|---|---|---|
| 요구사항 ID (FR · NFR · BR) | **292개** | 모든 코드와 Spec이 인용하는 정본 |
| API 계약 | 등록 122건 (구현 대상 111 · `DEPRECATED` 11) | HTTP 계약과 승인 상태 |
| 작업 Spec (`docs/specs/`) | **136개** | 구현 전에 쓰고 구현 후 동결 |
| 검증 기록 (`docs/verification/`) | 18개 | 실제 실행 결과와 검증 범위의 한계 |

**흐름** · `PLAN → SPEC → 팀 확인 → DEVELOP → REVIEW → MR`

여기서 중요한 건 **`DEPRECATED` 11건을 지우지 않고 남겼다**는 점이다.
자연어 카드 생성처럼 초기 구상에서 빠진 계약을 삭제하는 대신 상태만 바꿔 두면,
나중에 "이건 왜 없지?"가 아니라 **"왜 빼기로 했는지"** 가 남는다.

문서끼리 충돌하면 임의로 해결하지 않고 미해결 질문으로 기록한 뒤 팀 결정을 받았다.

---

## 10. 빠른 실행

```bash
cp .env.example .env     # DB 비밀번호 5개만 채우면 로컬은 뜬다
```

```powershell
.\scripts\dev.ps1        # Windows
```
```bash
bash scripts/dev.sh      # Mac / Linux
```

인프라(PostgreSQL · Redis · Kafka · MinIO)를 띄우고 healthy를 기다린 뒤,
Kafka 토픽을 만들고 백엔드 5개 · AI · 프론트를 실행하고 헬스까지 확인한다.

| 서비스 | 포트 | 스키마 | API 문서 |
|---|---|---|---|
| gateway-api | 8080 | **없음** | `/swagger-ui.html` — `/api/**` |
| financial-service | 8081 | `financial` | `/swagger-ui.html` — `/internal/**` |
| simulation-service | 8082 | `simulation` | `/swagger-ui.html` — `/internal/**` |
| notification-service | 8083 | `notification` | `/swagger-ui.html` — `/internal/**` |
| auth-service | 8084 | `core` | `/swagger-ui.html` — `/internal/**` |
| ai-service | 8000 | (DB 없음) | `/docs` (FastAPI) |

> 포트 충돌 · Kafka 토픽 · 마이그레이션 checksum 등 **자주 막히는 지점과 해결법**,
> 그리고 패키지 구조·코드 작성 위치는 [`docs/GETTING_STARTED.md`](docs/GETTING_STARTED.md)에 정리돼 있다.

---

## 11. 문서 지도

| 문서 | 언제 보는가 |
|---|---|
| [`docs/GETTING_STARTED.md`](docs/GETTING_STARTED.md) | 로컬을 띄울 때. 패키지 구조 · 아키텍처 규칙 · 트러블슈팅 |
| [`docs/CURRENT_STATE.md`](docs/CURRENT_STATE.md) | 새 작업을 시작할 때. 현재 버전 · 확정 결정 · 제외 기능 |
| [`docs/requirements/`](docs/requirements/README.md) | FR / NFR / BR 정본 292개 |
| [`docs/요구사항 정의서.md`](docs/요구사항%20정의서.md) | v1.5 서비스 범위 · 화면 · 데이터 · E2E 인수 시나리오 |
| [`docs/api-spec/`](docs/api-spec/README.md) | HTTP 계약과 승인 상태 |
| [`docs/event-contract.md`](docs/event-contract.md) | Kafka 비동기 계약 (Envelope · 순서 · 멱등성) |
| [`docs/specs/`](docs/specs/) | 작업별 Spec 136개 (동결 문서). 중요한 구현은 여기부터 |
| [`docs/verification/`](docs/verification/) | 실제 실행 검증 기록과 그 한계 |
| [`docs/아키텍쳐_v2.html`](docs/아키텍쳐_v2.html) | 서비스 · Topic · 네트워크 경계 (**v53**) |
| [`docs/schema-ownership.md`](docs/schema-ownership.md) | 테이블이 어느 서비스 소유인지 |
| [`docs/environment/CI-가이드.md`](docs/environment/CI-가이드.md) | MR에서 CI가 실패했을 때 |

새 세션은 `CURRENT_STATE → requirements → API/Event → 아키텍처` 순서로 읽는다.

---

## 12. 팀

| 이름 | 담당 |
|---|---|
| 박재명 | |
| 최주연 | |
| 박상은 | |
| 최태선 | |
| 김민서 | |
| 고대영 | |

---

**앞서가게** · SSAFY 15기 자율 프로젝트 · 2026.08 ~ 2026.09
