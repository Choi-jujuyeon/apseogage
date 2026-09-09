# 반복 거래 탐지와 분류 확인

작성일: 2026-09-09

- 담당자: 박상은
- Jira: [S15P21A308-244](https://ssafy.atlassian.net/browse/S15P21A308-244) (`AI-001`) · [S15P21A308-237](https://ssafy.atlassian.net/browse/S15P21A308-237) (`BE-012`) · Sprint 3
- 근거 Requirement: FR-NORM-001, FR-NORM-002, FR-NORM-003, FR-NORM-004, FR-NORM-005, FR-NORM-006, FR-NORM-007, FR-NORM-008, FR-NORM-009, FR-NORM-010, FR-NORM-011, FR-NORM-012, FR-NORM-013, FR-TWIN-021 / BR-004, BR-029, BR-043
- 관련 API: [REC-01](../api-spec/endpoints/rec.md) · [REC-02](../api-spec/endpoints/rec.md) · [REC-03](../api-spec/endpoints/rec.md) · [TX-02](../api-spec/endpoints/tx.md) · [TX-03](../api-spec/endpoints/tx.md) · [TX-04](../api-spec/endpoints/tx.md)
- 관련 Event: 없음 (확인 대기 — §Event 영향)
- 이전 Spec: 없음
- 요구사항과 차이: 있음. `AI-001` 의 `기술·연동` 이 `Python Service` 로 적혀 있으나 이 Spec 은 **Financial(Java)** 구현을 전제한다. 근거는 §핵심 설계 1. 요구사항 정의서 표기 수정은 박재명 합의 대상이다.
- API 변경 여부: 있음(완료). `REC-01` 은 커밋 `e37a14a` 에서 보완했다. `REC-02`·`REC-03` 은 김민서 확인 대기다. 상태는 모두 `REVIEW` 를 유지한다.
- Event Contract 변경 여부: 없음

## 목표

거래 원본에서 **반복 후보를 결정론적으로 탐지**하고, 사용자가 **확인·수정·제외**해 Financial Twin 기준선에 반영되게 한다. 카테고리 판정은 Rule 이 1차로 하고, 판정하지 못한 것은 `UNCLASSIFIED` 로 보존한다.

`AI-001` 과 `BE-012` 를 한 Spec 으로 쓰는 이유는 근거 요구사항 15개가 겹치고(차이는 `FR-NORM-013` 하나), 같은 테이블을 다루며, 탐지 결과의 끝단 검증이 확인 API 없이는 불가능하기 때문이다 ([SDD 가이드](../SDD%20가이드.md) §8).

## 구현 범위

**① 반복성 탐지 (`AI-001`)**

- 거래일·금액·상대방·적요·주기로 반복 후보 생성 (`FR-NORM-004`)
- 주기 `MONTHLY` / `WEEKLY` / `BUSINESS_DAY`, 평균 금액, 금액 편차, 발생 횟수, 근거 거래, 다음 예상 발생일 산출
- 급여성 반복 **수취인 수**를 후보로 제시. 직원 수로 확정하지 않는다 (`FR-NORM-007`)
- 같은 입력이면 같은 후보·같은 값이 나오는 **결정론** 보장

**② Rule 카테고리 1차 판정 (`AI-001`)**

- 상대방 정규화명·적요 키워드·방향으로 `RENT` `PAYROLL` `LOAN` `LEASE` `UTILITY` `SUBSCRIPTION` `SUPPLY` 판정 (`FR-NORM-005`)
- 판정하지 못하면 `UNCLASSIFIED`. `OTHER` 로 내리지 않는다 (`FR-NORM-009`)
- `classificationSource = MERCHANT_RULE`, `categoryConfidence`, `categoryReason` 산출

**③ 확인·수정·제외 API (`BE-012`)**

- `REC-01` 후보 목록 조회 (상태 필터·페이지네이션)
- `REC-02` 단건 확인·수정·제외, `REC-03` 일괄 확정 (`Idempotency-Key`)
- `TX-02` 거래 분류 변경·분석 제외, 적용 범위 선택 (`FR-NORM-010`)
- `TX-03` 분류 규칙 목록, `TX-04` 규칙 되돌리기
- 사용자 확정 분류를 Rule·AI 판정보다 우선 적용 (`FR-NORM-008`, `BR-004`)
- 미분류·낮은 신뢰도 거래 우선 노출 (`FR-NORM-013`)

**④ 반복비 / 일회성 구분 (`BE-012`)**

- 일회성으로 확정한 지출을 다음 기간 반복 기준선에서 제외 (`BR-029`, `FR-NORM-012`)
- **과거 거래 자체는 보존한다.** 삭제·숨김이 아니다

## 제외 범위

- **AI 카테고리 추정** — `classificationSource = AI_INTERPRETED` 는 [`AI-007`](https://ssafy.atlassian.net/browse/S15P21A308-320)(Medium) 범위다. 이번에 LLM 을 쓰지 않는다
- **화면** — `FE-006` (`ClassifyModal`·`TwinReport`). [프론트엔드 화면 구현 계약](../FRONTEND_PROTOTYPE_CONTRACT.md) 참조
- **Twin 생성·재생성** — `TWIN-01`, 김민서 범위. 이 Spec 은 후보 확정까지만 다룬다
- **거래 수집·정규화** — `BE-005`(증분 동기화)·`BE-007`(POS Import)·`BE-013`(CashFlowEvent 정규화)이 선행이며 김민서 범위다
- **DB Migration 작성** — §DB 영향의 컬럼 부족을 기록만 한다. 스키마 변경은 소유자 합의 후 별도 작업
- **`REC-02`·`REC-03` 계약 확정** — `twinRebuildRequired` 등 김민서 확인 대기
- Jira 상태 변경·브랜치 조작·푸시·MR 생성

## 핵심 설계

### 1. 구현 위치는 Financial 이다

`AI-001` 의 티켓 표기는 `Python Service` 이나 아래 근거로 **Financial(Java)** 에 둔다. 사용자 승인을 받았다.

| 근거 | 확인 |
| --- | --- |
| `architecture-guard` 책임 귀속표에서 **정규화·Deterministic 탐지는 Financial**. AI 행에는 패턴 탐지가 없다 | 하네스 Skill |
| `recurring_pattern`·`recurring_pattern_event`·`classification_rule` 이 `financial` 스키마 | `ERD.sql`, `schema-ownership.md` |
| Flyway 마이그레이션이 `backend/financial-service` 에 있다 | 파일 3개 |
| `ai-service` 에 DB 드라이버가 없다. `CLAUDE.md` §6 상 AI 는 DB 계정도 없다 | `pyproject.toml` |
| `financial/pattern/{domain,application,infrastructure,presentation}` 골격이 이미 있다 | `.gitkeep` |
| 티켓의 `관련 API 범주: TX, TWIN, DASH` 가 전부 Financial 소유 | Jira |
| `FR-NORM-004` 가 **재현 가능성**을 인수 기준으로 요구한다. LLM 이 필요하지 않다 | `FR-NORM.md` |

### 2. 4층 분리 — 숫자 판정은 Backend, 의미 해석은 AI

```text
① 반복성 탐지    Financial 결정론   detectionConfidence · frequency · averageAmount   AI-001
② Rule 카테고리  Financial 결정론   classificationSource = MERCHANT_RULE              AI-001
③ AI 의미 판정   AI Service         classificationSource = AI_INTERPRETED             AI-007
④ 사용자 확정    Financial API      classificationSource = USER_INPUT                 BE-012
```

우선순위는 `④ > ② > ③` 이다 (`FR-NORM-008`, `BR-004`). `BR-043` 이 *"금액·평소 범위·발생 시점은 Rule 또는 분석 결과로 계산하고 AI 설명과 구분한다"* 를 요구하므로 **AI 는 `suggestedCategory` 만 제안하고 `averageAmount`·`frequency` 를 만들지 않는다** (`CLAUDE.md` §7).

`AI-007`(Medium)이 없어도 ①②만으로 `REC-01` 이 성립한다. Rule 이 못 잡으면 `UNCLASSIFIED` 가 정상 상태다 (`FR-NORM-009`). **Highest 기능이 Medium 기능에 의존하지 않는다.**

### 3. 결정론 보장 (`FR-NORM-004`)

`scenario/engine/domain` 을 레퍼런스로 삼는다. 탐지 도메인은 순수 계산으로 유지한다.

- 계산 경로에 `HashMap` 등 순회 순서가 보장되지 않는 자료구조를 두지 않는다
- `LocalDate.now()` 를 부르지 않는다. 기준일을 인자로 주입받는다
- 금액은 원 단위 정수. `double`·`BigDecimal` 을 쓰지 않는다 (`FR-NORM-003`)
- 같은 `(businessId, storeId, 기준일, 거래 집합)` 이면 같은 후보 집합·같은 값·같은 순서

### 4. `amountVariance` 산식 — 표본표준편차, 원 단위 반올림

요구사항에 산식이 없어 이 Spec 에서 정한다. 재현성을 위해 하나로 고정한다.

```text
n >= 2 :  amountVariance = round( sqrt( sum((xi - mean)^2) / (n - 1) ) )
n  = 1 :  amountVariance = 0
```

- 계산은 정수 누적으로 하고 **마지막에 한 번만 반올림**한다. 중간 반올림을 하지 않는다
- 최대−최소(range)가 아니라 표준편차를 쓰는 이유는 이상치 1건이 편차를 과대 표시하지 않게 하기 위해서다
- `n = 1` 이면 반복 후보로 만들지 않으므로 실제로는 `n >= 2` 만 존재한다

### 5. 후보 동일성과 재동기화

재동기화 때 같은 패턴이 새 후보로 다시 뜨면 사용자가 같은 확인을 반복한다.

- 후보 동일성 키: `(businessId, storeId, direction, merchant_name_normalized, frequency)`
- 같은 키의 기존 후보가 있으면 **새로 만들지 않고 갱신**한다
- `status` 가 `CONFIRMED`·`MODIFIED`·`EXCLUDED` 인 후보는 **Rule 재판정으로 덮지 않는다** (`FR-NORM-008`)
- 사용자 확정 이후 금액·주기가 달라지면 후보를 갱신하되 `classificationSource = USER_INPUT` 과 확정 카테고리는 보존한다

### 6. 일회성 확정은 삭제가 아니다

`BR-029` 는 *"다음 기간의 반복 기준선에 자동 포함하지 않는다"* 이고 `FR-NORM-012` 는 *"해당 과거 거래 자체는 보존된다"* 이다.

- `EXCLUDED` 는 후보 상태 변경이며 `cash_flow_event` 를 지우거나 숨기지 않는다
- 기준선 산출 시 `EXCLUDED` 후보만 제외한다
- 사용자가 다시 반복으로 되돌릴 수 있어야 한다 (`FR-NORM-010`) — **`REC` 에 되돌리기 경로가 없다.** §예외 상황 참조

### 7. 트랜잭션·멱등성

- `REC-02` 단건 처리는 단일 트랜잭션. 후보 상태와 `classification_rule` 생성을 함께 커밋한다
- `REC-03` 일괄 확정은 `Idempotency-Key` 로 중복 실행을 막는다. **건별 실패가 나머지를 막지 않고** `failures` 로 반환한다
- 이미 처리한 후보에 `REC-02` 재요청은 `409 CANDIDATE_ALREADY_PROCESSED`

## API 영향

`REC-01` 은 커밋 `e37a14a` 에서 보완을 마쳤다 — `UNCLASSIFIED` 추가, `classificationSource`·`categoryConfidence`·`categoryReason`·`needsReview` 추가, `confidence` → `detectionConfidence` 개명, `endsAt`·`page` 추가. 필드명과 신뢰도 임계값은 같은 파일의 `TX-01` 을 따랐다.

`REC-02`·`REC-03` 은 아래가 정해져야 확정된다 (김민서 확인 대기).

- `twinRebuildRequired` 가 `true` 일 때 Twin 재생성을 누가 트리거하는가
- `reflectedInTwin` 이 언제 `true` 가 되는가. `REC-01` 응답에도 필요한가
- `관련 이벤트: 없음` 이 맞는가
- `CARD_SETTLEMENT`·`DELIVERY_SETTLEMENT` 를 반복 후보 카테고리에서 제거하는가

`TX-02`·`TX-03`·`TX-04` 는 이번에 계약을 바꾸지 않는다. `TX-01` 은 이미 `classificationSource`·`needsReview` 를 갖고 있다.

**어느 API 도 `READY` 로 올리지 않는다.** 담당자 합의 전이다.

## DB 영향

**스키마 변경이 필요하다. 이번 Spec 에서는 기록만 하고 Migration 을 쓰지 않는다.**

`financial.recurring_pattern` 현재 컬럼으로는 보완된 `REC-01` 계약을 저장할 수 없다.

| 필요한 값 | 현재 | 필요 |
| --- | --- | --- |
| 반복성 탐지 신뢰도 | `confidence` | 유지 (`detectionConfidence` 로 매핑) |
| 분류 신뢰도 | **없음** | `category_confidence DECIMAL(5,4) NULL` |
| 분류 출처 | **없음** | `category_source VARCHAR(20) NOT NULL` |
| 분류 근거 | **없음** | `category_reason VARCHAR(500) NULL` |
| 검토 필요 | **없음** | `needs_review BOOLEAN NOT NULL` |
| 반복 종료 예정일 | **없음** | `ends_at DATE NULL` |
| 발생 횟수 | **없음** | `occurrence_count INT NOT NULL` |

`confidence` 컬럼이 하나뿐이라 **탐지 신뢰도와 분류 신뢰도를 분리 저장할 수 없다.** `BR-043` 이 둘의 구분을 요구하므로 컬럼 추가가 필요하다.

`financial.classification_rule` 은 현재 컬럼(`rule_type`·`merchant_name_normalized`·`direction`·`category`·`apply_scope`·`rule_status`)으로 `FR-NORM-010`(적용 범위)·`TX-03`·`TX-04` 를 충족한다. 변경 없음.

스키마 소유는 Financial 이고 이 테이블을 채우는 `BE-013` 이 김민서 범위이므로 **컬럼 추가는 김민서 합의 후 별도 Migration 작업**으로 진행한다.

## Event 영향

없음 — 단, **확인이 필요하다.**

`REC-01~03` 모두 `관련 이벤트: 없음` 인데 `FR-NORM-006` 의 인수 기준이 *"결정이 Twin 생성에 반영된다"* 이고 Twin 갱신은 [Event Contract](../event-contract.md) 상 `FINANCIAL_TWIN_UPDATED` 를 발행한다. 후보 확정 → Twin 재생성 → 이벤트 경로가 맞다면 REC 계약에 관련 이벤트를 적어야 한다. 김민서 확인 대기다.

이 Spec 은 **새 Topic 을 만들지 않는다.** `BR-021`(Kafka 메시지를 DB 가 직접 소비하지 않는다)에 해당하는 변경도 없다.

## 예외 상황

- **판정 불가** — Rule 이 카테고리를 못 정하면 `UNCLASSIFIED` + `needsReview: true`. `OTHER` 로 내리지 않는다
- **데이터 부족** — 3개월 미만이면 확정 표현을 쓰지 않고 신뢰 수준을 낮춘다 (`FR-TWIN-008`)
- **주기 경계** — 28·30·31일 월과 영업일 기준이 섞이면 `MONTHLY` 판정이 흔들린다. 일자 오차 허용폭을 고정하고 그 값을 결정론 입력으로 다룬다
- **금액 변동** — 공과금처럼 매달 금액이 다른 반복은 편차가 크다. 편차만으로 반복성을 부정하지 않는다
- **사용자 확정 보호** — 재동기화·재탐지가 `USER_INPUT` 을 덮으면 `BR-004` 위반이다
- **되돌리기 경로 부재** — `FR-NORM-010` 이 *"이후 되돌릴 수 있다"* 를 요구하는데 `REC-02` 는 처리 완료 후보에 `409` 를 낸다. `TX-04` 는 규칙만 되돌린다. **후보 상태를 `DETECTED` 로 되돌리는 경로가 계약에 없다.** `REC-02` 확정 시 함께 정한다
- **부분 실패** — `REC-03` 일괄 확정에서 일부 실패해도 나머지는 처리하고 `failures` 로 반환한다
- **타 사업장 자원** — `403` 이 아니라 `404` ([API 공통 규약](../api-spec/common.md))

## 테스트 기준

**결정론 (`FR-NORM-004`)**

- 같은 거래 집합·같은 기준일로 두 번 탐지 → 후보 ID·값·순서가 완전히 같다
- 거래 입력 순서를 섞어도 결과가 같다
- `LocalDate.now()` 미사용을 ArchUnit 으로 강제한다

**산식**

- `amountVariance` 표본표준편차·원 단위 반올림. `[100, 100, 100]` → `0`, `[100, 200, 300]` → `100`
- 중간 반올림이 없는지 원 단위로 검증한다

**분류 우선순위 (`FR-NORM-008`, `BR-004`)**

- 사용자 확정(`USER_INPUT`) 후 재동기화 → 카테고리·출처가 유지된다
- Rule 판정이 있는 후보에 사용자가 다른 카테고리를 지정 → `USER_INPUT` 이 이긴다

**미분류 (`FR-NORM-009`)**

- Rule 미일치 → `UNCLASSIFIED` (`OTHER` 아님), `needsReview: true`
- `categoryConfidence` 0.60~0.85 구간 → `needsReview: true`

**일회성 (`BR-029`, `FR-NORM-012`)**

- `EXCLUDED` 확정 후 기준선에서 빠진다
- **`cash_flow_event` 원본이 남아 있다**

**API**

- `REC-01` 상태 필터·페이지네이션이 `page` 응답과 일치
- `REC-02` `MODIFIED` 인데 `category` 누락 → `400 VALIDATION_ERROR`
- `REC-02` 처리 완료 후보 재요청 → `409 CANDIDATE_ALREADY_PROCESSED`
- `REC-03` 동일 `Idempotency-Key` 재요청 → 자원 1개
- `REC-03` 부분 실패 → `200` + `failures`
- 타 사업장 `storeId` → `404`

**실행 명령**

```bash
./gradlew :financial-service:test
```

```bash
./gradlew test
```

## 남은 작업 및 인계

- **김민서 확인 4건** — `twinRebuildRequired` 주체, `reflectedInTwin` 갱신 시점, 관련 이벤트 적정성, 정산 카테고리 2개 제거. `REC-02`·`REC-03` 확정을 막고 있다
- **`recurring_pattern` 컬럼 6개 추가** — 김민서 합의 후 Migration. 이 Spec 은 필요성만 기록했다
- **`AI-001` 티켓 `기술·연동` 표기 수정** — `Python Service` → Financial. 박재명 합의 대상
- **후보 되돌리기 경로** — `FR-NORM-010` 충족을 위해 `REC-02` 계약에 추가 검토
- **선행 대기** — `BE-005`·`BE-007`(김민서) 거래 데이터, `BE-001`(박재명) 공통 구조. 도착 전에는 골든 거래셋으로 규칙을 검증한다
- 이번 Spec 시점에는 구현·테스트를 실행하지 않았다. 구현 검증 기록은 작업 후 이 문서에 추가한다
