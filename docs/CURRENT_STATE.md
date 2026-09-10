# 현재 개발 기준

> 기준 문서: 요구사항 정의서 v1.5 및 `docs/requirements/`
>
> 상태 확인일: 2026-09-09

새로운 팀원이나 작업 세션은 이 문서를 먼저 읽고, 담당 영역의 요구사항과 계약을 확인한 뒤 작업한다.

## 고정 UI 기준

프론트·디자인은 사용자가 지정한 **최종 오프라인 프로토타입을 99% 그대로 따르는 방향**이다. 현재 원본·구체적 배치·필수 예외는 [최종 프로토타입 기준](PROTOTYPE_FINAL_ALIGNMENT.md)의 §0을 읽는다. 프로토타입을 단순 분위기 참고로 취급해 새 디자인을 만들지 않는다. 계산·권한·실제 데이터 처리는 요구사항/API, 서비스 경계는 아래 고정 아키텍처를 따른다.

## 고정 아키텍처와 개발 중 문서 동기화

2026-09-08 사용자 지정 기준은 [아키텍쳐_v2.html](아키텍쳐_v2.html)이다. **이 HTML은 수정하지 않고**, 서비스 경계·통신·데이터 소유 구조는 이 파일을 따른다. 개발하면서 영향을 받는 요구사항·ERD·API·Event·정책에 명확한 불일치가 있으면 함께 수정한다. 절차와 권한 경계는 [하네스의 상시 확인 규칙](harness/README.md#개발-시-항상-확인할-기준--2026-09-08-사용자-지정)을 따른다.

HTML의 브라우저 제목(v54)과 본문 제목(v53)은 다르므로 숫자만으로 최신성을 판단하지 않는다. 그림 안에서 Gateway의 Job 등록 설명과 Simulation A의 Kafka Producer 화살표가 함께 보이는 등 세부 책임이 모호한 부분은 해당 구현 시 명시적으로 정리하며, 그림이나 이미 구현된 인증·Job 경로를 임의로 다시 설계하지 않는다.

## 브랜치 상태

343의 `e520a73` 커밋·푸시 이후, 사용자 지적으로 ‘계산 해상도’ 행과 결과 화면의 개발용 문구를 정리했다. 내부 검증과 필수 주의사항은 유지한다. 2026-09-09 사용자가 이 후속 수정의 커밋·푸시와 최신 Develop의 작업 브랜치 병합을 별도로 승인했다.

추가 사용자 요청으로 ‘후보 최저 잔액’·차이·유입/유출·기본 예상·자료 상태도 결과 화면에서 쉬운 말로 교정한다. 최소 잔액 비교의 증가/감소/동일, 월말 자료 한계와 잔액/순현금흐름 구분은 유지한다. 문구 정본은 [FE 화면 계약](FRONTEND_PROTOTYPE_CONTRACT.md#결과-화면-사용자-문구--2026-09-09-후속-승인)이며 계산·API 계약 변경이나 Git 반영을 뜻하지 않는다.

이어 선택 월 비교 영역을 사용자 첨부 원본처럼 월·카드명·4개 금액의 얇은 한 줄 요약으로 교정했다. 만원 표시와 접힌 입출금 상세를 사용하고 계산값은 유지한다. 카드별 직접 비용은 현재 결과 projection에 없어 임의 대체하지 않는다. 구체적 표시 경계는 [FE 화면 계약](FRONTEND_PROTOTYPE_CONTRACT.md#선택-월-요약-띠--2026-09-09-원본-대조-교정)에 기록한다.

커밋 준비 fetch에서 최신 Develop `fb5d369`를 확인하고 `3636aa8`로 현재 343 브랜치에 병합했다. 기존 미커밋 13개 파일은 해시가 모두 유지됐고, 겹친 API/요구사항 문서 3개의 자동 병합 결과를 검토했다. 병합 작업 트리의 프론트 152개 테스트·타입 검사·린트·빌드 통과, 통합/분할 요구사항 292개 일치. 실제 Jira 343은 박재명·Task·In Progress·2 SP·Sprint 3·Epic 8로 재확인했으며 상태는 변경하지 않았다. 최신 Git 반영 결과는 이 문서를 포함한 작업 브랜치 이력을 확인한다. MR 생성·병합과 실제 서버 연동 완료는 이번 인계 범위가 아니다.

2026-09-09 FE-014-2 후속 작업은 최신 원격 Develop `e623ba7`(224 저장 매핑·414 진단 Controller 병합 포함)을 확인하고 `feature/fe-result-analysis-S15P21A308-343` 브랜치에서 진행한다. 사용자가 결과 기술 정보 숨김·펼침 아이콘 `+`/`−` 교정 후 커밋·푸시를 승인했다. Git 반영 상태는 해당 브랜치의 실제 커밋·원격 이력에서 확인한다. MR 생성·병합·Jira 개발 상태 변경은 수행하지 않는다. 아래 224/272/342 브랜치 설명은 당시 이력이다.

2026-09-09 QA-010 후속 작업은 원격 Develop `b70ba62`(413의 V1 재생성 병합)을 확인한 뒤 사용자 승인으로 `feature/be-simulation-storage-mapping-S15P21A308-224`에서 진행한다. 기존 미커밋 문서 교정을 보존했다. 구현·검증 완료 후 사용자가 커밋·푸시를 별도로 승인했다. Git 반영 상태는 이 문서를 포함한 작업 브랜치의 커밋·원격 이력으로 확인하며, MR 생성·병합·공용 DB 적용·배포는 포함하지 않는다. 아래 이전 SHA는 각 작업 당시 기록이다.

2026-09-08 대시보드 구현 시 확인한 루트 로컬 `Develop` HEAD는 `336da370565bca06a2e7d0bd02e3ed5cc7f0f1ac`이다. 최종 프로토타입 문서 커밋 `e1c0cca`가 이 merge commit으로 반영되어 있다. 과거 대조 기준 `b8bb536`과 문서 브랜치 `docs/common-prototype-final-S15P21A308-29`의 미병합 안내는 당시 기록이며 현재 상태가 아니다. 별도 `.worktrees/requirements-spec`의 미커밋 변경은 루트에 반영됐다고 간주하지 않는다.

현재 체크아웃의 인프라 기준은 고정 아키텍처 파일의 Gateway/Auth/Financial/Simulation/AI/Notification 6개 서비스다. Auth 분리, Gateway의 DB 미접근, 금융 API/Batch 배포 분리 등 후속 인프라 변경을 이전 문서로 덮어쓰지 않는다. 원격 최신성은 이 로컬 스냅샷만으로 단정하지 않는다.

작업 시작 시 `git status --short --branch`와 원격 Develop을 다시 확인하고, 사용자 변경이 있는 작업 트리를 강제 pull/전환하지 않는다.

### BE-001 공통 오류·요청 추적 검증 범위

2026-09-09 [S15P21A308-231](https://ssafy.atlassian.net/browse/S15P21A308-231) 작업은
Gateway·Auth·Financial·Simulation·Notification의 HTTP 오류 응답/요청 추적 회귀 테스트 보강이다.
[Spec과 검증 기록](specs/2026-09-09-common-error-tracing-tests.md)을 확인한다.
MockMvc·Filter 검증은 실제 인증/권한·서비스 간 네트워크·비동기 Job 추적이나 BE-001 전체 완료를 뜻하지 않는다.
API REVIEW 상태, Jira 개발 상태와 고정 아키텍처는 변경하지 않는다.

### FE-008 화면 구현 범위

박재명 담당 [S15P21A308-271](https://ssafy.atlassian.net/browse/S15P21A308-271)의 샘플 기반 대시보드를 `frontend/src/features/dashboard`에 구현했다. [Spec](specs/2026-09-08-dashboard-fe008.md)에 검증과 남은 연동을 기록한다. 실제 인증·사업장 맥락·DASH-01은 연결 전이며, API `REVIEW`나 Jira 개발 상태를 이 화면 작업만으로 완료 처리하지 않는다. 커밋·푸시는 별도 요청 전까지 하지 않는다.



### FE-009 결과 비교 화면 범위

박재명 담당 [S15P21A308-272](https://ssafy.atlassian.net/browse/S15P21A308-272)의 `/scenarios/result`는 `frontend/src/features/result-comparison`의 **샘플 기반 결과 비교 화면**이다. 전년도 실제·현재 계획·선택 표시하는 기본 예상, 월별 상세·숫자 표·요약 및 위험 해상도를 구분한다. [Spec](specs/2026-09-08-result-comparison-fe009.md)에 구현 범위와 검증을 기록한다. 현재 대시보드와 같은 샘플 계획을 사용한다.

사용자 교정에 따라 원본 SimReport의 판정·잔액 세 장면·유형 적합도·원인/개선안·기여도·하단 액션을 복원한다. FE-009/014/015는 같은 화면 안의 개발 책임 분담이며 미연동 구획을 제거할 근거가 아니다. [FE 24개 화면 계약](FRONTEND_PROTOTYPE_CONTRACT.md)을 공통 인수 기준으로 적용한다.

실제 SIM-02/인증·사업장 선택, FE-014의 실제 원인/개선안 데이터, FE-015 저장/히스토리·FE-020 Job 연결은 완료되지 않았다. 내부 FE 모델은 확정 API DTO가 아니며 SIM-02 REVIEW 보완안을 합의 후 어댑터로 연결한다. 공통 셸은 `features/result-comparison/SimulationShell.tsx`의 임시 재사용 컴포넌트이며 FE-002 정본을 대체하지 않는다.

343에서는 같은 SimReport 03의 원인·후보 행 펼침·Trade-off·하단 출처/가정 표시를 구현한다. 결과 문맥 불일치/잘못된 후보는 차단하고 분석 오류가 원본 잔액·그래프를 숨기지 않게 한다. 사용자 요청으로 결과 ID·Twin/Engine·예측 모델 버전은 화면에서 제거하고 내부 검증에는 유지한다. 프로토타입 진입점만 명시적 샘플 후보를 사용하며 실제 결과에 샘플을 대입하지 않는다. 후보 적용/저장 및 실제 서버 어댑터는 미연동이다. [343 Spec](specs/2026-09-09-result-analysis-fe014-2.md)의 최신 검증 기록을 확인한다. 2026-09-09 실제 Jira 조회에서 343은 박재명·Task·To Do·2 SP·Sprint 3·Epic 8로 확인했으며 이번 구현 중 상태를 바꾸지 않았다.

작업 브랜치 `feature/fe-result-comparison-S15P21A308-272`는 사용자 승인으로 대시보드 커밋 `0b05afd`에서 분리했다. 후속 숫자 표 교정과 커밋·푸시를 명시적으로 승인받았으며, 원격 확인 후 대시보드 MR 병합 커밋 `af7c1bb`까지 fast-forward했다. 2026-09-09 재조회에서 기준 `origin/Develop`은 `af7c1bb`로 확인했다. 이후 작업도 새로 fetch하여 최신성을 확인해야 한다. MR 생성·병합·Jira 개발 완료 전환은 이번 승인에 포함되지 않는다.

## 현재 제품 범위

### 2026-09-08 최종 오프라인 프로토타입 추가 반영

- 최신 UI 참고본은 `앞서가게 프로토타입 (오프라인).html`이다. [최종 반영 기준](PROTOTYPE_FINAL_ALIGNMENT.md)에 금액 인라인 편집, 월말 잔액 Preview, 배치 메모/영속 저장 경계와 남은 데모 차이를 정리했다.
- [문서·Jira 반영 결과](reviews/PROTOTYPE_FINAL_SYNC_2026-09-08.md)에 수정한 이슈 15건과 검증 범위를 기록했다. 실제 Jira 담당자·상태·SP·Sprint는 유지했다.
- 지출 효과의 매출 기준 데모 계산은 채택하지 않고 비용 분모 정책을 유지한다. 새 API 추가 없이 CARD/SCN/SIM 계약을 보완한다.
- 현재 Jira의 기존 실명 배정을 문서로 동기화했다. FE-009/014/015/020=박재명, FE-013=박상은, BE-038/043·INF-002=최태선. 기존 이슈 상태·SP·Sprint는 유지한다.

### 2026-09-08 LocalFlow-v6 반영

- [v6 변경 기준](PROTOTYPE_V6_ALIGNMENT.md)을 먼저 확인한다. 선택 단계의 직접 금액 입력, 비용 대비 지출률, 회차 길이/효과 기간, 지키기형·최고 매출형을 현재 흐름으로 반영했다.
- `CARD-10` 정성 추천을 추가했으며 기존 요약 CARD-09와 분리한다. 사용자 수치 확인 없이 계산에 적용하지 않는다.
- [v6 공통 API 계약](api-spec/prototype-v6.md)은 소비자 검토용 REVIEW다. 과거 유형/분모 없는 카드는 재확인 없이 새 계산으로 이행하지 않는다.


### 2026-09-07 계산 정책 보완

- [기본 예상·공헌이익·나비효과 정책](FINANCIAL_SIMULATION_POLICY.md)을 추가하고 관련 FR·BR 및 통합 요구사항을 보완했다.
- 시뮬레이션은 기준월 포함 12개월이다. 30일 진단은 별도 기능으로 유지하며 30일 뒤에 12개월을 붙이지 않는다.
- 매출 변화 원인에 맞는 비용만 연동하고 공헌이익·운영손익·현금흐름을 구분한다. 기본 예상 대비 전체 영향과 직접 효과만 대비 나비효과를 분리한다.
- AI 나비효과 정성 추천과 기존 CARD-09 입력 요약은 별개다. 추천은 사용자 선택·입력 확정 전 계산에 적용하지 않는다.
- [API 보완안](api-spec/financial-calculation.md)은 `REVIEW`다. 추천 전달 경로는 9월 8일 CARD-10으로 보완했다. 원가 입력의 상세·겹침/RANGE·위험 해상도·기존 카드 이행은 구현 담당자 검토가 필요하다. 코드·DB·Event Payload는 이번 문서 수정 범위가 아니다.

### 서비스 개요

앞서가게는 카페·소형 외식업 소상공인의 사업용 계좌·POS·정산 데이터를 Financial Twin으로 구성하고, 미래 계획과 외부 변화를 적용해 현금흐름 위험과 대안을 계산하는 서비스다.

핵심 결과는 다음 네 질문에 답한다.

- `WHEN`: 자금 부족 또는 최소 유지 잔액 위반이 언제 발생하는가?
- `HOW MUCH`: 최대 부족액과 안전마진은 얼마인가?
- `WHY`: 어떤 카드·비용·정산 지연이 결과에 영향을 주었는가?
- `WHAT IF`: 어떤 금액·실행 월·결제 조건을 바꾸면 위험을 줄일 수 있는가?

## v1.5 확정 결정

### 서비스 경계 — 아키텍처 v53 (2026-09-07)

기준 문서는 [아키텍처 v53](아키텍쳐_v2.html)이다. `아키텍쳐.html`(v41)은 이전 버전이다.

- **서비스는 6개다.** Gateway / **Auth** / Financial / **Simulation** / AI / Notification.
  Auth 를 별도 배포 서비스로 분리했다 — 근거 `NFR-011`.
  이전 결정(Auth = Edge 내부 모듈)은 폐기됐다.
- **`core` 스키마 소유자는 Auth Service 다.** Gateway 는 스키마도 DB 계정도 갖지 않는다.
  Ownership *판정*은 Gateway 가 하되 입력은 JWT claim(RS256 공개키 로컬 검증)과
  Auth 가 채운 Redis 권한 캐시이며, 캐시 miss 는 Auth Internal REST 로 채운다.
  **DB 로 fallback 하지 않는다.**
- **JWT 는 RS256.** 개인키는 auth-service 에만, Gateway 는 공개키만 받는다.
- DB 계정은 스키마 소유 4개뿐이다 — `auth_app` / `financial_app` / `simulation_app` /
  `notification_app`. `edge_app` 은 폐지됐다.
- 모듈·패키지 이름은 **`gateway-api` / `simulation-service`** 다 (`com.ssafy.apseogage.{gateway,simulation}`).
  **시나리오는 도메인 개념으로 남는다** — `SCENARIO_RISK_CHANGED` · Decision Card ·
  ScenarioVersion 같은 이름은 바꾸지 않았다. 개명 대상은 서비스 이름뿐이다.
- **Financial 과 Simulation 은 서비스 하나가 배포 단위 2개다.** 같은 모듈·같은 이미지·같은
  DB 계정을 쓰고 Spring 프로파일만 다르다.

  | 배포 단위 | 프로파일 | 포트 | Flyway | Outbox 발행 |
  |---|---|---|---|---|
  | financial-service | `api` | 8081 | **ON** | X (Outbox 에 쓰기만) |
  | financial-batch | `batch` | 8085 | OFF | **O** |
  | simulation-service (A) | `api,worker` | 8082 | **ON** | — |
  | simulation-b (B) | `worker` | 미개방 | OFF | — |

  Server B 는 `--profile scale` 로만 뜬다 (평소 미기동). 조건 4개는 OQ-010.
- **Kafka Topic 은 6개다** — 작업 큐 3(`*_REQUESTED`) + 도메인 이벤트 3.
  `FINANCIAL_SYNC_REQUESTED` · `AI_EXPLANATION_REQUESTED` 는 **토픽만 있고 Producer/Consumer 가 없다.**
  계약 정본은 [`event-contract.md`](event-contract.md) §2.
- 운영 컨테이너 상시 **11개** (`mem_limit` 약 5.4GB), Server B 를 켜면 **12개** (약 5.9GB). EC2 16GB.

구현 Spec (둘 다 완료):
[`specs/2026-09-07-auth-service-split.md`](specs/2026-09-07-auth-service-split.md) ·
[`specs/2026-09-07-deploy-topology-v53.md`](specs/2026-09-07-deploy-topology-v53.md)

**v53 에서 토폴로지는 다 들어왔고, 남은 것은 기능이다.** `financial/batch/` 는 `.java` 0개,
AI Service 에는 Kafka 라이브러리가 없다. 엔진·SearchPolicy·Butterfly·Risk Analysis 는 전부 미구현이다.

### 데이터 연결

- 사용자는 Toss POS에서 발급·복사한 서비스 코드를 앞서가게에 입력한다. 신규 연결은 `POS-05 → POS-06 → POS-08` 순서로 코드 검증·후보 사업장 확인·사용자 확정을 거치며, 취소할 때는 `POS-07`을 사용한다. 사용자 확정 전에는 POS DataSource를 만들지 않는다.
- 계좌 연결은 `DS-07 → DS-08 → DS-02` 순서로 소유 확인을 시작·검증한 뒤 DataSource를 생성한다. `DS-08` 검증 성공만으로 계좌를 연결하지 않으며, 검증 ID는 `DS-02` 신규 연결 또는 `DS-04` 재연결 성공과 함께 원자적으로 한 번만 소비한다.
- POS 연결 확정과 Initial Sync를 분리한다. 연결된 POS·마스킹 계좌·수집 목표 범위를 확인한 뒤 사용자가 Initial Sync를 시작한다.
- 실패·연결 해제된 POS를 재연결할 때도 `POS-05~08` 확인 흐름을 사용하되 동일한 `adapterMode`·provider 사업장일 때만 기존 DataSource ID와 과거 수집 이력을 유지한다. Mock↔Real 전환은 신규 DataSource로 분리하며, 신규 연결은 Initial Sync, 재연결은 증분 Sync로 이어진다.
- Initial Sync의 목표는 최근 12개월로 고정한다. 제공자가 지원하는 실제 범위만 수집하고 부족 기간·거래 건수·분석 신뢰 수준을 표시한다.

### 카드와 시뮬레이션

- 사용자는 카드 라이브러리 또는 사용자 정의 입력으로 카드를 직접 만든다. 자연어 카드 생성과 확인 질문 흐름은 제공하지 않는다.
- 하나의 카드는 하나의 의사결정과 여러 긍정·부정 효과를 함께 가질 수 있다.
- 카드 실행 시점은 연속 기간만 강제하지 않으며, 하나 이상의 `실행 월`과 비연속 월을 지원한다.
- 잠근 조건은 자동 배치와 재탐색에서 변경하지 않는다.
- 핵심 흐름은 `카드 선택 → 실행 월 선택 → 운영 유형 선택 → 카드 배치 → 결과`의 5단계다.
- 운영 유형은 예측값을 낙관·기준·보수로 바꾸지 않는다. 동일한 입력의 계산값은 유지하고 월별 보유 목표와 배치 평가 기준만 달리한다. 유형은 지키기형/최고 매출형이며 희망 목표 미달과 현금 부족을 분리한다.
- MVP 비교 단위는 동일한 기준월과 Twin 버전의 `기본 예상`과 사용자 계획 1개다.
- 편집기 `PREVIEW`와 Simulation Engine의 최종 결과를 구분하며, 저장·비교·알림 판정에는 성공한 Engine 결과만 사용한다.

### Dashboard와 결과

- Dashboard는 ACTIVE 계획이 있으면 그 최종 결과를, 없으면 최신 기본 예상을 현재 적용 결과로 표시한다.
- 기본 예상과 사용자 계획의 직접 비교는 결과 화면에서 제공한다.
- 결과는 동일한 12개월 축에서 전년도 실제와 현재 계획을 구분하고, 필요할 때 기본 예상도 함께 제공한다.
- 현재 잔액, 지금 사용 가능한 현금, 순현금흐름, 기본 예상과 최소 유지 잔액을 서로 다른 개념으로 표시한다.

### 시나리오 생명주기와 재평가

- 시나리오 상태는 `DRAFT`, `SAVED`, `ACTIVE`, `ARCHIVED`다.
- 사업장마다 ACTIVE 계획은 최대 하나다.
- 신규 확정 Twin 데이터가 반영되면 ACTIVE 계획만 자동 재평가한다.
- SAVED 계획은 저장 당시 결과를 보존한다. 최신 Twin보다 오래되면 `stale`을 표시하고, 사용자가 히스토리 상세를 열거나 재계산을 요청할 때만 최신 결과를 별도 Job으로 생성한다.
- 동일한 `scenarioId + scenarioVersion + twinVersion + engineVersion`의 재평가는 기존 Job 또는 결과를 재사용한다.
- 모든 SAVED 계획의 일괄·일일 자동 재평가는 MVP가 아닌 Medium 확장 범위다.

### AI의 역할

- 금융 숫자와 날짜의 최종 판정은 Simulation Engine이 수행한다.
- AI는 직접 입력한 카드 효과의 종합 영향 요약, Engine 결과 설명, 권한이 확인된 내 가게·저장 계획 기반 질의응답을 담당한다.
- AI CFO 대안 탐색은 Backend가 횟수·탐색 범위를 제한한 Simulation·Optimization Job만 요청할 수 있다. 후보 적용과 Scenario 활성화는 사용자가 별도 화면에서 확정한다.
- AI는 잔액·이자·Cash Gap을 직접 계산하거나 Engine 결과를 수정하지 않는다.
- AI 장애가 발생해도 직접 카드 편집과 Simulation 경로는 유지한다.
- 외부 상권 데이터를 사용하는 답변은 제공 기관·기준 지역·기간·갱신 시점과 해석 한계를 표시한다.
- **`AI에게 물어보기`는 대화 내역을 서버에 저장하지 않는다** (2026-09-08 결정, FR-AI-021·BR-044). 대화는 화면 세션 동안만 유지되고 새로고침·이탈 시 사라진다. 화면이 질문 전에 그 사실을 안내한다.
- `AI-11`(질문 전송)은 동기 응답이며 Job·폴링·대화 복원이 없다. 질의 가능 범위는 `AI-14`로 조회한다. `AI-10`·`AI-12`·`AI-13`은 `DEPRECATED`이고 ERD 의 AI 대화 테이블 4개를 제거했다.

## 신규 구현에서 제외한 API

다음 ID는 추적을 위해 문서에 남아 있지만 `DEPRECATED`이며 새로 구현하거나 호출하지 않는다.

| API | 제외한 흐름 | 현재 대체 경로 |
| --- | --- | --- |
| `AI-01~05` | 자연어 카드 구조화·조회·확인 질문·승인·취소 | 카드 라이브러리와 사용자 정의 직접 입력 |
| `SIM-04~05` | 한계 역산 실행·결과 조회 | Engine 기반 개선안 탐색과 후보 결과 비교 |
| `POS-01~04` | 서버 발급 링크 코드·상태 폴링·취소·설치 Webhook 기반 연결 | `POS-05~08` 서비스 코드 검증·후보 확인·명시적 확정 |

폐기된 ID를 삭제하거나 다른 의미로 재사용하지 않는다.

## API 계약 상태

v1.5 API는 23개 카테고리에 124건이 등록되어 있다.

- 활성 구현 검토 대상: 110건, 현재 `REVIEW`
- 신규 구현 제외: 14건, `DEPRECATED`
- 최종 구현·연동 기준: 담당자 합의를 마친 `READY` 계약

2026-09-08 개정으로 `AI-14`(질의 가능 범위)·`AI-15`(진단 요약)가 신설되고 `AI-10`·`AI-12`·`AI-13`이 `DEPRECATED`가 됐다 (`OQ-011`). 요구사항은 292건이며 `FR-AI-022`가 신설됐다.

`REVIEW`는 요구사항과 프로토타입을 반영했지만 FE·BE·AI 및 관련 데이터 담당자의 계약 합의가 끝나지 않은 상태다. 요청·응답 필드, Enum, 오류 코드나 임시 JSON 구조를 코드에서 먼저 확정하지 않는다.

우선 합의할 계약은 다음과 같다.

1. `CARD-01·02·03·05·06·07`: 실행 월과 운영 유형 계약
2. `SCN-01·03`, `RES-04`: 히스토리와 요청형 재평가 계약
3. `SIM-02`, `DASH-01`: 12개월 배열과 KPI 정의
4. `AUTH-13·14`: 비밀번호 재설정
5. `AI-14` → `AI-11`: 내 가게·계획·외부 근거 기반 질의응답 (동기·무저장)
6. `POS-05~08`: 서비스 코드 확인 → 사업장 Snapshot 확인 → 사용자 확정 → DataSource 생성 경계
7. `DS-07 → DS-08 → DS-02`: 계좌 소유 확인 시작 → 인증값 검증 → DataSource 생성 경계
8. `AI-08~09`: 조회 Tool과 횟수·범위를 제한한 Simulation·Optimization Job 접수 경계
9. `BIZ-04`, `CARD-09`: 복수 사업장 목록과 저장 전 카드 영향 요약
10. `CARD-06 → CARD-07`, `RES-04`, Event Contract 5절: 배치 후보 승인·버전별 재평가·영속 Job 접수

### ERD 검토본과 구현 반영 경계

2026-09-07 수정에서 [ERD.sql](ERD.sql)과 [스키마 배분](schema-ownership.md)을 PostgreSQL REVIEW 검토본으로 갱신했다. 58개 논리 모델/64개 물리 테이블이며, 첨부·기존 원문은 reviews/input에 보존했다. 2026-09-07 검토본은 62/68이었고, 챗봇 무저장 결정(`OQ-011`)으로 `ai_conversation`·`ai_message`·`ai_answer_job`·`ai_answer_source` 4개가 빠졌다. **그 4개는 적용된 적이 없어 삭제 Migration이 필요하지 않다.** 2026-09-09 413에서 64개 테이블의 서비스별 V1 파일이 반영됐고 224에서 Simulation V2를 추가한다. 이는 Migration 파일 기준이며 공용/운영 DB 적용 및 각 API 구현 완료와 다르다. API READY 승인은 해당 담당자와 별도로 확인한다.

- `POS-05~08`: 연결 확인 세션, 사업장 Snapshot 버전, `NEW/RECONNECT`, `AWAITING_CONFIRMATION → COMPLETED/EXPIRED/CANCELLED` 상태, 동일 `adapterMode`·provider 사업장 제약, 사용자 확정과 DataSource 생성·기존 ID 재활성화의 원자성
- `DS-07~08`: 계좌 소유 확인 ID, 만료·시도 횟수·사용 여부, 사업장·사용자·계좌 결합, DS-02 신규 연결·DS-04 재연결 시 일회 소비 제약
- `SYNC-01`: `dataSourceId + providerTransactionId` 또는 결정적 fingerprint 기반 거래 중복 방지 Unique/Upsert 기준
- `AI-11`·`AI-14`: 응답 예산 40초 안에서 LLM 2회 호출과 Tool 조회를 끝내는 것. 초과 시 서버가 Nginx(60s)보다 먼저 끊고 `503` + `Retry-After`를 반환한다

검토용 DDL의 JSON과 Enum은 최종 구현 승인이 아니다. [ERD 수정 결과](reviews/ERD_REMEDIATION_2026-09-07.md)의 API 매핑·트랜잭션·Migration 과제를 적용 전에 검토한다.

## 아직 남은 결정과 병목

> **2026-09-09: `OQ-011`~`OQ-016` 여섯 건이 모두 `RESOLVED`가 됐다.** 근거·선택지·반영 위치는 [Open Questions](open-questions.md)에 있다. 아래는 그 결정에서 **따라 나온 실행 과제**다.

- **`internal/` 계약 4개 중 2개가 골격만 있다** (`OQ-012` `RESOLVED`). [`api-spec/internal/`](api-spec/internal/README.md)을 신설했고 `financial.md`의 **`FIN-I02`·`FIN-I03`은 구현됐고** `FIN-I01`은 초안이다. `ai.md`(`AI-I01`~`I03`)는 구현됐다. **`auth.md`는 최주연, `notification.md`는 Notification 담당·박재명이 채운다** — 소비자 요구만 적어 뒀다. Auth를 임의로 정하지 않은 이유는 권한 모델을 잘못 추측하면 그 어긋남이 인증 경로에 생겨 fail-closed로 전체가 막히기 때문이다.
- **`simulation_run`에 `twin_version_no` Migration이 필요하다** (`OQ-014` `RESOLVED`). 계약의 `twinVersion`은 번호이고 `simulation_run`은 내부 PK만 저장한다. `FIN-I01`이 두 값을 함께 주도록 정했으니, 받는 쪽 컬럼을 새 Flyway 버전으로 쌓아야 한다. **`simulation` 스키마는 최태선 소유**이므로 Migration은 작성하지 않았다. `scenario_version.base_twin_version_id`도 같은 판단이 필요하다.
- **도메인 서비스의 `/internal` 패턴은 세워졌다.** Financial에 `FIN-I03`(진단 요약)과 `FIN-I02`(챗봇용 금융 Safe Context) 두 엔드포인트가 있다. 문맥 헤더는 필터가 아니라 `InternalContextResolver`(`HandlerMethodArgumentResolver`)로 받아 **Controller 시그니처에 `InternalContext` 타입으로 드러난다** — 헤더 요구가 코드에 보인다. 헤더 누락·형식 오류는 `401`(fail-closed), 경로와 헤더의 매장 불일치는 `403`이 아니라 `404`다. 새 `/internal` 엔드포인트는 이 두 개를 본뜨고 `common.md` §13을 먼저 읽는다.
- **Gateway 라우팅이 없어 공개 경로로는 아직 닿지 않는다.** `FIN-I02`·`FIN-I03`·`AI-11`은 서비스 간 호출로만 도달한다. 프런트가 쓰려면 Gateway에 `/api/v1/...` → `/internal/...` 라우팅과 Ownership 판정이 필요하다.
- **`AI-11` 챗봇은 구현됐다** ([Spec](specs/2026-09-09-chatbot-answer-orchestration.md)). `AI-I01`(Tool 계획) → Tool Gateway → `AI-I02`(문장 생성) → 교차검증 → **재생성 1회**까지 40초 예산 안에서 돈다. 루프는 Simulation이 소유한다 (`OQ-015`) — LangGraph를 쓰지 않는다.
  - 근거 없는 숫자·날짜는 재생성 1회 후 답변 전체를 폐기한다 (`DISCARDED` + 수치만).
  - LLM 장애는 `200` + `UNAVAILABLE` + 수치다. `503`은 응답 예산(40초) 초과일 때만이며 `Retry-After`를 붙인다.
  - **기준 Twin 버전은 요청이 준다** (`OQ-020` `RESOLVED`) — Simulation이 최신 버전을 스스로 확인할 수단이 없어 `expectedBasis.twinVersion`을 필수로 확정했다. `AI-14`의 `basis`를 그대로 넘긴다. 조회 후 실제 버전과 다르면 `409`다.
- **AI Service는 구현됐다** (`OQ-015` `RESOLVED`). `ai/ai-service`에 `AI-I01`(Tool 계획)·`AI-I02`(문장 생성)·`AI-I03`(구조화) 세 엔드포인트가 있고, SSAFY GMS 프록시를 통해 `gpt-4o-mini`를 Structured Output(`json_schema` `strict`)으로 부른다. **무상태 조언자다** — 루프와 Tool 실행은 항상 소유 서비스가 갖는다.
  - `LLM_API_KEY`가 비어 있으면 문장을 만들지 않고 `503`을 반환한다. **가짜 요약을 정상처럼 돌려주지 않는다.**
  - 소비 측(`apseogage.ai.base-url` 미설정)에서는 빈이 만들어지지 않아 `UNAVAILABLE` + 확정 수치로 동작한다 (`OQ-016`).
  - 교차검증은 금액·비율·건수·일수에 **날짜까지** 대조한다. 확정 시점과 어긋나면 요약 전체를 폐기한다 (`FR-AI-010`).
- 현재 `READY` API는 0건이다. 110개 활성 계약은 모두 `REVIEW`이므로, 담당 API의 요청·응답·오류·Enum을 소비자와 합의해 `READY`로 바꾸는 일이 구현보다 먼저다.
- `FE-024`는 고대영이다. 실명 미정이던 FE 5건은 위의 Jira 현행 배정으로 정리했고, 명세 책임/구현 담당 구분은 `API_WORK_ASSIGNMENT.md`를 따른다.
- POS 연결 확인 세션, 계좌 소유 확인, 거래 중복 방지 구조는 ERD와 413의 V1에 반영했다. 해당 API·트랜잭션 구현 및 실제 환경 적용 상태는 담당자에게 확인한다.
- Toss POS·금융·외부 상권 데이터의 실제 접근 범위가 확인되지 않았다면 실제 연동을 전제하지 않고 같은 내부 계약의 Mock·Seed·파일 경로를 유지한다.
- 문서 작업 브랜치가 `Develop`에 포함됐는지는 병합 이력으로 확인한다. 2026-09-07 사용자가 문서·ERD 검토본의 커밋·푸시를 별도로 요청했다. Git 반영 상태는 `docs/requirements-spec`의 커밋과 원격 브랜치로 확인하며, `Develop` 병합은 별도 MR·리뷰 승인 대상이다.

## 지금 안전하게 시작할 수 있는 작업

- 담당 Requirement ID의 인수 기준을 읽고 작업별 Spec과 테스트 시나리오 작성
- 외부 계약을 고정하지 않는 순수 도메인 규칙과 결정론적 Engine 테스트 작성
- 담당 API를 FE·BE·AI 및 관련 데이터 담당자와 검토해 `READY` 전환 조건 정리
- 이미 `READY`인 계약이 생긴 뒤 해당 요청·응답 DTO와 연동 구현
- 직접 카드 입력, ACTIVE/SAVED 재평가와 AI 계산 금지 원칙을 위반하는 이전 문구·코드 발견 시 충돌 보고
- 소유 서비스 안의 Tool Gateway 구현 — 조회 Tool은 자기 스키마만 읽으므로 위 미결정 4건에 막히지 않는다 (`S15P21A308-340`·`-404`가 이 경로다)
- Gateway 라우팅 — `AI-11`·`FIN-I02`·`FIN-I03`이 모두 `/internal`에 있고 공개 경로가 없다. 라우팅 계층은 AI 기능이 아니라 공통 인프라다
- 외부 상권 Adapter(`INF-001`) — `COMMERCIAL_AREA_READ`만 미연동으로 남아 있다. **사용자 동의 없이 조회하지 않는다** (`FR-AI-019`)

`REVIEW` API를 최종 계약으로 가정한 FE·BE 병렬 구현, `DEPRECATED` API 신규 구현, 과거 프로토타입만 근거로 한 기능 추가는 시작하지 않는다.

**대화 내역 저장을 전제한 구현도 시작하지 않는다** (`OQ-011`) — 대화 목록·복원·삭제 화면, `AI_ANSWER` Job 폴링·재시도 UI, `ai_conversation` 계열 테이블 접근이 여기 해당한다. 프로토타입 v7에 남아 있는 관련 화면은 폐기된 설계다.

## 최근 수정·검증

2026-09-09 [Jira 224](https://ssafy.atlassian.net/browse/S15P21A308-224)는 사용자가 승인한 저장 매핑 반영·검증을 마쳐 **Done**으로 전환했다. Simulation 전체 테스트 177개 통과, 문서 추적 오류 0. 후속 커밋·푸시 승인에 따라 전체 백엔드 테스트도 다시 실행해 484개 통과(실패·오류·건너뜀 0)를 확인했다. 224 완료는 공용 DB 적용/배포나 카드 CRUD 전체 구현 완료를 뜻하지 않는다.

2026-09-09 QA-001/QA-010 대조에서 챗봇의 **동기 응답·대화 미저장** 안내와 FR-AI-022 → AI-009/AI-15 → Jira 409(고대영·Done) 연결을 교정했다. 이후 사용자가 양쪽 담당자의 동의를 전달해 Simulation V2 저장 매핑 구현을 승인했다. `run_duration_months`·`period_anchor`·`operating_policy`를 추가하고 결과 Snapshot/goalEvaluation 저장 위치와 ERD·API·Flyway 가이드를 맞췄다. V1·고정 아키텍처·엑셀은 변경하지 않는다. 실제 검증과 Jira 전환 기록은 [QA 대조 결과](reviews/QA_222_224_ALIGNMENT_2026-09-09.md)를 확인한다. 222 상태는 사용자가 처리하며 이번 작업은 224에만 반영한다. 전체 카드 CRUD/Engine 구현·API 일괄 READY·공용 DB 적용은 포함하지 않는다. 커밋·푸시는 구현 후 별도로 승인받았다.

2026-09-09 FE-014-1 / [S15P21A308-342](https://ssafy.atlassian.net/browse/S15P21A308-342)은 **272에서 이미 구현한 결과 화면의 v7 통합·보완**이다. 새 결과 페이지를 처음 만든 작업이 아니다. v7 `SimReport`는 고정 샘플 미리보기로 연결되며 실제 Engine/API 연동 완료는 아니다. FE-009 그래프·표와 판정·잔액·적합도·기여도에 같은 결과를 전달하고 관측 시각·미제공 값·요청 상태 처리를 보완했다. 343 원인/후보/상세 근거와 FE-015 저장은 미연동 상태로 유지한다. 사용자가 변경 범위를 확인한 뒤 커밋·푸시를 별도로 승인했으며, MR 생성·병합이나 Jira 개발 완료 처리는 포함하지 않는다. [342 Spec](specs/2026-09-09-result-summary-fe014-1.md)에 실제 표시 변경, 검증 결과와 원본 전체 대조·브라우저 접근 제한을 기록했다.

[문서 수정 결과](reviews/DOCUMENT_REMEDIATION_2026-09-07.md)와 [ERD 수정 결과](reviews/ERD_REMEDIATION_2026-09-07.md)에 지적별 조치와 검사 근거를 기록했다. 원래 감사 보고서는 수정 전 스냅샷이다.

2026-09-08 사용자 승인 교정으로 FE-001~024의 원본 화면 인수 기준과 실제 Jira FE 이슈 31개 설명을 보완했다. 결과 화면은 SimReport 전체 구성을 복원했으며 샘플 표시와 실제 연동을 구분한다. [화면·문서·Jira 교정 및 검증 기록](reviews/PROTOTYPE_FE_FIDELITY_2026-09-08.md)을 참고한다. 당시에는 커밋/푸시하지 않았으며 이후 숫자 표 교정과 함께 인계하도록 승인받았다. 개발 완료 상태 전환은 하지 않는다.

## 상세 문서 읽는 순서

1. [문서 안내](README.md)
2. [Requirements 정본](requirements/README.md)
3. [요구사항 정의서 v1.5](요구사항%20정의서.md)
4. [API 명세](api-spec/README.md) 또는 [Event Contract](event-contract.md)
5. [Open Questions](open-questions.md) — 결정되지 않은 항목. **구현 전에 여기서 막혀 있는지 먼저 본다**
6. [API·구현 업무 분담](API_WORK_ASSIGNMENT.md)
7. [아키텍처 v53](아키텍쳐_v2.html)

**화면 디자인 정본은 최종 `앞서가게 프로토타입 (오프라인).html`**이며 [프론트엔드 화면 구현 계약](FRONTEND_PROTOTYPE_CONTRACT.md)의 구획·배치·동작 기준을 따른다. 과거 프로토타입·기획서·디자인 명세는 배경 참고 자료다. 계산·권한·영속 저장 정책은 요구사항/API 정본을 따르며, 최종 화면에 있더라도 데모 계산·가짜 성공은 복사하지 않는다. 현재 정본과 충돌하는 이전 명칭, 자연어 카드 생성, 확인 질문 Agent Loop나 역산 흐름을 구현 근거로 사용하지 않는다.
