# Simulation 입력 무결성과 AI 숫자 차단

작성일: 2026-09-11

Jira: S15P21A308-264 (Sprint 2) — BE-027

근거 Requirement:
- FR-SIM-001 — 입력 Snapshot 저장
- FR-SIM-002 — 동일 엔진 버전·동일 입력은 동일 결과
- FR-SIM-014 — AI가 생성한 숫자를 금융 입력으로 사용하지 않는다. 승인값·실제 데이터·명시적 가정만 입력된다
- FR-SIM-015 — 엔진 버전을 결과와 함께 저장
- FR-SIM-016 — 편집기 미리보기와 최종 결과를 구분. 저장·비교 기준은 성공한 Engine 결과만 사용
- FR-SIM-017 — 미리보기 계산도 결정론적 규칙을 사용
- FR-SIM-018 — Result는 데이터 기준 시점·기간·품질·가정·Twin·Scenario·예측 모델·엔진 버전을 포함
- FR-AI-010 — AI는 잔액·이자·Cash Gap을 직접 계산·수정하지 않는다. 불일치 시 Engine 값을 표시하고 AI 응답을 폐기
- NFR-001 — 결정론
- NFR-004 — 데이터 시점·기간·품질·Twin·입력·가정·엔진 버전 추적
- NFR-006 — 계좌번호·개인식별정보 비노출
- NFR-034 — 외부 LLM에는 Safe Context만
- BR-001 / BR-002 / BR-003 / BR-004 — POS 매출과 현금 유입 분리, `EXPECTED`·`OBSERVED` 이중 계산 금지, 분류 신뢰 순서
- BR-009 — 불확실한 매출 효과는 사용자 입력·승인 가정만 사용
- BR-013 — AI의 모든 금액·날짜는 Engine 또는 승인 입력으로 추적 가능
- BR-015 — `SCENARIO` 값은 사용자가 확정한 카드·효과에서만 나온다
- BR-016 — `PREVIEW`를 저장·비교·알림 판정에 쓰지 않는다
- BR-019 — 같은 원본 이벤트·데이터 버전을 두 번 계산하지 않는다
- BR-020 — 장기 Job은 시작 시점 Twin 버전으로 완료
- BR-044 — v1.5는 자연어 카드 생성을 제공하지 않는다

관련 API:
- SIM-01 (시뮬레이션 실행 접수) — 입력 Snapshot 고정 지점
- SIM-02 (결과 리포트 조회) — `dataBasis`·`limitations` 노출 지점
- CARD-08 (편집기 미리보기) — `PREVIEW` 구분. **배선은 BE-044** (§제외 범위)
- 소비자: AI-06 (결과 설명), AI-11 (질의응답)

관련 Event:
- 없음

이전 Spec:
- `docs/specs/2026-09-10-daily-cashflow-engine.md` (BE-021 — `CashflowEntry`·`DailyLedgerInput`)
- `docs/specs/2026-09-10-monthly-projection-engine.md` (BE-022 — `MonthlyProjectionInput`·거부 규칙)
- `docs/specs/2026-09-10-simulation-result-persistence.md` (BE-023 — `input_snapshot`·`assumption_snapshot`)
- `docs/specs/2026-09-11-dashboard-goal-metrics.md` (BE-024 — `reserveSource`·목표 평가)
- `docs/specs/2026-09-11-baseline-plan-comparison.md` (BE-025 — `SCENARIO` 계열·`causeContributions`)
- `docs/specs/2026-09-08-ai-tool-gateway.md` (BE-037 — allowlist·Ownership·감사 로그. **이미 구현**)
- `docs/specs/2026-09-10-ai-boundary-validation.md` (BE-037-2 — AI 오류 경계·마스킹. **이미 구현**)
- `docs/specs/2026-09-10-simulation-result-explanation.md` (AI-06 — 숫자 교차검증·폐기. **이미 구현**)

요구사항과 차이:
- **`OQ-040` `OPEN`** — `minimumReserve`에 승인된 출처가 없어 프로덕션에서 항상 0원이고 `BR-006`이
  무력화된다. 승인 출처 `core.store.minimumReserveAmount`는 Auth 소유라 Simulation이 직접 읽을 수
  없다 (CLAUDE.md §6). **이 Spec은 그 결정을 하지 않는다.** OQ-040이 이미 적어 둔 결정 전 구현
  방침을 그대로 따른다 — *"`SimulationInput`의 현재 동작(없으면 0원)을 임의로 바꾸지 않는다. 대신
  0원이 '설정하지 않음'인지 '정말 0원'인지 구분되지 않는다는 사실을 결과 `limitations`에 남기는
  것을 BE-027 범위로 본다. 값을 추정해 채우지 않는다."*
- **`BR-015`(승인 상태 검증)는 이번에 검증할 대상이 없다.** Worker가 카드를 전개하지 않아 모든
  Run이 BASELINE이고 `Origin.SCENARIO` 값을 만드는 프로덕션 코드가 0건이다 (BE-025 §예외상황 7).
  카드 계열(BE-028~BE-033)이 들어온 뒤에야 검증 대상이 생긴다 — §제외 범위.
- **`FR-SIM-014`는 "차단 로직 신설"이 아니라 "경로 부재 고정"이다.** `BR-044`로 자연어 카드 생성이
  범위 밖이라 AI 출력이 Engine 입력이 되는 코드가 **0건**이다. 막을 것이 없는 상태에서 막는 코드를
  만들면 쓰이지 않는 방어 코드가 된다 (CLAUDE.md §8). 산출물은 **그 부재를 회귀로 고정하는 것**이다
  (§핵심 설계 1).
- **요구사항 정의서가 이미 제외한 것** — `FR-SIM-003`~`FR-SIM-010`(계산 정의 자체, BE-021·BE-022),
  `FR-SIM-011`·`FR-SIM-012`(비교·기여도, BE-025), `BR-023`(백테스트 한계), `BR-024`~`BR-026`(인증·계정).
  이 Spec은 그 제외를 그대로 따른다.

API 변경 여부:
- 없음

Event Contract 변경 여부:
- 없음

---

## 목표

Engine에 들어가는 모든 값이 **실제 데이터 · 사용자 승인값 · 명시적 가정** 셋 중 하나임을 보증하고,
그 출처를 결과까지 끌고 간다 (FR-SIM-014).

이 업무의 상당 부분은 **이미 구현돼 있다.** 2026-09-11 코드 대조 결과 다음이 확인됐다.

| 요구 | 현재 상태 |
|---|---|
| 출처 4종 (`OBSERVED`/`EXPECTED`/`PLANNED`/`SCENARIO`) | `CashflowEntry.Origin`에 **있다.** `origin`은 `Objects.requireNonNull`로 필수다 (`CashflowEntry.java:27`) |
| 같은 `eventId` 두 건 거부 (BR-019) | `DailyLedgerInput.java:58-64`·`MonthlyProjectionInput.java:118-124`가 **이미 거부한다** |
| `PREVIEW` 격리 (BR-016) | Worker는 FINAL만 만든다 — `SimulationRun.java:44`가 "PREVIEW는 이 경로를 타지 않는다"로 못박았다 |
| 입력 Snapshot 고정 (FR-SIM-001, BR-020) | BE-023이 `simulation_run.input_snapshot`에 `baseDate`·`baseMonth`·`minimumReserveAmount`·Twin 버전·`scenarioVersion`·`engineVersion`을 굳힌다 |
| AI 숫자 교차검증·폐기 (FR-AI-010) | `SummaryVerifier`·`FigureExtractor`·`ResultExplanationService`가 **이미 있다** (AI-06, AI-009) |
| AI 출력 → Engine 입력 경로 | **0건.** `BR-044`로 자연어 카드 생성이 범위 밖이다 |

그래서 이 Spec이 실제로 만드는 것은 **셋뿐**이다.

1. **없는 경로가 계속 없음을 기계가 지키게 한다** — 지금은 사람이 기억해야만 지켜진다.
2. **`minimumReserve`가 0원인 것이 "설정하지 않음"임을 결과가 말하게 한다** — 지금은 침묵한다 (OQ-040).
3. **이미 있는 거부·격리를 계약 테스트로 고정한다** — 지금은 구현 세부사항이라 조용히 사라질 수 있다.

## 구현 범위

1. **AI → Engine 입력 경로 부재를 ArchUnit으로 고정** (FR-SIM-014, BR-013, BR-044)
   `engine.domain`·`run.application`의 입력 생성 경로가 `ai..` 패키지에 의존하지 않는다. 이 방향이
   핵심이다 — 기존 규칙(`aiQueryPathsDoNotRecomputeViaEngineDomain`, QA-003 Phase B)은 **조회 경로가
   Engine을 부르지 않는다**는 반대 방향이라 이 경로를 잡지 못한다.

2. **`minimumReserve` 미설정 모호성을 `limitations`에 기록** (OQ-040 결정 전 방침, FR-SIM-018, NFR-004)
   접수 Snapshot의 `minimumReserve`가 0원이면 두 축 입력의 `limitations`에 그 사실을 남긴다.
   **값을 바꾸지 않는다.** 주입 지점은 §핵심 설계 2.

3. **이미 있는 무결성 규칙을 계약 테스트로 고정** (BR-019, BR-001~004, BR-016, FR-SIM-016·017)
   - 같은 `eventId` 두 건 → 두 축 모두 거부 (이미 동작함. 회귀로 고정)
   - `origin`이 없는 `CashflowEntry` 생성 불가 (이미 동작함. 회귀로 고정)
   - Worker가 만든 Run의 `result_type`이 항상 `FINAL`이고 `PREVIEW`가 저장·비교 경로에 들어가지
     않는다 (이미 동작함. 회귀로 고정)

4. **오류 응답·로그에 입력 원문·PII가 남지 않음을 검증** (NFR-006, NFR-024, NFR-032)
   거부 경로(`INVALID_JOB_INPUT`)의 사용자 노출 메시지와 로그에 계좌번호·거래 상대방 실명·입력
   원문이 실리지 않는다. `JobFailure.message()`는 이미 고정 문구를 쓰므로 **PII를 실제로 담은
   입력으로 유출이 없음을 직접 증명**한다 (BE-022 리뷰 M-6의 "자기충족 테스트" 지적을 반복하지 않는다).

## 제외 범위

**이미 구현돼 있다. 다시 만들지 않는다.** (요구사항 정의서 §제외 범위)

- **AI Tool Gateway** — allowlist·Capability·Ownership·Basis·감사 로그 (BE-037)
- **AI 요청·응답 오류 경계와 자유 텍스트 마스킹** — BE-037-2
- **AI 출력 숫자·날짜 교차검증과 폐기** — `SummaryVerifier`·`FigureExtractor`·`ResultExplanationService`
  (AI-06, AI-009). `FR-AI-010`의 "불일치 시 Engine 값 표시·AI 폐기"는 그쪽이 소유한다

**다른 업무 소유다.**

- **일별·월별 지표의 계산 정의 자체** — BE-021·BE-022 (`FR-SIM-003`~`FR-SIM-010`)
- **진단·Dashboard 지표** — BE-024 · **비교·기여도** — BE-025 (`FR-SIM-011`·`FR-SIM-012`)
- **Result 영속 저장** — BE-023
- **`BR-015` 승인 상태 검증** — `Origin.SCENARIO` 값을 만드는 코드가 생긴 뒤 (BE-028~BE-033).
  지금 만들면 **대상이 없는 검증**이라 항상 통과한다
- **`minimumReserve` 승인 출처 결정과 배선** — `OQ-040`. Auth·Gateway·Simulation 합의 사항이고
  계약 변경(SIM-01 Body 또는 Gateway 중계)을 동반한다. 이 Spec은 **결정하지 않고 모호성만 드러낸다**
- **`CARD-08` Preview 배선** — BE-044. 이 Spec은 Worker 경로의 `PREVIEW` 부재만 고정한다
- **Hard Constraint·탐색 제약** — BE-034·BE-035·BE-036
- **시나리오 생명주기·재평가** — BE-041·BE-043 · **공통 Job 멱등·재시도, Kafka·Redis** — BE-042
- **인증·계정 연결** — BE-002 계열 (`BR-024`~`BR-026`)
- **백테스트 한계 공개** — `BR-023` · **화면 구현** — FE

## 핵심 설계

### 1. 막을 것이 없을 때 만드는 것은 "검증"이 아니라 "회귀"다

`FR-SIM-014`는 "AI가 생성한 숫자를 금융 입력으로 사용하지 않아야 한다"이다. 자연스러운 독해는
"입력 검증기를 만들어 AI발 값을 거른다"지만, **이 저장소에는 걸러낼 값이 없다.** `BR-044`가
v1.5에서 자연어 카드 생성을 범위 밖으로 뒀고, AI 패키지의 산출물이 `CashflowEntry`나
`MonthlyProjectionInput`으로 흘러드는 코드가 0건이다.

없는 입력을 검사하는 Validator를 만들면 **항상 통과하는 코드**가 된다. 그것은 요구사항을 충족한
것처럼 보이게 할 뿐 아무것도 지키지 않는다 (CLAUDE.md §8).

그래서 **방향을 뒤집는다.** 검사 대상은 값이 아니라 **의존 방향**이다.

```
금지: run.application · engine.domain  →  ai..
허용: ai..  →  (저장된 결과 읽기)
```

이 방향이면 나중에 누군가 "AI가 만든 추정 매출을 입력에 넣자"고 코드를 쓰는 순간 빌드가 깨진다.
값이 아니라 **경로**를 막으므로 대상이 없어도 유효하다.

**기존 규칙과 다른 방향임을 분명히 한다.** `ArchitectureRulesTest`에는 이미
`aiQueryPathsDoNotRecomputeViaEngineDomain`(QA-003 Phase B)이 있으나 그것은
`ai..`·`*.presentation..`이 **engine.domain을 부르지 않는다**는 규칙이다. 조회 경로의 재계산을
막을 뿐, **입력 경로가 AI를 부르는 것**은 잡지 못한다. 두 규칙은 서로를 대체하지 않는다.

> 2026-09-11에 "ArchUnit 규칙을 새로 추가하지 않는다"는 결정이 있었으나 같은 날 **취소**됐다
> (`docs/APSEOGAGE_PROJECT_SETUP_GUIDE.md`에서 해당 절 삭제). 새 규칙 추가에 제약이 없다.

### 2. 0원과 "설정하지 않음"은 다르다 (OQ-040)

`SimulationInput.parse`가 `minimumReserve`를 읽고 **없으면 0원**으로 채운다
(`SimulationInput.java:33`). SIM-01 Body에도 FIN-I01 응답에도 그 필드가 없으므로 프로덕션에서 이
값은 항상 0원이다. 결과는 조용하다 — `firstReserveBreachAt`이 언제나 `null`이고 화면은 "위반 없음"을
보여준다. **틀린 값이 아니라 "안전하다"는 답을 낸다.**

OQ-040이 미결이므로 **값을 고치지 않는다.** 대신 결과가 그 사실을 말하게 한다.

```
minimumReserve == 0  →  limitations 에 "최소 유지 잔액이 설정되지 않아 위반 판정을 하지 못했습니다"
```

**주입 지점은 `RestTwinSnapshotClient`다.** 근거 셋:

1. 두 축 입력(`DailyLedgerInput`·`MonthlyProjectionInput`)이 **모두** `limitations`를 갖고, 그 값을
   FIN-I01 응답에서 읽어 넣는 곳이 이 어댑터 하나다 (`RestTwinSnapshotClient.java:190`, `:302`).
2. 어댑터는 `fetchProjectionInputs(..., minimumReserve, ...)`로 **그 값을 이미 받는다.** 새 인자가
   필요 없다.
3. Worker에서 붙이면 `MonthlyProjectionInput`을 다시 만들어야 하는데, 현재 wither는
   `withMonthlyGoals` 하나뿐이라 `withLimitations`를 새로 만들게 된다 — 한 줄을 위해 타입을 넓힌다.

`limitations`는 `MonthlyProjection.limitations`를 거쳐 SIM-02 `dataBasis.limitations`로 나간다
(BE-022 §4). 이미 있는 통로를 쓴다 — **새 필드도 새 컬럼도 만들지 않는다.**

**0원이 정말 0원인 경우와 구분되지 않는 것은 그대로 둔다.** 구분하려면 `minimumReserve`를
`Optional`이나 nullable로 바꿔야 하고, 그것은 OQ-040이 결정할 계약 변경이다. 이 Spec은 "구분할 수
없다는 사실"을 노출할 뿐이다.

### 3. 이미 있는 것을 다시 만들지 않는다

`Origin` 4종·`eventId`·`sourceType`이 `CashflowEntry`에 이미 있고, `eventId` 중복은 두 축 입력
생성자가 이미 거부한다. 요구사항 정의서의 "착수 전 확인"이 *"새 타입을 만들기 전에 이것으로
충분한지 먼저 확인한다"*고 못박았다.

확인 결과 **충분하다.** 새 `Provenance` 타입도, 별도 Validator 클래스도 만들지 않는다.
이 Spec이 추가하는 것은 **그 규칙들이 사라지지 않게 하는 테스트**다.

다만 한 가지는 짚어 둔다 — `CashflowEntry`의 3-arg 축약 생성자(`CashflowEntry.java:31`)가
`eventId`·`sourceType`·`label`을 `null`로 채운다. `eventId`가 `null`이면 중복 검사에서 **제외된다**
(`filter(Objects::nonNull)`). 즉 `eventId` 없는 흐름은 몇 건이 들어와도 BR-019에 걸리지 않는다.
이것은 기존 두 축 결합 경로(`SimulationEngine#run`)를 위한 의도된 여유이고
(`CashflowEntry.java:17` javadoc), 두 축 분리 후 프로덕션 경로는 어댑터가 `eventId`를 채운다.
**이 Spec은 그 동작을 바꾸지 않고, 그것이 의도임을 테스트 이름에 남긴다.**

### 4. `PREVIEW`는 구조로 이미 격리돼 있다

`BR-016`·`FR-SIM-016`은 "PREVIEW를 저장·비교·알림 판정에 쓰지 않는다"이다. Worker는
`SimulationRun.completed(...)`만 호출하고 그 결과는 항상 `FINAL`이다 (`SimulationRun.java:44`).
`SimulationResultReadTool`도 `result_type IN ('FINAL','REEVALUATED')`로 이미 거른다.

**격리가 코드 구조에서 나오므로 런타임 검증보다 회귀 테스트가 맞다.** "Worker가 만든 Run은
`PREVIEW`가 아니다"를 단언한다. `FR-SIM-017`(미리보기 결정론)은 미리보기를 만드는 경로(CARD-08,
BE-044)가 생긴 뒤에 검증 대상이 된다 — §제외 범위.

### 5. 새 트랜잭션·새 Migration·새 계약이 없다

이 Spec의 산출물은 **테스트 + `limitations` 문자열 한 줄**이다. DB·API·Event 계약을 바꾸지 않고,
BE-023이 여는 트랜잭션도 건드리지 않는다. `engine/domain`의 순수성(NFR-001)도 그대로다 —
`limitations`는 이미 입력 필드다.

## API 영향

계약 변경 없음. `SIM-02` `dataBasis.limitations`에 문자열이 하나 더 실릴 수 있으나, 그 필드는
`array<string>`이고 "일별 자료가 없는 구간, 가정 한계 등"을 담는 자리로 이미 정의돼 있다.

| API | 영향 |
|---|---|
| SIM-01 | 없음 — `minimumReserve` 필드 추가는 OQ-040 결정 사항이라 이 Spec이 하지 않는다 |
| SIM-02 | `dataBasis.limitations`에 최소 유지 잔액 미설정 문구가 추가될 수 있다. 명세 변경 아님 |
| CARD-08 | 없음 — BE-044 |
| AI-06 / AI-11 | 없음 — 저장값을 읽는 소비자다 |

**Living Document 수정 필요: 없음.**

## DB 영향

**없음.** Migration을 추가하지 않고 컬럼을 매핑하지 않는다. `limitations`는 기존
`current_month_basis`/`assumption_snapshot`과 달리 **컬럼이 아니라 엔진 입력·결과의 필드**이며,
SIM-02 응답 조립 시점에 나간다.

## Event 영향

없음.

## 예외 상황

1. **`minimumReserve`가 0원이다** — 정상. 값을 바꾸지 않고 `limitations`에 사유를 남긴다. Job을
   실패시키지 않는다 — 현금 흐름·Cash Gap 지표는 최소 유지 잔액 없이도 유효하다.
2. **`minimumReserve`가 0원보다 크다** — 정상. `limitations`에 아무것도 추가하지 않는다.
   문구를 항상 싣지 않는다 — 그러면 한계가 아니라 소음이 된다.
3. **`minimumReserve`가 음수** — 이미 `SimulationInput.java:35`가 거부한다. 그대로 둔다.
4. **같은 `eventId` 두 건** — 이미 두 축 입력 생성자가 `IllegalArgumentException`으로 거부하고
   Worker가 `INVALID_JOB_INPUT`(`retryable=false`)으로 옮긴다. 그대로 둔다.
5. **`eventId`가 `null`인 흐름이 여러 건** — 중복 검사에서 제외된다. §핵심 설계 3의 의도된 동작이며
   테스트 이름에 그 사실을 남긴다. **동작을 바꾸지 않는다.**
6. **`origin`이 `null`** — `CashflowEntry` 생성자가 이미 거부한다.
7. **AI 패키지를 입력 경로에서 import** — ArchUnit이 빌드를 깨뜨린다. 런타임 예외가 아니다.
8. **`Origin.SCENARIO` 값이 승인 없이 들어옴 (BR-015)** — 검증 대상이 아직 없다. BE-028~033이
   카드를 전개하기 시작하면 그때 별도 Spec으로 붙인다. **지금 통과하는 테스트를 만들지 않는다.**

## 테스트 기준

### 정상 흐름

1. **AI 경로 부재 (ArchUnit)** — `run.application`·`engine.domain`이 `ai..`에 의존하지 않는다.
   규칙을 지우거나 의존을 실제로 추가하면 **실패해야 한다** — 규칙 추가 후 임시로 import를 넣어
   RED를 한 번 확인하고 되돌린다.
2. **기존 AI 규칙과 공존** — `aiQueryPathsDoNotRecomputeViaEngineDomain`(조회 방향)과 새 규칙(입력
   방향)이 **둘 다** 통과한다. 한쪽이 다른 쪽을 대체하지 않음을 이름과 `because`로 구분한다.
3. **`minimumReserve = 0` → `limitations`에 사유** — 두 축 입력(`DailyLedgerInput`·
   `MonthlyProjectionInput`) **모두**에 문구가 들어간다. 한 축만 확인하지 않는다.
4. **`minimumReserve > 0` → 문구 없음** — FIN-I01이 준 `limitations`가 그대로 유지되고 항목이
   늘지 않는다.
5. **문구가 SIM-02까지 도달** — `MonthlyProjection.limitations`에 실려 나온다 (BE-022의
   월중 위험 한계 문구와 **함께** 들어간다 — 덮어쓰지 않는다).
6. **`minimumReserve` 값 자체는 바뀌지 않는다** — `limitations`를 추가해도 `effectiveReserveAmount`·
   `minimumReserveMargin` 계산 결과가 원 단위로 동일하다. 기록이 계산을 바꾸지 않음을 고정한다.

### 실패 흐름

7. **같은 `eventId` 두 건 → 거부** — 두 축 모두 `IllegalArgumentException`이고 Worker가
   `INVALID_JOB_INPUT`으로 옮긴다. 하나를 골라 쓰지 않는다 (BR-019).
8. **`origin`이 `null` → 생성 불가** — `CashflowEntry` 생성자가 거부한다.
9. **`minimumReserve` 음수 → 거부** — `SimulationInput.parse`가 거부한다.
10. **거부 시 부분 결과가 남지 않는다** — `simulation_result`·`simulation_timeline`에 행이 생기지
    않는다 (BE-023 트랜잭션 경계 재확인).

### 주요 Edge Case

11. **`PREVIEW` 격리** — Worker가 만든 `SimulationRun`의 `result_type`이 `FINAL`이다. `PREVIEW`가
    저장 경로로 들어오지 않는다 (BR-016).
12. **`eventId`가 `null`인 흐름 여러 건** — 거부되지 않는다. **의도된 동작**임을 테스트 이름에
    명시한다 (§핵심 설계 3, §예외상황 5).
13. **`limitations`가 빈 배열로 온 경우** — `minimumReserve = 0`이면 문구 하나만 든 리스트가 된다.
    FIN-I01이 준 항목을 잃지 않는다.
14. **결정론 (NFR-001)** — 같은 입력 2회 실행의 `limitations`가 **순서까지** 같다. 문구를 조건부로
    붙이므로 순서가 흔들릴 여지가 없음을 고정한다.

### PII·로그 (NFR-006, NFR-024, NFR-032)

15. **거부 경로의 사용자 메시지에 입력 원문이 없다** — `JobFailure.INVALID_JOB_INPUT.message()`가
    고정 문구이고 예외 메시지·입력값이 섞이지 않는다.
16. **PII를 실제로 담은 입력으로 유출 부재를 증명한다** — 계좌번호·거래 상대방 실명을
    `label`·`sourceType`에 담은 `CashflowEntry`로 Job을 실패시키고, 사용자 응답·로그 어디에도 그
    값이 나타나지 않음을 확인한다. **입력에 PII가 애초에 없어 통과하는 자기충족 테스트를 만들지
    않는다** (BE-022 리뷰 M-6).

### 검증 불가 — 이유를 남긴다

- **`BR-015` 승인 상태 검증** — `Origin.SCENARIO` 값을 만드는 프로덕션 코드가 0건이라 검증 대상이
  없다. BE-028~BE-033 이후.
- **`FR-SIM-017` 미리보기 결정론** — 미리보기를 만드는 경로(CARD-08)가 BE-044 소유라 이번에 돌릴
  대상이 없다.
- **`minimumReserve`의 승인 출처 정합성** — `OQ-040` 미결. "0원이 설정하지 않음인지"를 구분하는
  테스트는 계약이 정해진 뒤에야 쓸 수 있다.
- **`FR-AI-010` 불일치 시 폐기** — AI-06·AI-009가 이미 `SummaryVerifier`·`FigureExtractor`로
  검증한다. 이 Spec에서 중복 검증하지 않는다.

### 실행 명령

```bash
./gradlew :simulation-service:test --tests '*ArchitectureRulesTest' \
                                   --tests '*SimulationInputTest' \
                                   --tests '*SimulationJobWorkerTest' \
                                   --tests '*RestTwinSnapshotClientTest'
./gradlew :simulation-service:test      # Docker Desktop 필요
python infra/seed/tools/generate_seed.py --verify    # exit 0 — 골든 미변경
```

## 미결정 사항

### OQ-040 — `minimumReserve`의 승인된 출처

이 Spec은 결정하지 않는다. 결정 전 방침대로 **동작을 바꾸지 않고 모호성만 결과에 남긴다**.
결정이 나면 반영 위치는 OQ-040이 이미 적어 뒀다 — `docs/api-spec/endpoints/sim.md` §SIM-01,
`docs/api-spec/internal/financial.md` §FIN-I01, `SimulationInput.java`, 그리고 **이 Spec을 잇는 새 Spec**.

OQ-040의 추천은 2안(Gateway가 접수 중계 시 Auth Internal REST로 조회해 붙인다)이다. 어느 안으로
결정되든 이 Spec이 만드는 `limitations` 기록은 **버려지지 않는다** — 값이 실제로 설정되면 조건이
거짓이 되어 문구가 붙지 않을 뿐이다.

### `limitations` 문구의 최종 문안

사용자에게 그대로 노출되는 문자열이다. 이 Spec은 의미(*"최소 유지 잔액이 설정되지 않아 위반 판정을
하지 못했습니다"*)를 정하고, 최종 문안은 화면 담당(FE-008·FE-014)과 맞춘다. **의미를 바꾸는 수정은
이 Spec의 범위 밖이다.**
