# 현재 개발 기준

## 2026-09-17 · S15P21A308-450 / TX-01~05 Seed 1.1.0 제작

사용자 요청으로 1.0.0을 보존하고 합성 거래처·동일 거래처 표기 변형·단건 fallback 자료를
1.1.0으로 추가했다. 원장 226건의 금액·날짜·잔액은 불변이며 새 manifest와 거래 인수 기대값을 제공한다.
생성 17파일 재현성 및 Python 1건, 기존/신규 Java Seed 30건 검증 통과.
서비스 기본은 1.0.0 그대로다. OI-053 정규화와 명시적 버전 배선 전에는 전체 HTTP 인수 미완료다.
[Spec](specs/2026-09-17-seed-110-transaction-acceptance.md), [검증](verification/2026-09-17-seed-110.md).
사용자 요청으로 Seed 제작 범위와 검증 기록을 함께 발행한다. 전체 HTTP 인수 및 Jira 상태 변경은 포함하지 않는다.

## 2026-09-17 · S15P21A308-437 / FE-022-1 Develop 통합·발행

사용자 승인으로 구현을 보존하고 Develop `99178d20`을 로컬 병합했다.
상태 문서의 437·450 이력을 함께 보존했고 제품 코드 충돌은 없었다.
통합 후 Financial 70건, Gateway/OpenAPI 35건, FE 938건 및 타입·린트·빌드 통과.
DS 공개 경로의 프런트 생성 타입도 갱신했다. 기존 lint 경고 4건/번들 안내 유지.
구현·검증 문서를 작업 브랜치에 발행한다. 실제 공급자·전체 E2E·원격 CI는 미검증이며
MR 생성·병합·Jira Done은 수행하지 않는다. 아래 미발행 기록은 이전 시점의 이력이다.

## 2026-09-17 · S15P21A308-437 / FE-022-1 발행 준비 재검증

기존 DS-01·03·05 구현을 보존하고 이번에 Gateway 13건, Financial 68건, FE 800건을 통과했다.
타입·린트·빌드도 통과했다(기존 lint 경고 2건/번들 안내 유지).
최신 Develop `f074456a`에 해당 공개 라우팅·FE 연결은 없으며 기존 기준 `baeced70`보다 40커밋 앞이다.
새 gap 사유는 현재 코드에서 처리한다. 최신 통합본·실제 공급자·HTTP/브라우저 재실행·원격 CI는 미검증이다.
검증 기록과 MR 초안을 준비했으며 커밋·푸시·병합·Jira Done은 수행하지 않았다.

## 2026-09-17 · S15P21A308-437 / FE-022-1 데이터 소스 조회·자료 보존 해제 연결

마이페이지의 계좌·POS/정산 목록과 상세를 DS-01·03 공개 Gateway에 연결하고,
DS-05 자료 보존 해제를 사용자 확인 뒤 실행하도록 연결했다. Financial 기존 서비스를 재사용하며
인증·사업장 범위·안전한 공개 응답 투영을 적용했다.
로컬 실제 Auth/Gateway/Financial과 격리 DB로 조회·범위·인증 응답을 확인했고,
브라우저에서 합성 계정 로그인, 잔액·기간 표시와 사업장 전환 시 이전 자료 제거를 확인했다.
DS-05 브라우저에서 해제 상태와 1건 보존 표시를 확인했다. 격리 DB SQL에서도 data_source 상태 DISCONNECTED와 source_record 1건 보존을 확인했다.
DS-05 후 프런트 전체 **67파일·800건**, 타입 검사·빌드 통과. 린트 오류는 없고 기존 경고 2건을 유지한다.
실제 금융기관·POS 연결 검증은 아니다. DS-02·04·06~08 및 SYNC/POS 쓰기는 이번 범위에서 제외한다.
계약 REVIEW·고정 아키텍처·DB를 변경하지 않았다. 커밋·푸시·Jira 상태 변경은 하지 않았다.
상세는 [검증 기록](reviews/2026-09-17-mypage-datasource-integration-verification.md)을 따른다.

## 2026-09-17 · S15P21A308-450 / TX-01~05 실제 거래 검토 연결

- 사용자 승인으로 TX-01 종류 코드를 저장 어휘 그대로 공개하고 한글 표시한다.
  category12와 TX-02~05 승인 정책을 유지했다. FR-NORM-001·002·008·009·010·011 / FR-DATA-013 범위다.
- Financial 거래 목록, Gateway 공개 TX-01~05, FE `#transaction-review`를 연결했다.
  일괄 대상 확인·변경한 축만 저장·규칙 되돌리기·페이지 이동·제외 거래 포함·범위 전환 오류 처리를 구현했다.
  REC 화면과 고정 아키텍처는 보존했다. 이전 449의 TX-01 REVIEW 기록은 당시 이력이다.
- 이번 검증: Financial 79건, Gateway 21건 및 OpenAPI 1건, FE 전체 803건 통과.
  타입·린트·빌드 통과. 마지막 표시 정리 후 집중 53건도 통과했다(합산하지 않음).
- 실제 Auth/Gateway/Financial + 일회용 PostgreSQL/Redis HTTP 70개 assertion,
  브라우저 실제 로그인·일괄 2건 저장·규칙 되돌리기까지 확인했다.
- 커밋 전 추가 검증: Financial **80건**, FE **803건**과 타입·린트·빌드 통과.
  분류·제외·복원 후 새 Twin의 Snapshot·진단·부분 기본 예상 반영과 과거 버전 보존을 확인했다.
- **Seed1.1.0 인수는 미완료**다. 최신 Develop `6dd16f22`에도 1.0.0만 있다.
  사용자 승인에 따라 이 제한을 명시하고 구현·검증 문서를 발행한다.
  공개 비동기 Worker 전체 E2E·Engine/AI 소비는 미검증이며 자동 실행·Jira Done·MR 변경은 하지 않는다.
- 근거: [450 검증 기록](verification/2026-09-17-transaction-public-integration-450.md),
  [Spec](specs/2026-09-17-transaction-public-integration-450.md).

## 2026-09-17 · 449 TX 계약 확정 및 인수 범위

- 사용자(박재명)의 명시적 결정으로 TX-02~05를 READY로 전환했다. 별도 담당자들의 개별 승인 회신을 확인했다는 뜻은 아니다. 근거와 제한은 [업무 분담](API_WORK_ASSIGNMENT.md#5-남은-검토) 및 [TX 계약](api-spec/endpoints/tx.md)에 기록했다.
- TX-01 twinVersion은 **요청 사업장·매장 범위에서 거래가 마지막으로 포함된 버전**이다. 포함 이력이 없으면 키를 유지한 null이며 목록은 200이다. 현재 분류 변경·분석 제외의 반영 완료 표시는 아니다. OI-062 의미 미결은 해소했다.
- TX-01 전체는 REVIEW를 유지한다. TX-02~05 공개 경로·FE 연동은 승인 계약을 기준으로 450에서 구현한다. 이번 문서 변경으로 제품 구현·실연동·분석 반영 검증이 완료된 것은 아니다.
- 거래처 없음 THIS_ONLY, scopeToken 범위 변경 409·무변경, V1 규칙 USER_INPUT + revertible=false를 유지한다. 정규화·Seed 1.1.0은 별도 담당 작업이다.
- ERD·Schema·Migration·Event 및 동결된 426 Spec은 변경하지 않았다. 실제 분석 반영은 450에서 Snapshot과 분석 소비 결과를 별도로 검증한다.

## 2026-09-17 · S15P21A308-359 / FE-018-2 Develop 충돌 해결

사용자 승인으로 작업 `9ee0d77a`에 Develop `c6131bf0`을 로컬 `--no-commit` 병합했다.
상태 문서 양쪽 이력, BE-020의 실제 분석/완료 이동/준비 조건과 359의 가게 추가 연결을 보존했다.
단순 병합으로 사라지던 실제 화면의 AI-15 한 줄 요약은 Twin 관측 수치와 함께 원래 위치에 유지한다.
AI 확정 월과 Twin 분석 기간은 별도로 표시하고 실제 차트를 예시로 안내하지 않는다.

교차 검토에서 333의 사업장 전체 목록/계정별 캐시와 새 소비자의 첫 페이지/이전 키 불일치를
보완했다. 기존 333 공통 코드를 재사용하고 Twin·AI·업로드·반복 후보·잔액 저장을 같은 기준에 맞췄다.
첫 통합 검증: 프런트 전체 **62파일·735건**, 타입 검사·린트·빌드 통과.
수정 전 전체 730건 및 집중 48건은 최종 수에 합산하지 않는다. 독립 리뷰의 P1/P2를 모두 보완했다.
마지막 원격 확인에서 Develop에 445 / AI-002-1의 CARD-10이 추가되어 `586b99c2`까지
359의 미완료 로컬 병합을 갱신했다. CARD-01의 실제 목록과 CARD-10 추천 패널·확인한 효과 초안을
함께 보존했다. 확인된 매장/Twin 문맥이 없으면 요청하지 않으며 예시 초안을 실제 카드에 넣지 않는다.
추가 통합 후 최종 검증은 **65파일·774건**, 타입 검사·린트·빌드 통과다. 카드 집중 90건과
이전 전체 735건은 합산하지 않는다. 333과의 순차 병합 사전 검사도 추가 텍스트 충돌 없이 통과했다.
기존 lint 2건·테스트 act/scrollTo·번들 크기 경고는 남아 있다. 고정 아키텍처는 수정하지 않았다.
실제 HTTP/브라우저 E2E·원격 CI는 이번에 재실행하지 않았다. 커밋·푸시·MR 병합은 하지 않는다.
상세는 [359 검증 기록](reviews/2026-09-16-frontend-public-api-integration-verification.md)의 충돌 해결 절을 따른다.

## 2026-09-17 · S15P21A308-359 / FE-018-2 커밋·푸시 준비와 Jira 완료 조건 확인

사용자가 전날 공개 API 화면 연결과 검증 문서의 커밋·푸시를 요청했다. 새 fetch에서도
`origin/Develop=f31c61ad`로 기준과 같아 병합/리베이스 없이 작업 브랜치를 발행한다.
이번에 프런트 **688건/61파일**, 타입 검사·린트·빌드·diff 검사를 다시 통과했다.
실제 HTTP/브라우저 검증은 아래 9월 16일 실행 결과이며 이번에 재실행했다고 집계하지 않는다.

Jira를 다시 조회했다. 302 / FE-012는 이미 Done이다. 393 / FE-024-1은 이번 질의·세션 범위의
병합 후 완료 후보이나 현재 작업은 아직 미병합이다. 359 전체 UX 인수, 394·310의 출처 이동/외부·계획
범위, 303 실제 결과 전체 연결, 437의 DS·나머지 설정은 잔여 조건이 있다.
`JIRA_GIT_CONVENTION.md`의 Done은 MR 병합과 인수조건 확인 후이므로 현재 신규 Done 전환은 하지 않는다.
MR 생성·병합은 이번 요청에 포함되지 않으며, 관련 키를 MR 본문에 나열해 자동 완료시키지 않는다.

## 2026-09-16 23:55 KST · S15P21A308-359 / FE-018-2 기존 화면 공개 API 연결

Develop `f31c61ad` 기반 별도 359 로컬 브랜치에서 기존 화면의 미연결 공개 API를 연결했다.
FE-024(310·393·394) AI-14→11 질문, 진단 AI-15, FE-014(303)의 실제 결과 ID 설명 AI-06,
FE-012(302)의 CARD-01 목록, FE-022-1(437)의 BIZ-03 최소 유지 잔액 변경·가게 추가·로그아웃이다.
원본 구획과 배치를 유지하고, 세부 진단 수치는 접힌 근거에 둔다. 실제 결과에 샘플 금융값을 섞지 않는다.
재조회 실패 후 이전 성공 설명이 남는 문제도 회귀 테스트로 수정했다.

직접 검증: 프런트 **688건/61파일**, 타입 검사·린트·빌드 통과. 린트의 기존 경고 2개와 큰 번들 안내는 남아 있다.
격리 Docker DB와 실제 서버 4개에서 로그인·BIZ 변경·카탈로그 조회를 확인했고, 브라우저에서도 잔액 저장과
실제 카드 26개·질문/진단·결과 없음 상태를 확인했다. AI-11/15는 공급자 없는 환경의 실제 UNAVAILABLE,
AI-06은 실제 404 경로를 확인했으며 LLM VERIFIED·저장된 결과의 200 통합 완료는 아니다.

SCN/SIM/RES/TWIN/DASH 공개 경로, CARD-09의 확정 연월·효과 입력, 챗봇 외부 출처/계획 버전 검증이
선행 공백이다. 333 미병합 구현을 임의 합치지 않았다. 기존 루트 418과 ai.zip을 보존했으며
커밋·푸시·MR·Jira 변경은 하지 않았다. 상세는 [Spec](specs/2026-09-16-frontend-public-api-integration.md),
[직접 검증 및 미연결 목록](reviews/2026-09-16-frontend-public-api-integration-verification.md)을 따른다.
## 2026-09-17 · CARD-10 후속 구현

2026-09-16 중간 인계보다 이 절이 우선한다. 사용자의 “추천하는 방향으로 진행” 지시에 따라
기존 사용자 헤더·범위 검증으로 FIN-I01 동기 소비를 구현했다. 별도 Financial 담당자 합의나
계약 READY 전환이 완료됐다는 의미는 아니다.

- `RestRecommendationTwinClient`가 FIN-I01을 **요청당 한 번** 호출한다. Gateway가 검증한
  사용자·사업장·매장을 전달하고 응답의 범위·버전·시각을 확인한다. 다른 범위/404는 404,
  409 준비 미완료는 `UNAVAILABLE` + `context:null`, 통신·응답 형식 실패는 503이다.
- DTO는 금액·자유 텍스트를 받지 않는다. 반복 입출금과 미대사 POS/정산 파일 유입에서
  고정된 관찰 라벨만 추린다. Gateway 대기는 Financial + AI 순차 호출을 감안해 30초다.
- **제공자 구현과 문서의 기존 차이:** FIN-I01 문서는 공개 문자열 ID를 적지만 실제
  `TwinSnapshotController`·`TwinSnapshotResponse`는 내부 숫자 ID를 사용한다. 현재 소비자는
  제공자와 기존 `RestTwinSnapshotClient`에 맞춰 내부 ID를 전달·대조한다. 공개 응답에는
  이를 노출하지 않는다. 제공자 계약 정리는 별도다.
- `SimPick` 카드 이름을 누르면 정성 추천 패널이 열린다. 이유·출처·한계 표시, 빈 값/기간
  폼, 명시적 확인 후 로컬 초안 반영, 문맥 변경/언마운트 시 취소·늦은 응답 폐기를 연결했다.
  기존 카드 상세의 고정 예측 숫자·출처 문구를 이 패널로 대체했다. 배치 화면의 별도
  프로토타입 예시는 이번 범위에 포함하지 않는다.
- 사용자 편집으로 확인한 직접 효과의 **뜻만** 요청한다. 초기 예시 금액은 확인으로
  취급하지 않는다. 추천 클릭만으로 확정하지 않으며 서버 저장 호출은 하지 않는다.
- **제품 전체 연결은 아직 남음:** 앱 셸의 `usePreviewDraft`는 `preview` 범위이고 실제
  매장 선택·Twin 문맥을 제공하지 않는다. `SimPick.recommendationContext`에 확인된
  `{businessId, storeId, twinVersion}`을 주입하면 실제 어댑터를 사용한다. 없으면 요청 없이
  비가용 안내를 낸다. CARD-02/03 저장·Simulation 입력으로의 효과 초안 변환도 별도다.
  따라서 화면/서버 구현을 실서비스 E2E 완료로 읽으면 안 된다.

### 이번 검증

- 번들 Python **3.12.14** + 프로젝트 로컬 uv **0.12.6** + `uv sync --frozen` 사용.
  시스템 Python/PATH는 변경하지 않았다. AI Service **184 passed**.
- FIN-I01 HTTP 경계·서비스·기존 추천 테스트 통과. 백엔드 전체 회귀 결과는 후속 검증 기록 참조.
- 프론트 전체 **674건 통과** 및 프로덕션 빌드 성공 후, 직접 효과/초안 보존 테스트를 추가했다.
- Browser에서 매장 문맥 없는 카드 상세의 비가용 안내와 직접 금액 입력 경로를 확인했다.
- 커밋·푸시·원격 CI·실 Financial/LLM을 사용하는 E2E는 수행하지 않았다.

## 2026-09-16 · S15P21A308-445 / CARD-10 정성 추천 — 중간 인계 (WIP)

브랜치 `스토리/ai-002-1-card-10-카드-나비효과-정성-추천-구현-S15P21A308-445`.
구현 커밋 `bbab39af` 는 **푸시 완료**이고, Develop `f31c61ad` 를 병합했다(`9b8247dd`).
Spec 은 `docs/specs/2026-09-16-card-effect-recommendations.md`.

### 완료한 범위

> [!IMPORTANT]
> **2026-09-17 갱신 — 아래 두 차단 요인은 해소됐다.** `TwinBasisPort` 는
> `RestRecommendationTwinClient` 로 결선됐고 `SimPick` 화면도 연결됐다.
>
> **다만 실서비스 E2E 는 아직이다.** 앱 셸의 `usePreviewDraft` 가 `preview` 범위라
> 실제 매장·Twin 문맥을 주입하지 않아, 지금 화면을 열면 요청 없이 비가용 안내가 뜬다.
> 주입 지점은 `SimPick.recommendationContext` 이고, CARD-02/03 저장·Simulation 입력
> 변환도 남아 있다. 아래 "완료" 는 <b>각 계층의 코드와 검증이 끝났다</b>는 뜻이다.

| 단계 | 상태 |
|---|---|
| AI Service `AI-I05` | **완료** — 계약 문서·스키마·프롬프트·라우트·테스트 |
| Scenario `SIM-I05` | **완료** — 계약 문서·도메인 7·검증기·서비스·컨트롤러·AI 어댑터 + 조립기·가드·컨트롤러·프론트 대조 테스트 |
| Gateway 공개 라우트 | **완료** — 컨트롤러·REST 클라이언트·오류 변환·테스트 22건 |
| 프론트 결선 | **로직 완료 · 화면 미착수** — `suggestions` 상태 기계·어댑터·HTTP 경계 테스트는 있고, `SimPick` 의 표시·효과 폼 연결은 남았다 |
| `endpoints/card.md` 갱신 | **완료** — `context` nullable·구현 메모 9개·검증 항목 7개 |
| **`TwinBasisPort` 구현** | **완료 (2026-09-17)** — `RestRecommendationTwinClient` 가 `FIN-I01` 을 요청당 한 번 조회한다. Financial 설정이 비면 기존 미연동 경로가 유지된다 |
| **`SimPick` 화면 연결** | **완료 (2026-09-17)** — 추천 패널·값 빈 효과 폼·명시적 확인·늦은 응답 폐기 |
| **앱 셸 문맥 주입** | **미착수 — 실서비스 E2E 차단 요인.** `SimPick.recommendationContext` 에 확인된 `{businessId, storeId, twinVersion}` 을 넣어야 실제 어댑터를 탄다 |

### 실행한 테스트 (2026-09-16 · Docker 환경에서 재실행)

- `:simulation-service:test` **전체 1628건 — 실패·오류 0**
- `:gateway-api:test` **전체 399건 — 실패·오류 0** (OpenAPI 계약 테스트 포함)
- `build/openapi.json` 추출 확인, 새 라우트가 문서에 들어갔다
- `npm run api:types:file` 로 프론트 생성 타입 갱신 — **123줄 추가만, 삭제 없음**
- 프론트 `typecheck`·`oxlint`·`vitest` — **667건 통과**, 신규 lint 경고 없음

앞선 세션의 "Docker 부재로 253건·10건 실패" 는 **해소됐다.** 남은 미검증은 아래 둘뿐이다.

- AI Service `pytest` — 이 환경에 **Python 3.12 가 없어** 못 돌렸다 (아래 환경 메모).
  이전 세션의 184 passed 가 마지막 기록이다
- 브라우저 E2E·원격 CI

### 설계상 굳힌 것

- **프롬프트에 숫자를 넣지 않는다.** 요청·응답 스키마 모두 수치 필드가 없다. 다만
  카드명에는 숫자가 있을 수 있어(`24시간 영업`) 그 한 가지 통과를 전체 보장으로 읽지 않는다
- **검증 대상은 `title`·`reason`·추천별 `limitations`·전체 `limitations` 전부**다.
  숫자 필드가 없다는 사실이 자유 텍스트의 안전을 보장하지 않는다
- **`AI-I05` 의 `422`(빈 추천·미지원 유형)를 밖으로 올리지 않는다.** `200 UNAVAILABLE` 로
  바꾼다. 공개 계약의 `422` 는 `useExternalContext` 전용이다
- **미지원 `effectType` 은 생략하지 않고 응답 전체를 폐기한다.** `CARD-09` 와 달리
  이쪽 출력은 사용자가 고르면 효과 폼으로 이어져, 유형이 없으면 열 폼이 없다
- **출처는 서버가 조립한다.** AI 는 허용 키를 고르기만 하고 `referenceId`·`label`·`asOf`
  는 서버가 채운다. `STORE_TWIN:*` 은 **실제로 전달한 관찰 사실마다** 키를 만든다
- **Twin 미연동이면 AI 를 부르지 않는다.** `UNAVAILABLE` + `context: null` 이다.
  현재 시각이나 요청에서 온 `twinVersion` 을 근거 시점으로 채우지 않는다

### 남은 작업 (2026-09-16 갱신 — 1·2·4 완료, 3은 로직만)

1. ~~Scenario 잔여 테스트~~ — **완료.** 가드 26 · 조립기 30 · 컨트롤러 16 · 프론트 대조 4
2. ~~Gateway 공개 라우트~~ — **완료.** `422 EXTERNAL_CONTEXT_CONSENT_REQUIRED` 를
   Gateway `ErrorCode` 에 새로 더했다 (`CARD-09` 에 없던 갈래)
3. 프론트 — **로직 완료, 화면 남음.** `features/card-library/recommendation.ts` 가
   늦은 응답 폐기와 값 빈 효과 폼 초안을 갖고, `recommenderApi.test.ts` 가 어댑터 HTTP
   경계를 덮는다. **`SimPick` 의 `suggestions` 표시와 효과 폼 연결이 남았다** — 이 slice 는
   규약상 마크업을 갖지 않으므로 화면 담당이 정한다
4. ~~`endpoints/card.md` 갱신~~ — **완료**
5. ~~전체 회귀~~ — **완료** (Docker 환경, 위 테스트 절)
6. ~~`TwinBasisPort` 구현~~ — **완료 (2026-09-17).** 사용자 지시로 기존 사용자 헤더·범위
   검증을 그대로 쓰는 방향을 택했다. Financial 담당자 합의나 계약 `READY` 전환을 이것으로
   선언하지는 않는다
7. **앱 셸 문맥 주입과 CARD-02/03 저장 변환 — 실서비스 E2E 차단 요인.** 위 경고 참고

#### 2026-09-16 리뷰에서 고친 것 — 4건 지적 + 같은 부류 1건

전부 사실이었다. 넷 중 셋이 **`Set.of`/`List.of` 의 `contains(null)` 이 NPE** 라는 한
뿌리에서 나왔다.

- **미연결 응답 전에 입력 검증** — `twinBasis == null` 조기 반환이 검증보다 앞에 있어,
  포트가 없는 **현재 모든 요청**에서 계약의 `400`·`422` 가 죽어 있었다. 주석은
  "형식은 Twin 조회 전에 본다" 였지만 도달하지 않았다
- **`direction` 누락이 NPE** — `needsRateBasis` 를 고치며 같은 파일의 형제를 놓쳤다
- **프론트가 `sourceRefs` 를 버렸다** — 타입에 선언조차 없어 변환에서 유실됐다.
  화면이 매장 근거와 일반 가설을 구분할 수 없게 된다 (`BR-042`)
- **네트워크 장애가 비가용으로 변환되지 않았다** — `shared/api/client.ts` 의 `send` 가
  `fetch` 를 그대로 반환해 연결 실패의 `TypeError` 가 `ApiError` 로 감싸이지 않는다.
  기존 `createCard10Classifier` 에도 같은 구멍이 있어 함께 맞췄다
- **(추가로 찾음) `sourceKey` 누락이 `500` 이었다** — `allowedSourceKeys().contains(null)`
  도 NPE 이고 이 판정은 `narrate` 의 try 밖이라, AI 가 출처를 빠뜨리면 화면이 막혔다
  (`FR-AI-013` 위반). 폐기 대상이지 내부 오류가 아니다

#### 그 전에 고친 것 · 새로 안 것

- **`needsRateBasis(null)` 이 `NullPointerException` 이었다.** `Set.of` 는 `contains(null)`
  에서 던진다. `supports` 는 null-safe 한데 이쪽만 아니어서 규약이 갈라져 있었다. 현재
  호출자는 도달하지 않지만 공개 정적 메서드라 맞췄다
- **프론트 어댑터가 서버가 내지 않는 필드를 읽고 있었다.** `createCard10Classifier` 가
  읽는 `classification` 은 미승인·미구현이라 그 경로는 항상 로컬 규칙으로 떨어진다.
  설계된 폴백이라 깨지지는 않지만, 실제 산출물인 `suggestions` 는 결선돼 있지 않았다
- **`suggestions` 는 `classification` 승인과 무관하게 쓸 수 있다** — 계약이 이미 승인한
  필드다. `createCard10Recommender` 를 주입하면 된다
- **프론트 전체 테스트가 1·2회차에 1건 실패했다** (`auth/social-callback-flow`).
  3회차에 통과했고 단독 실행과 변경 전 베이스라인도 통과한다. `vitest.config.ts` 주석이
  같은 부류를 기록해 뒀다 — `S15P21A308-419`, 병렬 부하 타임아웃. **테스트 파일이
  56→57 로 늘어 그 부하를 키운 것이 방아쇠로 보인다.** 로직 충돌은 아니지만 빈도를
  높인 것은 사실이라 auth 테스트의 격리·대기 조건을 따로 볼 필요가 있다

### 선행 대기

- **`FIN-I01` 소비 범위** (Financial 담당). 물을 것은 하나다 — "CARD-10 동기 요청에서도
  기존 `FIN-I01` 을 동일한 사용자 헤더·범위 검증으로 조회해도 되는가." 합의 전에는
  `TwinBasisPort` 를 인터페이스로 두고 결선하지 않는다. **미연동 응답이 나온다는 사실은
  구현 완료가 아니다**

  *2026-09-16 병합 후 갱신* — `BE-006`(S15P21A308-238)이 `internal/financial.md` 에
  헤더 규약을 명시했다. *"사용자 실행 Job은 인증된 요청자를 접수 시 `requested_by_user_id`
  에 고정하고 worker의 FIN-I01 호출까지 `X-User-Id` 로 전달한다"* 이고, 미확정으로 남은
  것은 **시스템 실행 권한 계약**이다. CARD-10 은 인증된 사용자 맥락이 있는 동기 요청이라
  그 미확정 항목에 해당하지 않는다. 다만 문구가 **Job 기준으로 쓰여 있어** 동기 요청을
  문자 그대로 포함하지는 않는다. 질문은 *"동기 요청도 같은 헤더 규약으로 보면 되는가"*
  한 줄로 좁혀졌다 — 확인 전까지 결선하지 않는 원칙은 유지한다.
- `CARD-10` 상태 `READY` 전환 — 박상은·최태선 합의 시점까지 보류
- `429` 공통 요청 제한 — `CARD-09` 와 같은 미구현 항목. 이번 완료 조건이 아니다

### 환경 메모

**Python venv 가 없다**(추적 대상이 아니다). 이전에는 292 worktree 의 인터프리터를 빌려
445 소스로 실행했는데, **292 worktree 는 이제 없다.**

*2026-09-16 확인* — 이어받은 환경에 **Python 3.12 자체가 없다.** `pyproject.toml` 이
`requires-python = ">=3.12,<3.13"` 인데 PATH 의 파이썬은 3.11.9(Windows Store shim)이고
`uv` 도 `py` 런처도 없다. `uv.lock` 이 있으므로 `uv` 를 설치해 `uv sync` 하는 것이
이전 세션과 같은 의존성을 재현하는 경로다. **AI Service 의 pytest 184 건은 이걸 풀기
전에는 돌릴 수 없다.** Java 쪽(Java 21, 루트 `gradlew`)은 영향 없이 바로 된다.

*2026-09-16 추가* — **Docker 는 이제 된다.** `docker` CLI 는 PATH 에 없지만 Docker Desktop
이 떠 있어 `\.\pipe\docker_engine` 로 Testcontainers 가 붙는다. Gradle 통합·마이그레이션
테스트를 그대로 돌릴 수 있다.
## 2026-09-16 · BE-020 후속 최초 분석·부분 기본 예상 공개 연결 — 회귀·최종 수정 재검토 통과

이 절은 아래 최초 내부 구현 기록의 후속 상태다. 같은 #259 브랜치·MR !148에서 수동 분석을
영속 `TWIN_BUILD` Job으로 접수하고, 동결된 Twin·진단·부분 기본 예상을 공개 Gateway로 제공한다.
기존 분석/보고서/진단 화면의 실제 공개 API adapter와 최초 분석 복원·재시도를 연결했다.
서버 3,701건, 최종 프런트 679건, 세 서비스 bootJar·프런트 타입 검사/빌드가 통과했다.
전체 브랜치 리뷰의 상세 화면 예시 노출 1건을 보완하고 재검토를 통과했다.
구현 `567b434d`를 기존 MR !148 브랜치에 푸시하고 원격 SHA를 확인했다.
발행 근거는 검증 기록에 남겼으며, 배포·인증된 전체 E2E 완료를 선언하지 않는다.

사용자 승인으로 Develop `f31c61ad`를 통합한 커밋은 `8c949228`이다. Develop의 부채 V15·V16은
보존하고 미병합 기본 예상/수동 Job migration만 **V17·V18**로 이동했다. 같은 버전에 부채와 기본
예상을 원자 저장하며 멱등 재처리·과거 조회는 현재 원본 변경에 영향을 받지 않는다.
통합 집중 검증 Financial **231건, 실패·오류·생략 0**은 위 전체 실행과 합산하지 않는다.

분석 Job 성공과 현금 예측 준비 완료는 다르다. 현재 공개 결과는 `INCOMPLETE`이고
`simulationReady=false`다. 미확인 비용·현금·위험·최소 유지 잔액은 null이며, 매출 전망을 입금으로
표시하거나 기본 예상을 ACTIVE 계획으로 대체하지 않는다. 자동 Twin 갱신과 자동 재평가는 계속
기본 비활성이다. 과거 작업 브랜치 V15·V16이 적용된 DB는 별도 이력·데이터 보존 전환 계획이 필요하다.
월별 거래 상세는 아직 미연결이다. 실제 진단의 상세 버튼과 직접 상세 주소가 예시 거래를
보여주지 않도록 차단하고 원래 구획에서 미제공 상태를 안내한다(FR-TWIN-022 후속).

승인 범위는 기존 브랜치의 검증·커밋·푸시까지다. MR 병합·배포·Jira 상태 변경은 하지 않는다.
구체적인 완료 범위와 최신 결과는 [공개 연결 계약](api-spec/twin-public-partial.md),
[후속 검증 기록](reviews/2026-09-16-twin-public-partial-verification.md)을 따른다.

## 2026-09-16 17:20 KST · S15P21A308-333 / BE-002-3 Develop 충돌 해결

333 발행 후 Develop에 추가된 4개 커밋을 `109caff8` 기준으로 로컬 병합했다.
충돌은 `frontend/src/shared/api/schema.d.ts` 한 파일이며, 매장 API와 AI 공개 계약의
생성 타입 추가 위치가 겹친 것이 원인이다. 병합된 Gateway에서 OpenAPI를 추출해 재생성했고,
Develop 대비 매장 타입 221줄 추가·삭제 0으로 기존 AI 계약 보존을 확인했다.
자동 병합된 Gateway 공통 오류 코드와 ERD에도 양쪽 기능의 항목이 모두 남아 있다.

이번 재검증: Gateway 전체 **386건**, Financial 매장 HTTP **30건**, 프론트 전체 **652건** 통과.
두 서비스 bootJar, 프론트 타입 검사·린트·빌드와 diff 검사도 통과했다. 기존 경고는 남아 있다.
이전 Auth 전체·Financial 전체·실제 3서비스 HTTP 결과는 아래 구현 당시 기록이며 이번에 재실행하지 않았다.
333 후속 충돌 해결·검증 문서를 기존 브랜치에 반영하며 원격 MR 병합·배포·Jira 직접 변경은 하지 않는다.

### 2026-09-17 09:47 KST · c6131bf0 추가 로컬 병합 검증

사용자 승인으로 333 HEAD `ef8a5ef9`에 Develop `c6131bf0`를 로컬 병합했다. FIN-I20과
FIN-I21~27, 매장 등록과 Twin 공개 연결을 함께 보존했고 문서 3곳·생성 타입 1곳의 충돌을 해결했다.
ERD 직접 집계는 81개 테이블이며 양쪽 현재 상태 이력의 모든 비어 있지 않은 줄과 순서를 보존했다.
병합 Gateway의 표준 OpenAPI에서 재생성한 타입은 Develop 대비 매장 계약 221줄 추가·삭제 0이다.

이번 최종 검증: Gateway **409건**, Financial 매장 HTTP **30건**, 프론트 **58파일·695건** 통과.
실패·오류·생략 0이며 두 서비스 bootJar·표준 OpenApiSpecTest·타입 검사·린트·빌드도 통과했다.
복구 전 Docker 소켓 오류로 실패한 첫 실행은 별도 이력으로 남기고 통과 수와 합산하지 않는다.
추가 리뷰에서 두 번째 페이지 사업장 선택 후 Twin 문맥이 누락되는 호환성 문제를 실패 테스트로
재현하고 `useTwinScope`가 기존 전체 목록 조회를 사용하도록 보완했다. 관련 집중 82건도 통과했으며
전체 프론트 695건에 포함된다. 화면 배치·공개 계약·매장 권한 정책은 유지한다.

이전 Auth/Financial 전체·실제 3서비스 HTTP를 이번 결과로 재사용하지 않으며 브라우저 전체 E2E·
원격 CI·공유 배포는 미실행이다. 상세는 [333 검증 기록](reviews/2026-09-16-store-onboarding-be002-3-verification.md)의
2026-09-17 절을 따른다. 로컬 병합 준비 상태이며 이번 요청에서 커밋·푸시·MR·Jira 변경은 하지 않았다.

## 2026-09-16 16:55 KST · S15P21A308-333 / BE-002-3 매장 등록·조회 후속

Develop `f47735fd` 기반 `feature/be-store-onboarding-S15P21A308-333`에서
STORE-01·02의 Auth 저장, Financial 실제 연결·Twin 조회(FIN-I20), Gateway 공개 응답 합성과
기존 사업장 온보딩 연결을 구현했다. FR-AUTH-004·005·006, FR-TWIN-016, BR-033 범위다.
기존 333의 Done 사업장 권한 구현과 Jira 상태는 유지한다.

사용자 승인대로 매장 업종·최소 잔액을 저장하고, 상속 중인 항목만 이후 BIZ-03 변경을 따른다.
과거 Twin은 수정하지 않는다. Auth V5는 기존 V1~V4를 보존하며 매장 설정·상속 표시·멱등 기록을 추가한다.
Gateway는 실제 Financial 응답을 합성하고 장애를 빈 데이터 성공으로 바꾸지 않는다.
프론트는 실제 매장 등록까지 성공해야 이동하며, 사업장만 생성된 부분 실패는 같은 키로 복구한다.

이번 직접 검증: Auth **409건**, Financial **1,635건**, Gateway **381건**, 실패·오류·생략 0.
세 bootJar 및 OpenAPI 추출도 통과했다. 별도 Docker PostgreSQL·Redis와 세 실제 JAR를 실행해
Gateway JWT→AUTH-I01→매장 생성/조회→Financial POS 연결 수, 멱등 재시도·타인 404·상속 변경을
실제 HTTP로 확인했다. 외부 본인인증/POS 연동은 로컬 fixture와 구분하며 검증용 실행 환경은 정리했다.
프론트의 계정 전환·다음 목록 페이지·다른 탭 선등록 리뷰 보완 후 전체 **57파일·652건**이 통과했다.
타입 검사·린트·빌드도 성공했으며 기존 lint 2건·번들 크기 경고는 남아 있다.
백엔드와 프론트의 전체 회귀는 중복 실행을 제외하고 **3,077건**이다.

고정 아키텍처·최종 프로토타입 배치·기존 Event 계약은 유지했다. PREPARING 매장은 기존 권한 정책상
데이터 연결로 이동하지 않고 안내한다. STORE-03~05 및 매장 상태 전환은 후속 범위다.
팀 계약 READY·공유 배포·브라우저 전체 E2E는 별도이며 커밋·푸시·MR·Jira 변경은 수행하지 않았다.
루트 418 및 병렬 259 작업 폴더와 `docs/api-spec/endpoints/ai.zip`은 수정하지 않았다.
상세는 [Spec](specs/2026-09-16-store-onboarding-be002-3.md),
[검증 기록](reviews/2026-09-16-store-onboarding-be002-3-verification.md)을 따른다.

이후 사용자가 구현·검증 문서의 커밋·푸시를 요청했다. 발행 전 새로 fetch한 Develop은
`f47735fd`로 작업 기준과 같아 추가 병합이 필요하지 않다. 검증 이후 코드 변경 없이
333 작업 브랜치와 관련 문서를 함께 발행한다. MR 생성·병합·배포·Jira 직접 변경은 포함하지 않는다.

## 2026-09-16 · S15P21A308-259 / BE-020 기본 예상 통합 — 내부 구현 검증·리뷰 통과

전용 `feature/be-baseline-forecast-S15P21A308-259`에서 Financial의 버전별 입력/12개월 예상/
진단 수치를 동결 저장하고 FIN-I01로 전달하도록 구현했다. 사용자 승인으로 작업 보존 `52d4df6f`,
BE-019 통합 `e15e0515`, 추가 Develop `f47735fd` 통합 `71ee3bb7`을 최초 인계 시점에 로컬에 만들었다.
BE-019 V14·`source_type`·멱등 키·재시도·트랜잭션은 보존하고 BE-020 migration은 V15로 분리했다.
기본 예상 저장 실패는 같은 트랜잭션의 버전·진단·입력 기록·Outbox도 롤백한다.

Simulation은 한 번 받은 동일 Snapshot의 남은 현금만 월별 엔진에 전달하고, 매출·운영비 분모를
일반 실행/미리보기/운영 유형/최적화/후보 저장에 연결했다. 당월 실제 중복 합산과 월말 합계를 일별
위험 계산에 사용하는 것을 금지한다. Financial refresh는 계속 false이며, 자동 재평가 Listener도 별도
`AUTOMATIC_REEVALUATION_ENABLED=false` 기본값으로 차단한다. 일반 Job 수신은 유지한다.

커밋·푸시 승인 후 재실행에서도 Financial **1,661건** + Simulation **1,572건**, 총 **3,233건**이
실패·오류·생략 없이 통과했다. 두 bootJar도 통과했고 14개 task를 캐시 재사용 없이 실행했다
(16:35 KST, 9분 15초). 이전 16:06 실행 결과와 합산하지 않는다.
각 작업과 전체 통합의 독립 리뷰는 승인됐다. 오래된 FIN-I01 설명 한 곳도 수정·재검토했으며,
남은 지적은 Financial 코드 가독성 개선 Minor다. 실제 DB 검증은 포함하나
공개 브라우저/Kafka 전체 E2E는 미실행이다. 후속 요청으로 새 소비 연결·관련 검증 문서를 포함한
#259 커밋·푸시가 승인됐다. 발행 전 재확인은 아래 검증 기록을 따른다.
MR 생성/병합·배포·Jira 수동 상태 변경은 수행 범위에 포함하지 않는다.

완료 경계: 현재 실제 원천은 모든 비용·대출/세금·지급 일정·수집 완전성을 입증하지 못하므로
매출 부분 예상은 제공하되 현금 예상은 INCOMPLETE다. 완전한 fixture의 계산 성공은 실제 사업장
시뮬레이션 준비 완료가 아니다. 공개 Twin Gateway/TWIN-05 위험·Auth 설정 조립 및 최초 분석 응답이
없어 프런트 샘플은 바꾸지 않았다. #259 전체 Done, 실데이터 E2E 또는 공개 화면 완료로 표시하지 않는다.
상세는 [승인 설계](specs/2026-09-16-baseline-forecast-be020.md),
[검증 기록](reviews/2026-09-16-baseline-forecast-verification.md)을 따른다.

## 2026-09-16 14:27 KST · S15P21A308-267 / BE-019 Twin 버전·Snapshot 관리

Develop `aaf60572` 기반 `feature/be-twin-version-snapshot-S15P21A308-267`에서 BE-018을 확장했다.
입력 변경 시 새 버전, 동일 생성 키 재처리의 당시 응답, 동시 채번, 과거 출처·계좌 잔액 근거 보존,
버전과 매장 Outbox의 원자 저장을 구현했다. 공용 Twin 이력은 보존하고 실제 매장 Twin만 이벤트를
발행한다. Simulation은 다른 매장의 버전으로 ACTIVE 계획을 재평가하지 않는다.
기존 V1~V13은 유지하며 새 Financial V14를 추가했다. FR-TWIN-003·004 및 관련 문서를 함께 정리했다.

사용자 결정에 따라 **자동 Twin 갱신은 api/batch 모두 기본 비활성**이다. 자동 재평가 Job의
`requestedByUserId`가 없어 실제 FIN-I01이 거절되는 선행 문제가 남아 있다. 시스템 실행 인증 계약과
실제 통합 검증 후 batch에서 활성화한다. 명시적 내부 생성은 기존 Outbox 발행 경로를 사용한다.
공개 Twin Gateway route·TWIN_BUILD 접수/공개 응답 조립은 없고 계약도 REVIEW여서 프론트 연결은 미완료다.
고정 아키텍처·최종 프로토타입·UI는 변경하지 않았다.

이번 직접 검증: Docker 기반 Financial **1,605건**, 관련 Simulation **18건**, 실패·오류·생략 0.
두 bootJar도 통과했다. 캐시 없이 14개 task를 모두 실행했고 5분 54초가 걸렸다. 내부 HTTP·멱등·
동시성·V13→V14 보존·프로파일 기본 비활성을 포함한다. 실제 Kafka→계산 전체 E2E와 원격 CI는 미검증이다.
루트 418 및 별도 241의 기존 작업·`ai.zip`을 보존했으며 커밋·푸시·MR·배포·Jira 상태 변경은 하지 않았다.
상세는 [Spec](specs/2026-09-16-twin-version-management-be019.md)과
[검증 기록](reviews/2026-09-16-twin-version-management-be019-verification.md)을 따른다.

이후 사용자가 BE-019 구현·검증 문서의 커밋·푸시를 요청했다. 발행 전 fetch한 Develop
`e349e4cd`는 기준보다 AI Gateway 관련 2커밋 앞서 있고 이번 변경 경로와 겹치지 않는다.
임의 병합하지 않고 검증된 작업 브랜치를 발행한다. 자동 갱신 기본 비활성 값을 `.env.example`에도
기록했으며 컨테이너 자동 주입·활성화·배포는 하지 않는다. MR 생성·병합은 발행 범위에 포함하지 않는다.

## 2026-09-16 13:19 KST · S15P21A308-300 공개 카드 API 리뷰 수정·Develop 통합

MR 소스 `a6bedc77` 기준으로 CARD-01 중첩 공개 Schema·직접 효과·기간 범위, 잘못된 효과 입력의
400 처리, Gateway OpenAPI/프런트 생성 타입, 큰 페이지 오버플로우를 보완했다. 미합의 카탈로그 의미와
계약 `REVIEW`, 미완성 카드 허용 규칙은 유지했다. CARD-06 자동 배치 없는 응답의 선택 `optimizationId`도
생성 타입과 맞췄다. CARD-05·프런트 화면 실연동을 새로 구현한 것은 아니다.

사용자 승인으로 Develop `e070616f`를 통합했다. V20·V21 마이그레이션 검증을 모두 보존했고,
Develop 사용자 문맥 테스트의 신규 생성자 인자 누락은 테스트에서만 수정했다(통합 커밋 `c6974ef`).
관련 서버 전체 **1,630건**(Gateway 336 / Simulation 1,294), 프런트 **637건**, 두 bootJar와
타입 검사·프런트 빌드가 통과했다. 서버 테스트는 캐시 재사용이 아닌 새 실행이며 Docker 통합 테스트를 포함한다.
최종 수정 후 Gateway 전체·OpenAPI 추출·타입 생성·타입 검사·프런트 빌드를 다시 수행했다.

검증 문서를 포함해 기존 작업 원격 브랜치에 커밋·푸시하는 범위다. 원격 MR 병합·배포·Jira 상태 변경은
하지 않는다. 브라우저 E2E와 원격 CI는 미실행이다. 상세는
[공개 카드 API 리뷰 보완 검증](reviews/2026-09-16-card-public-api-review-fixes.md)을 따른다.

## 2026-09-16 12:16 KST · S15P21A308-258 / MR !134 Develop 충돌 해결·DB 재검증

사용자 요청으로 작업 HEAD `dbf9aef`에 Develop `9e43e48`을 로컬 `--no-commit` 병합했다.
Develop에 BE-015가 합류하면서 이 문서와 `RecurringPatternStorageMigrationTest`가 충돌했다.
문서는 양쪽 기록의 모든 줄을 순서대로 보존했고, 테스트는 BE-018의 실제 pending migration 전체 적용
검증을 유지했다. V11·V12·V13 SQL, 기존 값·체크섬·테이블 수·V13 과거 데이터 보존 검사는 그대로다.
BE-015 운영 코드는 Develop과, BE-018 Twin 및 Simulation/Gateway 변경은 병합 전 HEAD와 동일하다.

병합본 Financial 전체 **1,576건(245 suites), 실패·오류·생략 0**과 bootJar를 캐시 없이 다시 실행해
통과했다(5분 17초, 7개 task 실제 실행). PostgreSQL/Testcontainers 마이그레이션·Twin·정산 동시성 검증을
포함한다. Simulation/Gateway 테스트·bootJar 재확인은 13개 task UP-TO-DATE로 성공했으며 기존
1,205건·310건 결과를 재사용한 것이므로 이번 신규 실행 수에 더하지 않는다.
프런트·원격 CI·공개 브라우저 E2E는 이번 충돌 해결에서 실행하지 않았다.
상세는 [BE-018 검증 기록](reviews/2026-09-16-twin-review-fixes-verification.md)의 마지막 절을 따른다.
이번 요청 범위에서는 충돌 해결과 로컬 검증만 했으며 커밋·푸시·원격 MR 병합·배포는 하지 않는다.
이후 사용자가 커밋·푸시를 승인했다. 발행 직전 fetch에서도 작업 원격 `dbf9aef`와 Develop `9e43e48`은
동일했고, 테스트·bootJar 재확인에서 Financial 7개 및 Simulation/Gateway 13개 task가 모두
UP-TO-DATE / BUILD SUCCESSFUL이었다. 검증 문서를 포함해 병합 커밋으로 발행하며 원격 MR 병합은 하지 않는다.

## 2026-09-16 11:08 KST · S15P21A308-257 / MR !133 Develop 문서 충돌 해결

사용자 요청으로 작업 HEAD `01cc5a8`에 Develop `be7976a`를 로컬 `--no-commit` 병합했다.
충돌은 이 문서의 맨 위에 각각 추가된 BE-015 검증 기록과 NFR-026 CI 검증 기록 한 곳뿐이었다.
두 기록을 모두 보존했고 양쪽 원문의 모든 줄이 기존 순서대로 남아 있음을 검증했다.
Develop의 나머지 CI/프런트 9개 파일은 원격 내용과 동일하며 백엔드·마이그레이션·고정 아키텍처는
병합 전 작업 HEAD와 같다. 미해결 index 항목·충돌 표시·diff 공백 오류는 없다.

Financial 테스트·bootJar 명령은 BUILD SUCCESSFUL / 7 task UP-TO-DATE였다.
코드 입력이 같아 기존 1,540건 결과를 재사용했으며 새 DB 전체 실행으로 보고하지 않는다.
프런트 테스트·원격 CI는 이번 충돌 해결에서 실행하지 않았다. 상세는 기존 검증 기록의 후속 절을 따른다.
충돌 해결 단계에서는 로컬 병합 준비 상태로 남겼고, 이후 사용자가 커밋·푸시를 승인했다.
발행 전 fetch에서도 작업 원격 `01cc5a8`과 Develop `be7976a`가 유지됨을 확인했다.
검증 문서를 포함해 병합 커밋으로 발행하며 원격 MR 병합·배포는 하지 않는다.

## 2026-09-16 · S15P21A308-257 / MR !133 승인 가정 동시성 리뷰 수정

스윕 조회 뒤 FIN-I09 결정이 바뀌어도 과거 승인값으로 새 정산 예정을 만들던 경계를 보완했다.
결정과 writer가 같은 POS 소스 행을 먼저 잠그고, writer가 원본/매출 소유와 승인 식별자·버전·상태·개수·값을
같은 트랜잭션에서 다시 확인한다. 바뀐 후보는 다음 순회에서 다시 판단하며 기존 예정의 취소/대사는 추가하지 않는다.
미래 카드 매출 정책·V1~V11·고정 아키텍처를 유지했다.

전용 worktree `be257-review-fix`, 수정 기준 HEAD는 `e201cea`다.
Docker 복구 후 집중 67개와 전체 테스트를 확인했고, Docker Desktop 4.91.0 / Engine 29.8.0 업데이트 후
캐시 없이 전체 **1,540개(242 suites), 실패·오류·생략 0**과 bootJar를 다시 통과했다(10:41 KST, 7분 3초).
7개 빌드 작업이 모두 실행됐으며 이전 10:16 KST 보고서는 별도 경로에 보존했다. 실행 건수는 중복 합산하지 않는다.
정산 결정/예정 생성의 실제 잠금 대기·동시성, 내부 HTTP, 마이그레이션·아키텍처 검사를 포함한다.
첫 실제 실행의 테스트 fixture 복원 누락을 finally 정리로 고쳤으며 운영 코드는 추가 변경하지 않았다.
Docker 복구 전 초기화 실패는 검증 기록에 과거 이력으로 보존했다. 공개 브라우저 E2E·공유 배포·외부 금융망 쓰기는 포함하지 않는다.
Docker 기동은 복구했지만 4.91.0 정상 재시작에서 `sailor-ingest.sock`의 `.stale` rename 1920이 재발했다.
이 재시작 문제는 미해결이며 코드 테스트 통과와 구분한다.
[수정 Spec](specs/2026-09-16-settlement-expectation-approval-race-be015.md)과
[직접 검증·환경 한계](reviews/2026-09-16-settlement-approval-race-verification.md)를 따른다.
구현·환경 검증 단계에서는 커밋·푸시하지 않았다. 이후 사용자가 두 MR의 커밋·푸시를 승인했다.
발행 전 fetch한 Develop `be7976a`는 공통 조상보다 6커밋 앞서며 CI/프런트 관련 변경이다.
이를 임의 병합하지 않는다. 같은 소스로 테스트·bootJar 명령을 재확인했고 7개 task가 UP-TO-DATE였다.
관련 검증 문서를 함께 커밋하며 원격 MR 병합·Jira 수동 변경·배포는 포함하지 않는다.

## 2026-09-15 · S15P21A308-300 / CARD-01~08 공개 API 배선 (레인 B 백엔드)

사용자가 카드 두 레인의 병렬 진행과 레인 B 의 결정 ①~⑦([Spec](specs/2026-09-15-card-public-api-and-editor-fe010.md) §결정 기록)을 확정했다.
FR-SCN-003·004·006·007·009·013·014·015·016·017·020·026, FR-SIM-021, NFR-034 범위다.
브랜치 `feature/be-card-public-api-S15P21A308-300`(worktree `.worktrees/300-be`), 구현 커밋 `e40270a`, 기준 Develop `ed61a16`.
구현 뒤 fetch 한 Develop `453428b`(290 알림·247 FE-006 등 9커밋)를 `39509e0` 로 병합했다 — 코드 충돌 없음
(`gateway/common/error/ErrorCode.java` 는 290 의 `ALERT_NOT_FOUND` 와 자동 병합).
저장 계층(BE-029~031)은 있었고 공개 HTTP 표면만 없었다 — Simulation 에 CARD-01~04 내부 Controller 를 `InternalContext` 헤더 방식으로
신설하고, Gateway 에 CARD-01~08 공개 라우트를 438(REC) 패턴으로 얹었다. `common/web/InternalRestSupport` 로 4xx 매핑·타임아웃 팩토리를
뽑아 438 클라이언트를 이관했고, 공개 효과 어휘 ↔ 저장 어휘 어댑터는 `CardEffectPayload` 한 곳이며 표는
[효과 계약](api-spec/card-effect.md) §저장 어휘 매핑이다. DB 변경은 없다.

병합 전 직접 실행한 테스트: Gateway 전체 31 suites / 258 tests, Simulation `card.*` 150 tests(Testcontainers PostgreSQL) + 신규 28 tests,
실패·오류·생략 0. 438 의 `RecurringCandidateGatewayTest` 12건은 무수정으로 통과해 이관이 동작을 바꾸지 않았음을 증명한다.
병합 후 재실행: Gateway 전체 32 suites / 324 tests, Simulation `card.*` 13 suites / 165 tests(Testcontainers), 실패·오류·생략 0 — 290 의 `ErrorCode` 2줄 추가는 카드 경로에 영향이 없다.
두 서비스를 함께 띄운 왕복·공개 HTTP·브라우저는 미검증이다(가짜 하류 서버로 경로·헤더·본문 조립만 확인).
CARD-05 와 CARD-02 `Idempotency-Key` 재사용 저장은 후속 이슈로 뺐고, 내부 5xx 코드는 Gateway 에서 `SERVICE_UNAVAILABLE` 로 합쳐진다.
`card.md` CARD 상태는 `REVIEW` 그대로다 — `READY` 는 담당자 합의 몫이다.
푸시·MR 병합·Jira 상태 변경·배포는 이번 요청 범위가 아니다.


## 2026-09-15 15:42 KST · S15P21A308-290 / BE-045 최신 병합·발행 전 검증

사용자 승인으로 알림 구현 `1b6b321`과 선행 계약 병합 `5889409`를 만들고, 추가 fetch한 Develop `037358d`까지 로컬 병합했다.
411 문서가 Develop에 실제 병합된 것을 확인했다. 문서 충돌 7개에서 게시된 411 기록과 290 구현을 함께 보존했으며 코드 충돌은 없었다.
추가 최신화의 반복 거래 프론트도 원문대로 보존했다. 고정 아키텍처·Notification V1·원래 418 작업 및 ai.zip은 유지했다.

최종 직접 검증: Notification 73개, Gateway 308개, 다른 3개 서비스의 공통 오류 78개와 두 서비스 bootJar 성공.
최신 프론트 56 files / 637 tests·타입 검사·빌드 성공, 린트 오류 0/경고 2다.
병합된 OpenAPI 생성 타입 일치, 새 Gateway의 실제 알림 GET 5개, Compose 4조합, 계약 JSON 25개·주요 링크 14개·parity 46개도 통과했다.
단계별 중복 실행이나 과거 Docker/브라우저 검증은 합산하지 않는다. 정확한 범위는 [290 검증 기록](reviews/2026-09-15-notification-be045-verification.md)을 따른다.

푸시 대상은 `feature/be-notification-alerts-S15P21A308-290`, MR 대상은 Develop이다. MR 생성·원격 병합·배포·Pipeline 성공은 포함하지 않는다.
Financial 이상 감지 원천, 관련 대상 공개 상세 경로, Push/사용자 임계값 편집, 향후 멤버십 철회/재가입 수신 자격 동기화는 남아 있다.

## 2026-09-15 15:13 KST · S15P21A308-411 / BE-045 선행 알림 계약 단독 발행

사용자 요청에 따라 승인된 A/B/C를 411 문서 브랜치에서 먼저 커밋·푸시한다.
FR-ALERT-001~011, BR-005·006·016·019·033·048, NFR-009·010·011·019·020·024에 따라
NOTI-I01~03의 6개 호출과 ALT-01~06 READY 계약, 사용자/사업장별 동의·읽음,
SAFE/RESERVE_BREACH/CASH_GAP, 실제 변경·규칙 스냅샷 및 미제공 정보 처리를 확정했다.
OQ-050·051은 계약 결정으로 해소했고 Event와 ERD의 판정 값 주석을 맞췄다.

기준은 최신 fetch한 Develop `ed61a16`이며, 기존 411 로컬 브랜치에는 독자 커밋이 없었다.
13개 문서만 별도 인덱스로 구성했다. 290 구현 코드·V2 migration·신규 테이블·프론트 및
그 구현 검증은 이 발행에서 제외하고 원래 작업 폴더의 미커밋 상태 그대로 보존한다.
411 계약 문서만 병합해도 아직 BE-045 실제 API가 배포되는 것은 아니다.

이번에는 문서 JSON 25개·공개/내부 매핑 6개·상대 파일 링크·공백·범위/보존을 검사했다.
애플리케이션 테스트·빌드·실제 HTTP를 다시 실행한 것으로 보고하지 않는다.
411은 In Progress이며 문서 MR 리뷰·병합 후 Done 판단한다. MR 생성·병합은 하지 않는다.
세부 결과와 과거 기록의 구분은 [411 검증 기록](reviews/2026-09-15-notification-internal-contract-verification.md)을 따른다.

## 2026-09-15 15:00 KST · S15P21A308-290 / BE-045 알림 API·기존 화면 연결 검증 완료

411의 승인된 A/B/C와 FR-ALERT-001~011 범위에서 사용자·사업장별 알림 설정/수신/읽음을 구현했다.
Notification V2, Kafka 재평가 이벤트의 실제 변경·적용 규칙 스냅샷, PostgreSQL 기준 중복/쿨다운과
동의 철회 차단을 공개 Gateway ALT-01~06에 연결했다. 기존 V1·고정 아키텍처는 변경하지 않았다.
기존 벨·평소와 다른 점의 두 열 카드/상세·마이페이지 설정에 실제 API를 연결했다.
로딩/빈 목록/장애/재시도·사업장 전환·읽음 동기화를 처리하고 제거한 계획/평소 버튼은 복원하지 않았다.

이번 구현 단계에서 Notification 73개, Gateway 293개 및 프론트 전체 607개를 통과했다.
이후 리뷰 보완의 집중 검사는 프론트 17개+타입 검사, Gateway 66개, Notification 권한 문맥 1개로
각각 통과했다. 서로 겹치는 실행 건수는 합산하지 않는다. 마지막 Gateway bootJar도 성공했다.
실제 공개 HTTP 14개·Redis 4개·Notification 재시작 3개·브라우저 10개를 확인했고,
최종 Gateway 새 빌드로 조회 5개를 추가 확인했다. 독립 리뷰·전체 리뷰·보완 재검토에 남은 중대한 지적은 없다.

Financial 이상 감지 상세 원천 생산, 관련 결과/시나리오/거래 상세 공개 경로, Push/사용자 임계값 편집은 별도다.
현재 Gateway 권한 캐시 정책을 유지했으며 향후 멤버십 철회/재가입에는 수신 자격 동기화가 필요하다.
공유 배포·실제 외부 금융망·Engine 전체 실행을 검증한 것으로 보고하지 않는다.
411은 계약 문서 MR 리뷰·병합 후 Done 판단하며 기존 In Progress를 유지했다. 이미 Done인 290은 변경하지 않았다.

작업은 Develop `66d14ab` 기반 `feature/be-notification-alerts-S15P21A308-290`의 미커밋 변경이다.
원래 418 작업의 HEAD/status/20개 파일 해시와 ai.zip을 보존했다. 커밋·푸시·MR 생성/병합은 하지 않았다.
검토용 별도 Vite 35173과 작업 폴더를 보존했고 기존 사용자 5173은 변경하지 않았다.
정확한 실행 시점·기존 경고·검증 스크립트 보정과 한계는 [검증 기록](reviews/2026-09-15-notification-be045-verification.md)을 따른다.

## 2026-09-15 13:14 KST · S15P21A308-411 승인 및 S15P21A308-290 / BE-045 구현 착수

사용자가 411 Spec A/B/C를 승인하고 기존 프론트 연동까지 계속 진행하도록 요청했다.
사용자+사업장별 설정·수신·읽음, SAFE/RESERVE_BREACH/CASH_GAP 유지, 원천 미제공 정보의
null/빈 배열 및 실제 변경·적용 규칙 스냅샷을 ALT-01~06/NOTI-I01~03의 READY 계약으로 반영했다.
OQ-050·051은 계약 결정으로 해소했다. 고정 아키텍처와 기존 V1은 변경하지 않는다.

fetch한 Develop `66d14ab`에서 기존 411 문서 변경을 보존해
`feature/be-notification-alerts-S15P21A308-290`을 만들고 [구현 계획](specs/2026-09-15-notification-be045-plan.md)을 진행 중이다.
현재 Auth에는 멤버십 철회 API가 없으므로 기존 Gateway 권한 확인으로 모든 공개 ALT 요청을 보호한다.
수신 저장은 외부 공개와 구분하며 향후 철회/재가입·Push 수신 자격 동기화는 별도다.
새 Notification→Auth 호출이나 타 스키마 조회는 추가하지 않는다.

이번 직접 실행한 Notification 기존 테스트 42개는 통과했다. 새 구현의 검증 완료를 뜻하지 않는다.
Jira 290은 이미 Done이지만 조회 시점의 원격 브랜치·Develop에는 해당 구현이 확인되지 않아 코드 기준으로 진행한다.
411은 문서 MR 리뷰/병합이 남아 In Progress를 유지한다. 변경은 미커밋이며 커밋·푸시·MR/병합은 하지 않았다.

## 2026-09-15 12:53 KST · S15P21A308-411 / BE-045 선행 알림 내부 계약 초안

사용자가 BE-010 병합 후 다음 업무인 411부터 진행하도록 요청했다. fetch한 Develop `f1162d5`에서
BE-010 `cbb92cc` 포함을 확인하고 기존 작업 폴더에 `docs/be-notification-internal-contract-S15P21A308-411`을 만들었다.
FR-ALERT-001~011, BR-005·006·016·019·033·048, NFR-009·010·011·019·020·024를 대조했다.

NOTI-I01~03의 목록/상세·단건/전체 읽음·설정 조회/변경 6개 호출을 **REVIEW 초안**으로 작성했다.
ALT 번호 매핑과 24시간(1440분) 쿨다운 예시를 고치고 문맥·필터·페이지·읽음 반복/cutoff·오류·2초 예산을 정리했다.
정상 빈 목록과 장애 503을 구분하며 Gateway/기존 프론트 연결 조건을 명시했다.

현재 V1의 사용자 공통 설정/사업장 공용 읽음, 원천에 없는 필수 근거/대상 상태 및 저장 스냅샷 공백을 OQ-051에 기록했다.
권장안은 사용자+사업장별 동의/수신/읽음, OQ-050의 실제 세 판정 유지, 미제공 필드의 nullable 처리다.
검토를 요청했으며 승인 전이다. 멤버십 변경 전달/확인도 구현 전 의존성이다. BE-045 코드는 아직 시작하지 않았다.

이번 문서 검사에서 JSON 예시 25개, operation 매핑 6개, 주요 문서 상대 파일 링크 13개,
Alert 예시 3개의 필수 필드 및 diff 공백 검사를 통과했다. 이는 애플리케이션 테스트나 실제 HTTP 검증이 아니다.
고정 아키텍처·ERD·소유권·Event·기존 V1 migration은 보존했으며 원래 418 HEAD/status/20개 파일 해시 및 ai.zip도 일치한다.
Jira 411만 To Do → In Progress로 바꾸고 검토 대기 근거를 기록했다. 담당자·SP·Sprint·개발 이슈는 변경하지 않았다.
변경은 미커밋이며 커밋·푸시·MR 생성/병합은 하지 않았다.
범위는 [검토 Spec](specs/2026-09-15-notification-internal-contract.md), 직접 확인과 한계는
[검증 기록](reviews/2026-09-15-notification-internal-contract-verification.md)을 따른다.

## 2026-09-15 · S15P21A308-426 / MR !101 기존 사용자 규칙 출처 보완

사용자가 MR !101의 남은 출처 오표시 수정·커밋과 별도 worktree 사용을 승인했다.
기준은 해당 MR의 `fb13b889`이며 원래 인증 작업의 미커밋 변경은 건드리지 않았다.
FR-NORM-008·010, BR-004, NFR-007·026에 따라 V1의 `MERCHANT`/`DESCRIPTION`/`AMOUNT_RANGE`를
사용자 출처로 반환한다. 원래 저장 형식·상태·매장 범위를 별도로 보존해 되돌리기 허용 범위는 넓히지 않는다.

TX/내부 Financial 명세·작업 Spec·회귀 테스트를 함께 맞췄다. 공개 필드·Enum·DB 행·V1~V8 checksum은 유지한다.
V8의 잘못된 과거 컬럼 주석은 Spec에서 명시적으로 정정했고, 고정 아키텍처·ERD·Event는 변경하지 않았다.
최종 직접 실행한 관련 테스트 **237개, 실패·오류·생략 0**, Financial bootJar를 통과했다(1분 46초).
PostgreSQL 기반 분류·동시성·마이그레이션 검증을 포함하며 앞선 부분 실행 건수를 중복 합산하지 않는다.
실행 환경·공개 HTTP/브라우저 미검증 등 제한은 [검증 기록](reviews/2026-09-15-transaction-rule-origin-verification.md)을 따른다.
푸시·MR 병합·Jira 상태 변경·배포는 이번 요청 범위가 아니다.

## 2026-09-15 12:11 KST · S15P21A308-241 / BE-010 발행 전 재검증

사용자가 BE-010 구현과 검증 문서의 커밋·푸시를 요청했다.
FR-DATA-005·010·011, FR-NORM-001·003, FR-JOB-003~006, NFR-014, BR-001·002 범위의
31개 파일을 `feature/be-import-validation-flow-S15P21A308-241`에서 함께 발행한다.
구현 기준은 Develop `4b7a1af`다. 새로 fetch한 Develop `bc4a292`는 39개 커밋 앞서며,
겹치는 `onboarding.tsx`와 `open-issues.md`는 정규화한 별도 사본의 3-way 검사에서 충돌이 없다.
최신 Develop을 로컬 병합하거나 통합 검증한 것은 아니다.

이번 발행 단계에서 Financial 197 suites / 1,290 tests, Gateway 27 suites / 213 tests를
캐시 없이 다시 실행해 실패·오류·생략 0 및 두 서비스 bootJar 성공을 확인했다(3분 30초).
프론트 전체 49 suites / 557 tests, 타입 검사·린트·빌드와 새 OpenAPI 타입 일치도 통과했다.
아래 실제 공개 HTTP·브라우저 증거는 구현 단계의 실행이며 발행 단계에서 반복하지 않았다.
기존 경고와 원격 Pipeline·공유 배포·외부 POS의 미검증 범위는
[검증 기록](reviews/2026-09-15-import-validation-be010-verification.md)을 따른다.
원래 418 작업과 ai.zip을 보존했으며 MR 생성·병합·Jira 상태 수동 변경은 발행 범위에 없다.

## 2026-09-15 11:22 KST · S15P21A308-241 / BE-010 표준 POS Import·기존 화면 연결

사용자가 인계한 BE-010을 Develop `4b7a1af` 기반의 기존 작업 폴더에서 구현했다.
FR-DATA-005·010·011, FR-NORM-001·003, FR-JOB-003~006, NFR-014, BR-001·002를 적용한다.
브랜치는 `feature/be-import-validation-flow-S15P21A308-241`이며 변경은 미커밋이다.

BE-007 파서/저장소와 병합된 BE-009 원본·검증·Job/Outbox·Batch를 재사용해
`POS_STANDARD/POS_STANDARD` CSV를 기존 공개 IMP-01~03에 연결했다. 인증된 매장에 원본과
일별 매출을 저장하고, 열/행 오류·전체 중단/정상 행 저장·동일 파일/다른 소스 중복·재시도를 처리한다.
동일 매장·일자·결제수단의 같은 집계는 제외하고 다른 값은 오류로 기존 데이터를 보존한다.
기존 BE-007 검증 메타데이터 없는 파일의 재업로드 오류도 409로 보완했다.

기존 560px POS 패널에 표준 CSV 입력을 연결했다. 검증 안내·오류 행 선택·중복 후보·Job 결과와
사용자/사업장/매장별 복원을 지원하며 POS/배달 복원은 분리한다. 파일 소스는 DISCONNECTED,
`createdEvents=0/NOT_APPLIED`다. 외부 POS 연결이나 현금흐름/Twin 반영 완료를 뜻하지 않는다.

이번 직접 검증: Financial 197 suites / 1,290 tests, Gateway 27 suites / 213 tests 모두 실패·오류·생략 0,
bootJar 성공. 프론트 전체 49 suites / 556 tests 이후 UI 보완 관련 2 suites / 24 tests와
타입 검사·린트·빌드를 다시 통과했다. 서로 겹치는 실행의 건수를 합산하지 않는다.
실제 공개 HTTP 15개·저장소 장애/자식 Job 재시도 4개를 통과했고 합성 10,000행은 공개 검증부터
Kafka/Batch/DB 성공 결과까지 2,264ms였다. 브라우저에서 오류·중복 안내, 1/1/1 저장 결과와
새로고침 복원을 확인했다. UI 보완 재검토와 전체 최종 리뷰도 승인됐으며 남은 중대한 지적은 없다.

요구사항·통합 정의서·IMP/JOB/내부 계약·Event 설명·연동 이슈·Spec을 맞췄다.
고정 아키텍처·ERD/소유권·기존 V6와 다른 마이그레이션·이벤트 필드는 변경하지 않았다.
원래 418의 HEAD/status/20개 파일 해시와 무관한 ai.zip은 보존했다. 커밋·푸시·병합·MR/Jira 상태 변경은 없다.
범위와 기존 경고는 [검증 기록](reviews/2026-09-15-import-validation-be010-verification.md),
[구현 Spec](specs/2026-09-15-import-validation-be010.md)을 따른다. 공유 배포·실제 외부 POS·기존 중복 데이터 정리는 별도다.

## 2026-09-15 09:57 KST · S15P21A308-240 / BE-009 MR 충돌·병합 회귀 해소

사용자 MR 충돌 수정 요청으로 기존 240 브랜치 `860b9a9`에 최신 Develop `d784499`를 반영했다.
FR-DATA-009~011, FR-NORM-001·003, FR-JOB-003~006, BR-001·002의 기존 구현을 유지한다.
`CURRENT_STATE.md`의 BE-007~009 작업·검증 이력과 `ERD.sql`의 실제 Financial V5/V6 대응 정의를
보존하며 Develop의 새 Simulation 설명을 함께 반영했다. 고정 아키텍처·기존 마이그레이션은 수정하지 않았다.

자동 병합 뒤 PublicId 정합 검사 4건과 기존 정산 AI 설명 테스트 5건의 실패를 재현했다.
새 `opt_`/`cnd_`를 기존 공통 ID 관례대로 다섯 서비스에 맞추고, Develop에서 누락된 BE-008의
정산 설명 purpose·상태 문맥·정밀도·안전 문구를 복원했다. 새 AI-I04 탐색 기능과 기존 Import ID는 보존한다.
이는 FR-DATA-008, FR-AI-010·013·019·020, NFR-026의 기존 동작을 지키는 병합 보완이다.

이번 직접 검증: Docker Engine 29.6.2, Java 21에서 전체 백엔드 459 suites / 2,994 tests,
실패·오류·생략 0 및 5개 서비스 bootJar 성공(5분 10초, 34개 task 실제 실행).
프론트 49 suites / 552 tests·타입 검사·린트·빌드, AI 123 tests, 공통 parity 46개,
새 OpenAPI 타입 일치, 로컬/운영 Compose 검사도 통과했다. 격리 PostgreSQL 17.11에 ERD를
직접 적용해 69개 테이블(Financial 31개)을 확인하고 해당 일회용 컨테이너만 종료했다.
상세 범위와 경고는 [검증 기록](reviews/2026-09-14-delivery-import-verification.md)을 따른다.
별도 실제 공개 HTTP·브라우저·모델 호출은 반복하지 않았으며 아래 이전 실행 기록과 구분한다.
공유 배포·실제 판매자 파일·GitLab 원격 Pipeline 결과는 이번 검증으로 대신하지 않는다.

## 2026-09-15 09:34 KST · S15P21A308-240 / BE-009 Docker 복구·전체 재검증

사용자가 Docker까지 정상 상태에서 재검증하도록 요청해 아래 발행 검증의 Docker 제한을 해소했다
(FR-DATA-009~011, FR-NORM-001·003, FR-JOB-003~006, BR-001·002).
기준은 발행된 `5e2359e`이며 브랜치·구현 코드·고정 아키텍처는 변경하지 않았다.
오래된 `dockerInference`/`engine.sock` 임시 소켓이 Docker Desktop 시작을 막았다.
해당 런타임 폴더를 백업 이름으로 보존하고 재생성해 Engine 29.6.2의 정상 응답과 기존 컨테이너 보존을 확인했다.

이번 직접 실행: `test bootJar --rerun-tasks --no-build-cache --max-workers=3`가 5분 28초에 성공했다.
Auth 371, Gateway 209, Financial 1,271, Simulation 986, Notification 42개로 총 2,879개이며
실패·오류·생략 0이다. 5개 서비스 bootJar, 프론트 47 suites / 528 tests·타입 검사·린트·빌드,
새 OpenAPI 산출물의 타입 일치, 공통 복제 46개 정합 및 로컬/운영 Compose 구문 검사도 통과했다.

새 JAR 사본의 Auth/Gateway/Financial API·Batch와 격리 PostgreSQL/Kafka/Redis/MinIO에서
공개 HTTP 12개 및 실제 저장소 장애·새 자식 Job 재시도 4개 검증을 통과했다.
새 명세 3행 모두 날짜 NULL, 현금흐름 0건을 DB에서 확인했다.
이번에는 브라우저 조작을 반복하지 않았으며 과거 브라우저 증거와 새 HTTP 검증을 구분한다.
상세 결과는 [검증 기록](reviews/2026-09-14-delivery-import-verification.md)을 따른다.
재검증 단계에서는 문서만 갱신했다. 이후 사용자가 검증 문서도 함께 커밋·푸시하도록 요청해
같은 240 브랜치에 후속 문서 커밋으로 발행한다. 구현 코드·병합·배포 변경은 없다.

## 2026-09-15 · S15P21A308-240 / BE-009 후속 구현 발행 검증

사용자가 명세 저장·공개 API·기존 프론트 연결 후속 구현의 커밋·푸시를 승인했다
(FR-DATA-009~011, FR-NORM-001·003, FR-JOB-003~006, BR-001·002).
원격 Develop `ed1c256`에는 기존 파서 `84d212b`가 이미 병합됐다. 같은 240 작업 브랜치에
후속 구현을 발행하며 Develop의 소셜 로그인 변경을 로컬 병합하지 않았다. 겹치는 3개 파일은
Git 정규화 기준 3-way 사전 검사에서 충돌이 없었다. 실제 MR 생성·병합은 이번 요청에 없다.

이번 프론트 재실행은 47 suites / 528 tests, 타입 검사·린트·빌드 통과다.
Financial의 Docker 비의존 검증 29개와 Gateway Import/권한 캐시 검증 22개를 다시 통과했다.
Auth 내부 권한 매핑 테스트 1개도 캐시 없이 재실행해 통과했다.
Financial·Gateway·Auth bootJar 및 Simulation/Notification 컴파일도 이번에 실행했다.
백엔드 전체 테스트는 Docker 데몬 부재로 실패해 중단했다. Docker Desktop 시작 로그에서
오래된 `dockerInference` 소켓 접근 오류를 확인했다. 임시 소켓 폴더 복구는 별도 승인 대기이며,
9월 14일 전체 테스트·실제 HTTP/브라우저 증거를 이번 재실행으로 보고하지 않는다.
세부 검증·제한은 [검증 기록](reviews/2026-09-14-delivery-import-verification.md)을 따른다.

## 2026-09-14 23:32 KST · S15P21A308-240 / BE-009 명세 저장·공개 API·기존 화면 연결

사용자가 아래 저장·완료 권고안을 `구현해줘`로 승인했다. FR-DATA-009~011,
FR-NORM-001·003, FR-JOB-003~006, BR-001·002를 적용한다. 기존 240 브랜치/HEAD `84d212b`를
유지하며 이 후속 구현과 문서는 미커밋이다. 커밋·푸시·병합·MR·Jira 상태 변경은 하지 않았다.

Financial V6에 명세 행과 검증/결과 메타데이터를 추가하고 Private S3 원본 보관,
영속 Job·Outbox 접수, 기존 Financial Sync Topic의 Batch 저장, 결과 재조회와 새 Job 재시도를 구현했다.
날짜 없는 자료는 기간/발생일 NULL, `createdEvents=0`, `cashFlowStatus=NOT_APPLIED`로 저장한다.
Auth 소유 사업장/매장의 내부 ID 매핑을 비공개 권한 계약에 추가하고, Gateway JWT·권한 확인을 거치는
IMP-01~03 및 Import Job 조회/재시도 경로를 연결했다. Simulation Job 전체 연결 완료를 뜻하지 않는다.

기존 560px 배달 파일 패널에서 실제 File/FormData, 오류 행 제외/전체 중단 선택,
Job 진행·실패·재시도, 사용자/사업장/매장별 새로고침 복원을 연결했다. 새 화면이나 필수 날짜 입력은 없다.
완료 문구는 “파일은 저장했어요. 현금흐름에는 아직 반영하지 않았어요.”다.

이번 직접 검증은 Financial 전체 1,268개 및 후속 수정 범위 29개, Gateway 전체 209개 및
후속 OpenAPI 계약 1개, Auth 전체 371개 통과다. 각 서비스 bootJar와 Simulation/Notification 컴파일도
통과했다. 프론트는 최종 수정 후 47 suites / 528 tests, 타입 검사·린트·빌드를 통과했다.
겹치는 실행 수를 합산하지 않는다. 실제 격리 Auth/Gateway/Financial/Batch·S3·Kafka·DB에서 공개 HTTP
12개 검증과 브라우저 정상 저장·새로고침·저장소 장애 후 새 Job 재시도까지 확인했다.
합성 XLSX를 사용했으며 [검증 기록](reviews/2026-09-14-delivery-import-verification.md)에 범위와 증거를 남겼다.

요구사항·통합 정의서·IMP/JOB/내부 계약·Event·ERD·소유 배분·Spec을 맞췄고 고정 아키텍처는 유지했다.
ERD 69개/Financial 31개이며 실제 Financial migration의 기존 V3 차이 2개는 유지한다.
로컬 MinIO pull 오류는 공식 Quay의 같은 릴리스로 수정해 기동을 확인했다.
원래 418 작업의 HEAD/status/파일 해시와 무관한 ai.zip은 보존했다.
실제 판매자 다운로드 XLSX의 호환성, 공유 환경 배포와 팀 전체 READY는 별도 확인 대상이다.

## 2026-09-14 16:45 KST · S15P21A308-240 / BE-009 날짜 없는 명세 저장·완료 권고

사용자가 권장 방식으로 저장·Import 완료 계약을 정리하도록 요청했다.
[권고 계약](specs/2026-09-14-delivery-statement-storage-contract-be009.md)은 정상 명세 행의 영속 저장과
재조회로 Import를 완료하고, 현금흐름 반영 여부를 별도 반환한다(FR-DATA-009·010·011,
FR-NORM-001·003, BR-001·002). 원본은 Private S3, 금액/원본 행은 Financial 소유 명세 테이블에 보관한다.
예정 현금흐름 테이블의 날짜/FK 제약은 유지하며 날짜 없는 명세 저장은 createdEvents=0/NOT_APPLIED다.

multipart·nullable 기간·검증 메타데이터·명세 행 스키마·SKIP/ABORT·중복/멱등성·원자 완료,
기존 Financial Sync Topic의 IMPORT 변형과 Job 조회 의미를 권고안으로 구체화했다.
다른 파일의 같은 금액을 동일 거래로 합치지 않고 식별 미확인은 경고로 보존하며 금융 합계에서 제외한다.
관련 요구사항·통합 정의서·IMP/JOB/공통 오류·Event·스키마 소유권·매핑/미결정 문서를 함께 맞췄다.

**이번은 문서 정리다.** 권고 계약은 REVIEW이며 팀 소비자 합의·API/DB/프론트 구현을 완료로 표시하지 않는다.
ERD CREATE TABLE·실제 Migration·고정 아키텍처·UI·런타임 코드는 변경하지 않았고,
물리 테이블 수도 늘리지 않았다. 활성 Excel 대응본은 이 계약 범위에 없다.
문서 JSON 예시 문법·신규 Spec 링크·diff 공백을 검사했다. 코드 테스트/빌드는 재실행하지 않았다.
브랜치/HEAD는 발행된 240/84d212b를 유지하며 이번 문서 변경은 미커밋이다. 커밋·푸시·MR·Jira 변경은 없다.

## 2026-09-14 16:23 KST · S15P21A308-240 / BE-009 연동 재확인·발행 전 검증

사용자가 실제 연결이 가능하면 진행하고 그렇지 않으면 현재 작업을 커밋·푸시하도록 승인했다
(FR-DATA-009·010·011). fetch한 Develop `77f1a78`과 관련 BE/Infra 원격 브랜치에도
공개 IMP Controller/Gateway 경로는 없다. 기존 정산 테이블은 정산 예정일과 현금흐름 행이
필수이고 IMP-03 응답은 기간·생성 이벤트 수를 요구한다. 날짜 없는 금액 사실의 저장과
반영 완료 계약을 먼저 정의해야 하므로 이번 발행은 이미지 기준 파서·문서로 한정한다.

**이번 재실행: Financial 192 suites / 1,242 tests, 실패·오류·생략 0, bootJar 성공(2분 42초).**
Java 21에서 `:financial-service:test :financial-service:bootJar --rerun-tasks`로 7개 task를
실행했다. 새 파서 19개를 포함하며 이전 실행 결과를 재인용한 수치가 아니다.
실제 다운로드 파일·공개 HTTP/브라우저·다른 서비스/프론트 테스트는 이번 검증에 포함하지 않는다.

출발점 `8f1b423` 이후 Develop의 6개 커밋은 소셜 로그인 변경이며 기능 코드와 겹치지 않는다.
이번 브랜치에 해당 커밋을 병합하지 않았고 최신 Develop을 포함한 검증으로 보고하지 않는다.
원래 418의 HEAD/status/파일 해시와 ai.zip은 보존했다. MR은 제목·본문만 준비하며 생성·병합과
Jira 상태 수동 변경은 하지 않는다. 아래의 미커밋/발행 미승인 기록은 해당 시점의 이력이다.

## 2026-09-14 16:15 KST · S15P21A308-240 / BE-009 이미지 양식 구현

사용자가 쿠팡이츠 공식 이미지와 같은 구조의 XLSX가 들어온다고 가정해 구현하라고
명시했다(FR-DATA-009·010·011). 실제 파일을 기다리던 아래 사전 검토를 대체한다.
입금일은 금액 읽기의 필수값에서 제외한다. [구현 Spec](specs/2026-09-14-coupang-settlement-import-be009.md).

Financial에 이미지 기준 다단 헤더 파서와 XLSX 사전 제한을 추가했다. 매출·비용·산정
전후 정산금액·환급을 원본 셀/행과 함께 보존한다. 비용 합계와 구성 성분을 중복으로
더하지 않고 날짜 없는 자료는 현금흐름으로 만들지 않는다. 공개 IMP API·Gateway·DB
반영은 이번 파서와 별개이며 프론트는 아직 실제 연결되지 않았다. 고정 아키텍처와 UI는 유지한다.

**이번 최종 직접 검증: Financial 192 suites / 1,242 tests, 실패·오류·생략 0, bootJar 성공(2분 51초).**
Java 21에서 `:financial-service:test :financial-service:bootJar --rerun-tasks`로 7개 task를 실행했다.
새 파서 테스트 19개가 포함된다. 독립 리뷰의 공유 문자열 확장 문제를 회귀 테스트로
재현해 셀 길이·전체 해석 문자열 제한과 점진 해시로 수정했고, 같은 재현 파일을
제한된 JVM 메모리에서 다시 검증했다. 재리뷰 미해결 지적은 없다. diff 공백 검사도 통과했다.
공식 이미지 재구성 합성 XLSX 검증이며 실제 다운로드 파일이나 실제 업로드 통합은 미검증이다.
원래 418 작업의 HEAD/status/파일 해시 및 ai.zip 보존을 확인했다. 커밋·푸시·MR·Jira 변경은 없다.
요구사항·통합 정의서·IMP 안내·연동 가능성/매핑/차단 요인·Spec을 함께 갱신했다.
DB·Event 변경이 없어 ERD/소유 배분/Event 계약은 유지하며, 고정 아키텍처와 프론트는 수정하지 않았다.

## 2026-09-14 15:38 KST · S15P21A308-240 / BE-009 쿠팡이츠 기준 확인

사용자가 다음 업무 및 대표 배달사로 쿠팡이츠를 지정했다(FR-DATA-009·010·011).
Jira 실제 담당은 jaemyungp47, 상태는 To Do로 확인했다. 최신 Develop `8f1b423`에는
BE-007·BE-008이 모두 병합됐으며 기존 승인된 worktree에 240 로컬 브랜치를 만들었다.
[사전 검토 Spec](specs/2026-09-14-coupang-settlement-import-be009.md)은 DRAFT다.

공식 매출 내역서의 다단 헤더·금액 구분과 별도 출금 절차를 확인했다. 실제 파일의
날짜/식별 열·전체 구조·산정 전후 금액 선택은 미확정이다. 플랫폼 정산을 은행 입금으로
취급하거나 공제 합계와 성분을 중복 반영하지 않는다. 다음 단계는 익명화 원본의 매핑 확인이다.
**이번 변경은 문서뿐이며 새 파서·API·UI는 구현하지 않았다. 테스트/빌드도 재실행하지 않았다.**
공개 IMP 경로와 업로드 실행 계약의 미완료도 실제 코드에서 확인했다. 기존 239 브랜치,
원래 418 작업과 무관한 ai.zip은 보존하며 커밋·푸시·외부 상태 변경은 하지 않는다.

## 2026-09-14 · S15P21A308-239 / BE-008 MR 충돌 정리

BE-007이 병합된 최신 Develop `4dbee96`과 기존 239 커밋 `f84d8c4` 사이에서 이 문서의 상단 기록만 충돌했다. 사용자 요청으로 현재 239 브랜치에 Develop을 가져오고 BE-008·BE-007 기록을 모두 보존해 정리했다(FR-DATA-008). 기능 코드에는 수동 병합 수정이 없다. 아래 검증·미병합·미발행 설명은 각 기록 당시의 상태로 유지한다. 실제 모델·공개 Gateway/확인 UI·Twin 소비의 남은 조건도 유지한다.

**15:20 KST 이번 직접 검증: 전체 백엔드 436 suites / 2,813 tests, 실패·오류·생략 0, Financial·Simulation bootJar 성공(3분 30초).** Java 21에서 `test :financial-service:bootJar :simulation-service:bootJar --rerun-tasks --continue`로 28개 task를 실행했다. Financial 1,223개에는 BE-007 저장 및 BE-008 추정/결정/AI 검증이 함께 포함된다. 공통 parity 46개와 diff 검사도 통과했다. 원본 두 브랜치의 CURRENT_STATE 문단이 모두 보존됐음을 확인했다. 프론트 테스트·실제 모델 호출·공개 브라우저 통합은 이번 검증에 포함하지 않는다. 원격 MR 자체를 병합하지 않고 기존 작업 브랜치에 충돌 해결을 발행한다.

## 2026-09-14 15:05 KST · S15P21A308-239 / BE-008 커밋·푸시 승인 검증

## 2026-09-14 23:32 KST · S15P21A308-240 / BE-009 명세 저장·공개 API·기존 화면 연결

사용자가 아래 저장·완료 권고안을 `구현해줘`로 승인했다. FR-DATA-009~011,
FR-NORM-001·003, FR-JOB-003~006, BR-001·002를 적용한다. 기존 240 브랜치/HEAD `84d212b`를
유지하며 이 후속 구현과 문서는 미커밋이다. 커밋·푸시·병합·MR·Jira 상태 변경은 하지 않았다.

Financial V6와 Private S3 원본 보관, 영속 검증/멱등 접수, IMPORT Job/Outbox,
기존 FINANCIAL_SYNC_REQUESTED를 통한 Batch 명세 저장·결과 조회·새 Job 재시도를 구현했다.
원본 해시/해석/정책을 고정하고 정상 행·원본 계보·결과·완료 상태·processed_event를 원자 저장한다.
날짜 없는 자료는 기간/발생 시각 NULL, createdEvents=0, cashFlowStatus=NOT_APPLIED다.
현금흐름·Twin·AI 판단으로 자동 반영하지 않는다.

Auth 소유 사업장/매장에서 내부 숫자 ID 매핑을 제공하고 Gateway가 JWT·권한 캐시/내부 Auth로
공개 ID를 검증한다. IMP-01~03, Financial IMPORT의 JOB-01/03을 공개 연결했다.
외부 내부-ID 헤더는 무시하고 재시도 전 매장 권한을 확인한다. 다른 Job 소유자의 조회/취소와
다른 플랫폼/CSV Import를 이번 구현으로 완료했다고 보지 않는다.

기존 배달 정산 파일 영역에 실제 File/FormData, 부분 오류 선택, 실패/재시도,
사용자·사업장·매장별 새로고침 복원을 연결했다. 원본은 메모리에만 두고 복원은 최소 ID/정책/키만
보관한다. 저장 결과를 재조회한 뒤 “파일은 저장했어요. 현금흐름에는 아직 반영하지 않았어요.”를
표시한다. 새 페이지나 필수 날짜 입력은 없고 560px 기존 패널/배치/스타일을 유지한다.
POS·계좌·카드 등의 별도 미연결 흐름은 시연임을 유지한다.

**이번 검증:** Financial 전체 1,268개 후 최종 범위 29개, Gateway 전체 209개 후 최종 OpenAPI 1개,
Auth 371개 통과 및 세 모듈 bootJar 성공. Simulation·Notification은 공통 변경 compileJava를 확인했다.
프론트 최종 수정 후 전체 47 suites/528개와 타입 검사·린트·빌드가 통과했다. 숫자는 실행별이며 합산하지 않는다.
분리된 실제 Auth/Gateway/Financial API·Batch/PostgreSQL/Kafka/MinIO에서 공개 12항목을 검증했고,
브라우저 파일 저장·새로고침 복원·저장소 장애 후 새 Job 재시도까지 확인했다. 합성 파일 검증이다.
[상세 증거와 제한](reviews/2026-09-14-delivery-import-verification.md).

관련 요구사항·통합 정의서·API·Event·ERD/소유 배분·매핑·Spec·환경 설정을 동기화했다.
고정 아키텍처는 그대로다. ERD 69개/Financial 31개, 실제 Financial migration은 기존 V3 차이를 포함해 33개다.
로컬 MinIO는 Docker Hub pull 실패를 확인해 공식 Quay의 동일 릴리스로 기동했다.
원래 418 작업과 ai.zip을 보존했다. 실제 판매자 다운로드 파일 호환성, 공유 환경 S3/IAM·배포,
팀 전체 READY는 별도이며 아래 과거 미구현/문서만 기록은 해당 시점의 이력이다.

사용자가 추정·사용자 확인 및 기존 AI 설명 연결의 커밋·푸시를 승인했다(FR-DATA-008, FR-AI-010·013·019·020). 최신 fetch의 origin/Develop은 `ec1e3f6`으로 현재 출발점 `66cb28f`보다 10개 커밋 앞서며, 새 변경 경로와 이번 37개 파일은 겹치지 않는다. 현재 작업 브랜치를 유지해 발행하며 Develop 병합·rebase·MR 생성/병합은 하지 않는다. 아래 미커밋 표기는 구현 당시 기록이다.

**이번 발행 전 재실행: Financial 189 suites / 1,195 tests, 실패·오류·생략 0, bootJar 성공(2분 42초, 7개 Gradle task 모두 실행). AI Service 111 tests 통과, 공통 parity 46개 일치, diff 검사 통과.** 실제 모델 호출·공개 Gateway/확인 UI·Twin 소비의 미완료 조건은 유지한다. 전체 BE-008 인수조건이나 원격 Pipeline 성공으로 보고하지 않으며 Draft MR로 인계한다.

## 2026-09-14 14:58 KST · S15P21A308-239 / BE-008 기존 AI 설명 연결 후속

사용자가 기존 AI 활용 연결을 승인했다. FR-DATA-008 및 FR-AI-010·013·019·020 범위에서 Financial의 계산 결과를 기존 AI-I02/StructuredLlm으로 설명한다. [Spec](specs/2026-09-14-settlement-assumption-be008.md) · [FIN-I10](api-spec/internal/settlement-assumptions.md).

- 수치 추정은 Financial의 결정적 계산이며 LLM 추정으로 보고하지 않는다. AI는 현재 추정 공제율·범위·달력일 지연·표본 수를 해석하고 확인 질문을 만든다. 원문 거래·거래/소스 ID는 보내지 않는다.
- FIN-I10 별도 조회에서 DB 읽기 트랜잭션을 마친 뒤 기존 문장 생성 경로를 호출한다. 기존 FIN-I08 조회·FIN-I09 결정은 AI를 호출하지 않으며 승인·이력 저장 동작을 유지한다. AI 설명 조회는 승인·원장·Twin을 쓰지 않는다.
- AI-I02의 새 purpose와 상태 문맥을 함께 검증한다. Financial은 질문까지 공통 수치/날짜/정책 검증을 적용하고 지표별 숫자 인용문을 추가로 대조한다. 대표율과 최솟값 바꿔 쓰기, 점/슬래시 날짜, 단위 없는 숫자, 한글·유니코드 수치, 승인·실제 입금 완료 표현을 거절한다. 상태 안내는 고정 서버 notice다. 일반 자연어 의미 전체를 기계적으로 보증하는 검증은 아니다.
- 응답 상태는 GENERATED/NOT_APPLICABLE/UNAVAILABLE/DISCARDED다. 근거 해시와 결정 버전으로 설명의 대상을 구분한다. 표본 부족이면 AI를 부르지 않고, 미설정·통신/모델 오류·검증 실패는 빈 AI 문장과 명시적 상태로 반환한다. 가짜 AI 성공으로 대체하지 않는다.
- **이번 후속 직접 검증: 14:55 KST Financial 189 suites / 1,195 tests, 실패·오류·생략 0, bootJar 성공(2분 21초). AI Service 111 tests 통과.** Java 실제 임시 HTTP 서버로 AI-I02 요청·응답/추적 ID/정밀도/503를, PostgreSQL로 AI 호출 시 트랜잭션 종료와 결정·이력 무변경을 검증했다. 생성 응답은 테스트 대역이며 실제 모델 결과가 아니다. Python의 기존 StructuredLlm 키 미설정 503 경로도 검증했다. 공통 parity 46개 일치. Python 실행은 샌드박스의 기존 가상환경 접근 오류 후 허용된 권한으로 재실행했고, 기존 Starlette deprecation 경고 1개가 남았다.
- 독립 리뷰의 구체적 검증 누락을 실패 테스트로 재현 후 수정하고 재검토했다. 요청된 리뷰 범위에 미해결 지적은 없다.
- **실제 모델 생성은 미검증:** 현재 작업 프로세스 및 프로젝트 env 파일에 AI_INTERNAL_BASE_URL/LLM_API_KEY 설정이 없다. 로컬 8000 컨테이너 OpenAPI는 별도 Field Visit AI이며 `/internal/ai/narratives`를 제공하지 않으므로 이 프로젝트의 AI 서버로 사용하지 않았다. 해당 컨테이너의 파일·설정·실행 상태를 변경하지 않았다. 이 worktree의 AI Service와 Financial 연결 설정을 배포/구동 환경에 제공한 후 실제 모델 호출을 검증해야 한다.
- **프론트·Twin은 여전히 미완료:** 아래 ec1e3f6 기준 공개 business/store ID → 내부 숫자 ID 계약, Gateway 공개 라우트, 사용자 확인 UI 및 승인 가정의 Twin/AI 챗봇 소비가 남았다. Financial→AI 설명 코드 연결과 구분한다.
- 요구사항·통합 정의서·AI/Financial 내부 계약·Spec/계획/현재 상태를 함께 갱신했다. 이번 AI 후속에서 추가 DB/Event 변경은 없고 고정 아키텍처·프론트·프로토타입은 보존했다. 기존 BE-008의 미커밋 V5/ERD 작업도 유지한다.
- 브랜치 `feature/be-card-settlement-import-S15P21A308-239`, HEAD `66cb28f` 그대로다. 커밋·푸시·MR·Jira 개발 상태 변경은 하지 않았다. 원래 418의 HEAD·status 20개·파일 20개 해시와 무관한 ai.zip 해시 모두 보존 기록과 일치한다.

## 2026-09-14 · S15P21A308-239 / BE-008 카드 입금 가정 추정·사용자 확인

사용자가 승인한 새 범위(FR-DATA-008): 필수 카드 정산 Excel 대신 POS 카드 매출과 확인된 은행 정산 입금에서 실효 공제율·달력일 지연을 계산하고, 사용자가 확인/수정/보류한다. [Spec](specs/2026-09-14-settlement-assumption-be008.md) · [내부 FIN-I08/09 계약](api-spec/internal/settlement-assumptions.md).

- 작업 폴더 `.worktrees/be-card-scenario`, 브랜치 `feature/be-card-settlement-import-S15P21A308-239`, HEAD `66cb28f` 유지. **변경은 미커밋**이며 커밋·푸시·MR·Jira 개발 상태 변경 없음.
- Financial 내부 구현: 최근 90일의 소스 범위 검증, 최소 3표본/70% 커버리지의 유일한 안정적 가설, 공제율·근거·표본 범위, 근거 부족/모호함 구분. 확인된 정산 입금만 사용하며 부분/중복 입금과 동일 은행 원본의 중복 파생 이벤트를 확정 근거로 삼지 않는다. 실제/Mock/Seed 버전을 분리한다.
- FIN-I08 GET은 현재 추정 및 결정을 조회한다. FIN-I09 PATCH는 CONFIRMED/MODIFIED/DEFERRED를 저장한다. V5의 가정·결정 이력 테이블에 추정 원본과 승인값·사용자·시각·버전을 따로 보존하며 근거 해시/버전/행 잠금으로 오래된 요청과 중복 결정을 방지한다.
- 승인값만 미래 기준 매출의 EXPECTED 금액/날짜 계산에 제공한다. 공제는 한 번만 차감하고 과거/당일 매출 계산을 거부한다. 기존 cash_flow_event·settlement_match 또는 Twin 버전을 쓰지 않으므로 실제 입금이나 Twin 반영을 만들어내지 않는다.
- **직접 최종 검증(14:16 KST): Financial 186 suites / 1,179 tests, 실패·오류·생략 0, bootJar 성공(2분 23초).** 새 BE-008 테스트 32개 포함. PostgreSQL Testcontainers와 실제 임시 HTTP 서버로 401, 조회→확인→재조회·저장 이력을 확인했다. 기존 migration 업그레이드/재실행·checksum 보존도 검증했다. 공통 parity 46개 일치 및 diff 검증 통과. 이 숫자는 이전 업무 테스트 기록이 아니다.
- 독립 리뷰의 은행 원본 중복 근거/NULL 결정 상태 제약/헤더 오류 계약 문제를 수정했다. 큰 금액의 1원 초과 입금을 비율 반올림 전에 거절하는 회귀 검증도 포함한다.
- **실제 공개 연동은 미완료:** 마지막 확인한 `origin/Develop ec1e3f6`에는 AUTH-I01이 구현되어 있지만 Gateway BusinessAccess의 공개 business/store ID를 Financial InternalContext의 숫자 ID로 전달할 계약이 없다. 관련 Auth/Gateway 원격 추적 브랜치와 기존 418 로컬 코드에서도 해당 매핑을 찾지 못했다. 신규 공개 라우트·정산 가정 확인 UI·승인 가정을 고정할 Twin 생성/AI 소비 연결이 남았다. 실제 Toss/SSAFY 수집 데이터로 실행한 검증은 아니다.
- 최신 Develop은 출발점보다 10개 커밋 앞서 있다. 추가 변경은 Auth 프론트 세션/Simulation 쪽이며 Financial 변경과 별개다. 최신 Develop을 이 브랜치에 병합한 검증으로 보고하지 않는다.
- 관련 요구사항·통합 정의서·내부 계약·Import 안내·계산 정책·연동 매핑/차단 요인·ERD/소유 배분을 함께 갱신했다. 고정 아키텍처와 프론트/프로토타입은 변경하지 않았다. 새 이벤트를 발행하지 않아 Event 계약도 변경하지 않았다. SSAFY 첨부 명세 원본과 기존 파일 어댑터는 유지했다.
- 기존 418 루트 작업은 HEAD·20개 status 항목·보존 파일 20개 해시가 일치한다. 무관한 `docs/api-spec/endpoints/ai.zip` 해시도 일치한다.

다음 연결 순서: 사업장/매장 공개 ID → 내부 ID 전달 계약을 정리하고 Gateway 공개 경로를 구현한 뒤, 기존 화면 스타일의 확인/수정/보류를 연결한다. Twin 생성자는 승인 가정 버전을 고정해 미래 매출의 EXPECTED 계산에 소비한다. 그 전까지 BE-008 전체 통합 또는 Jira Done으로 표시하지 않는다.
## 2026-09-14 · S15P21A308-236 / BE-007 Develop 충돌 해소

최초 발행 `4379bf0` 이후 사용자가 충돌 해결을 요청했다. 최신 fetch한 Develop `66cb28f`를
기존 236 브랜치에 로컬 병합했다. BE-043과 본인인증·마이페이지 변경이 포함되며, 충돌은
이 문서의 상단 기록 한 곳이다. 아래 236·286 기록을 모두 보존하고 당시 검증·발행 상태는
과거 이력으로 유지한다. 기능 코드에는 수동 병합 수정이 없다.
실제 POS 업로드·Gateway·프론트 연결의 남은 의존성은 그대로이며 원격 MR 자체는 병합하지 않는다.

**12:38 KST 이번 직접 검증: 전체 백엔드 428 suites·2,730개, 실패/오류/생략 0,
Financial JAR 빌드 성공(3분 24초).** `test :financial-service:bootJar --rerun-tasks --continue`를
Java 21 및 기존 UTF-8 컴파일 init script로 실행했다. 공통 parity 46개와 Develop 대비 diff
공백 검사도 통과했다. Develop의 Auth 파일에 있던 CRLF는 동일 Git blob으로 보존했다.
프론트 테스트·공개 HTTP E2E·실제 POS 업로드는 이번 검증에 포함하지 않는다.
원래 418 폴더의 HEAD·상태 20개·파일 해시와 ai.zip을 보존했다. 후속 발행 SHA는 Git 이력과
외부 MR 인계 파일에 남기며, 아래 미병합·미발행 설명은 각 기록 당시의 상태다.

## 2026-09-14 · S15P21A308-236 / BE-007 표준 POS 파일 저장

> 후속 커밋·푸시 요청을 받았다. 발행 전 fetch한 Develop은 BE-043이 병합된 `1d392ce`다.
> 이 브랜치의 출발점 `3c5a776`보다 2개 커밋 앞서며 기능 코드 변경은 겹치지 않는다.
> 이 문서의 상단 상태 기록은 병합 충돌이 예상된다. 236 변경만 발행하며 최신 Develop 포함
> 또는 충돌 해결 완료로 보고하지 않는다. 로컬 merge/rebase와 MR 생성/병합은 하지 않는다.
> 아래 미커밋·미푸시 표기는 구현 당시의 상태이며 실제 발행 SHA는 Git 이력과 인계 파일을 따른다.

사용자가 인계받은 236 / BE-007, 239 / BE-008, 240 / BE-009를 포함한 다음 업무를 요청했고,
표준 POS 파일 경로 우선 진행을 승인했다. 실제 Jira의 세 업무 담당은 박재명이다.
최신 Develop `3c5a776`에서 승인된 기존 worktree에
`feature/be-pos-standard-import-S15P21A308-236`을 만들었다. 기존 286 브랜치는 보존한다.

- 기존 StandardPosFileParser를 재사용해 원본 행 추적, 중복 헤더·깨진 CSV·음수 주문·잘못된
  영업 여부·차감 오버플로 검증을 보완했다. 확정된 표준 CSV 선택 열 기본값은 유지한다.
- Financial 내부 서비스는 등록된 POS_SALES 파일의 사업장·단일 매장·연결/실행 상태와
  원본 SHA-256을 검증한다. 20 MiB/10,000행 상한을 적용하고 과다 행 파일은 정규화 전에 차단한다.
- 오류 없는 파일의 source_record와 pos_daily_sales를 한 트랜잭션으로 저장한다.
  동일 일별 값은 최초 원본 참조를 유지하고, 다른 값은 덮어쓰지 않고 전체 롤백한다.
  DataSource 잠금과 기존 UNIQUE로 동시 재처리를 방어한다.
- POS 매출을 cash_flow_event로 생성하지 않는다. 미제공 발생 시각·상품 내역은 NULL이며
  provider/is_mock/seed_version과 기존 데이터는 보존한다.

**내부 저장 구현이며 실제 업로드·프론트 연동 완료가 아니다.** BE-010의 Object Storage 업로드,
import_file 준비/실행 상태 전이·정상 행 선택 처리가 남아 있다. IMP는 JSON Content-Type과
Binary Part 계약 불일치 및 공개 Gateway 경로가 남아 있고, POS는 설치 진위·사업장 소유
매칭 계약이 차단 상태다. UI를 변경하거나 내부 경로로 우회하지 않았다.
S3 실제 업로드·Toss 실호출·Job/Twin 갱신은 이번 DB 테스트로 검증하지 않는다.

[236 Spec 및 검증 기록](specs/2026-09-14-pos-standard-import-be007.md)을 따른다.
**10:53 KST 직접 실행: Financial 185 suites·1,175개, 실패/오류/생략 0,
bootJar 성공(3분 18초).** 신규 PostgreSQL 19개·파서 안전성 9개를 포함한다.
독립 리뷰의 과다 행 파일 처리 지적을 재현·수정한 뒤 전체를 다시 실행한 결과다.
고정 아키텍처·ERD/Migration·Event·UI는 변경하지 않았다. IMP/원본 매핑 문서에 내부 구현과
호출자 경계를 기록했으며 HTTP REVIEW는 유지한다. 이번 작업의 커밋·푸시·MR·Jira 상태 변경,
공유/운영 DB 적용은 없다. 원래 418 폴더의 HEAD·상태 20개·파일 해시와 ai.zip은 보존했다.

## 2026-09-14 · S15P21A308-286 / BE-043 시나리오 생명주기

> 후속 커밋·푸시 승인: 실제 연동 선행을 최신 `origin/Develop e744f8e`에서 재확인했다.
> RES REVIEW·공개 Gateway 경로·Worker의 ScenarioVersion 연결은 여전히 미완료다.
> 새 Develop 28개 커밋과 이번 변경 경로는 겹치지 않는다. 출발점 `b85f807`의 286 변경만
> 발행하며 merge/rebase·MR 생성/병합은 하지 않는다. 아래 미발행 표기는 구현 당시 기록이다.
> **09:54 KST 발행 전 직접 재검증: 전체 409 suites·2,494개, 실패/오류/생략 0,
> Simulation 빌드 성공(3분 8초), 공통 parity 통과.** 최신 Develop을 합친 검증과 구분한다.

사용자 요청으로 최신 Develop `b85f807`에서 승인된 기존 worktree에
`feature/be-scenario-lifecycle-S15P21A308-286`을 만들었다. 실제 Jira 담당은 박재명이며
Sprint 4다. 기존 277 / BE-029, 285 / BE-038을 재사용한다.

- DRAFT의 현재 입력 버전/Twin과 일치하는 성공한 FINAL 결과만 SAVED_SNAPSHOT으로 저장한다.
  계산 당시 입력·카드·가정·Run·Result를 보존하고 표시명과 저장 시각을 기록한다.
- SAVED 활성화는 사업장 단위 DB 잠금과 기존 ACTIVE 부분 UNIQUE를 사용한다.
  매장이 달라도 ACTIVE는 하나이며 이전 ACTIVE 해제와 새 활성화가 함께 커밋/롤백된다.
  SAVED 보관, 미허용 전환 차단, 삭제/scope/버전 충돌 검증을 포함한다.
- 기존 eval_ 정의를 다섯 서비스 PublicId에 동일하게 추가했다. 새 DDL·Event·고정 아키텍처·UI
  변경은 없다. 기존 저장 조회는 Job을 만들지 않으며 활성화도 자동 동의나 재평가 접수가 아니다.
- RES-01~03의 REVIEW·공개 Snapshot/버전/동의 계약과 Gateway adapter가 남아 있다.
  현재 Worker의 Run에는 ScenarioVersion FK가 없어 실제 결과가 저장 검증에서 거절된다.
  Job/Run → 계산한 입력 버전의 연결도 통합 선행이다. 검증을 약화해 우회하지 않는다.
  내부 저장을 공개 API·프론트 연동 완료 또는 Jira Done으로 보고하지 않는다.

**09:44 KST 직접 실행: 전체 백엔드 409 suites·2,493개, 실패/오류/생략 0,
Simulation JAR 빌드 성공(3분 42초).** 생명주기 PostgreSQL 23개를 포함하며
공통 복제 parity 검사도 통과했다. 독립 코드 리뷰에서 내부 구현의 수정 필요 결함은 없었다.
전체 실행 후 제품 코드 변경 없이 NULL 입력 버전 결과 거절 사례를 추가했다.
**09:47 KST 생명주기 24개 추가 실행도 실패/오류/생략 0으로 통과했다(21초).**
구현·검증 상세는 [286 Spec](specs/2026-09-14-scenario-lifecycle-be043.md)을 따른다.

사전 검증 때 Docker Engine 시작이 기존 dockerInference 임시 소켓 접근 오류로 실패했다.
종료된 Docker의 확인된 두 소켓 폴더를 `.stale.be286-20260914`로 보존하고 재생성한 뒤
Engine 29.6.2에서 테스트를 실행했다. 이미지·볼륨·설정 초기화나 제품 오류 영구 수정을 뜻하지 않는다.
원래 418 폴더의 HEAD·상태 20개·파일 해시와 ai.zip은 기존 보존 기록과 같다.
이번 작업의 커밋·푸시·MR·Jira 상태 변경·공유 DB 적용은 하지 않았다.

## 2026-09-11 · S15P21A308-423 / NFR-026 PublicId Pipeline 실패 수정

사용자가 병합 Pipeline 진단 후 수정을 요청했다. 최신 fetch한 Develop `9406e6e`에서
승인된 기존 worktree에 `fix/infra-public-id-registry-parity-S15P21A308-423`을 만들었다.
277 / BE-029의 `effect_`가 Simulation에만 있어 277·279·285의 원격 parity Job이 실패했으며,
278 Pipeline은 취소였다. 기존 285 브랜치와 원래 폴더의 418 변경·ai.zip은 보존한다.

다섯 서비스 PublicId의 기존 접두어 22개를 동일하게 맞췄다. `effect_`·`av_`뿐 아니라 Auth의
`prt_`·`rt_`도 보존하고, 생성/파싱·기존 ID·DB 길이·서비스 경계는 유지한다. PublicId에 한해
parity 검사를 Auth·Gateway·Notification까지 확장했으며 검사 스크립트 변경만으로도 CI가
해당 검사를 실행한다. API 공통규약 §5의 접두어와 토큰 저장 행 ID 설명을 보완했다.

이번 직접 실행은 **Backend 386 suites·2,327개 테스트(실패/오류/생략 0), 3분 31초**다
(20:30 KST). parity 46건 일치, 외부 복사본의 변조/누락 등 14가지 검증, API 타입 재생성 일치,
CI YAML·설정 변경 범위와 `git diff --check`도 확인했다.
[수정·검증 기록](reviews/PUBLIC_ID_PARITY_FIX_2026-09-11.md)을 따른다.
UI·새 HTTP API·고정 아키텍처·DB/Event·과거 Spec은 변경하지 않았다. 커밋·푸시·MR·원격
Pipeline 재실행·Jira 상태/담당자 변경은 구현 검증 시점에 수행하지 않았다.

후속으로 사용자가 이번 423 변경의 커밋·푸시를 승인했다. 발행 전 fetch한 Develop은
여전히 `9406e6e`이며 테스트한 다섯 PublicId·검사 스크립트가 검증 당시 복사본과 동일하다.
parity와 diff 검사를 다시 확인하고 이번 파일만 발행한다. 실제 커밋·원격 SHA는 Git 이력을
따르며 MR 생성·병합과 원격 Pipeline 복구 완료는 이번 발행 범위에 포함하지 않는다.

> 2026-09-11 · S15P21A308-285 / BE-038 MR 충돌 해소: 최초 푸시 `937449c` 이후 Develop에
> 277·278·279와 AI 후속 수정이 병합돼 기준이 `9bab663`으로 바뀌었다. 충돌은 이 문서의
> 상단 기록 한 곳이며 285·279·278 기록을 모두 보존한다. 사용자가 285로의 로컬 병합과
> 후속 커밋·푸시를 승인했다. 승인 전 병합 후보에서 직접 **170 suites·907개 테스트,
> 실패/오류/생략 0, JAR 빌드 통과(18:11 KST, 2분 12초)**를 확인했다. 승인 후 실제 병합의
> 코드·테스트·설정은 해당 후보와 Git blob 기준으로 같고 문서 해결본도 동일함을 확인했다.
> 승인 후 전체 테스트를 중복 실행하지 않았으며 이 기록만 추가한다. 공개 API·FE 연결은
> 여전히 미완료다. 원래 폴더의 418 변경·ai.zip을 보존하며 원격 MR 자체는 병합하지 않는다.

> 2026-09-11 17:34 KST · S15P21A308-285 / BE-038 발행 준비: 사용자가 현재 변경의
> 커밋·푸시를 별도로 승인했다. 새로 fetch한 Develop은 `cbc7fb1`이며 현재 브랜치에 포함돼 있다.
> 이번 요청에서 Simulation 전체 테스트와 JAR 빌드를 다시 실행해 **166 suites·845개 테스트,
> 실패/오류/생략 0, BUILD SUCCESSFUL(1분 45초)**을 확인했다. 공개 SCN/Gateway 및
> FE·실제 HTTP 연결은 미완료이므로 Draft MR 제목과 본문을 준비한다. MR 생성·병합,
> Jira 수동 상태 변경과 공유 DB 적용은 포함하지 않는다. 실제 커밋·원격 SHA는 Git 이력과
> 외부 MR 인계 파일을 따른다. 아래 미커밋 표기는 구현 당시 기록이다.

## 2026-09-11 · S15P21A308-285 / BE-038 저장 시나리오 Snapshot

사용자가 다음 담당 업무와 277 수정본의 로컬 병합을 승인했다. 실제 Jira 285는
`jaemyungp47` 담당 To Do·Sprint 4로 확인했다. 승인된 기존 worktree에서
`feature/be-scenario-storage-S15P21A308-285`를 Develop `cbc7fb1` 기준으로 만들고
277 `5f6a07f`를 병합했다(`cf3e946`). 278·279 원래 브랜치와 원래 폴더의 418 작업은 보존했다.

[285 Spec](specs/2026-09-11-scenario-storage-be038.md)의 내부 생성·조회·이름 변경·복제·삭제를
구현했다(FR-RES-006·007·010·016, FR-SCN-020·030, BR-034). 사업장·매장 scope로 격리하고,
DRAFT 이름 변경은 버전 비교·행 잠금·새 Snapshot으로 처리한다. SAVED/ACTIVE 복제는 새 DRAFT와
새 카드/효과 ID를 만들며 명시적 검색 제약 참조도 새 카드로 연결한다. 원본 입력·정책·숫자 정밀도와
과거 결과는 보존한다. V11의 삭제 표시로 목록·상세·카드·AI 계획 조회를 숨기고 ACTIVE 삭제는 거절한다.
버전 당시 이름/전망 기간을 보관하되 기존 미기록 값은 역추정하지 않는다. 생성은 검증된 호출자의
Auth scope·Twin 참조를 전제로 하며 내부 타입 자체는 인증 구현이 아니다.

**공개 API·프론트 통합은 미완료다.** AUTH-I01은 Develop에 READY 구현이 있다. 남은 것은
REVIEW SCN의 생성 멱등성/초안 제한/검증된 Twin 선택, 전체 v6 입력 복원·ETag,
복제 응답 불명 복구의 합의와 Gateway adapter다. 내부 PK/저장 타입을 공개 DTO로 노출하거나
프론트에서 Private API를 직접 호출하지 않는다. 상태 전환은 286 / BE-043 후속 범위다.

Migration·복제 독립성·검색 제약 참조·구형 이름 보존·삭제/AI 접근·과거 결과 유지 테스트를 추가했다.
이번 최종 직접 실행(17:23 KST)은 **166 suites·845개 테스트, 실패/오류/생략 0, JAR 빌드 통과**다.
실행 명령과 실패·리뷰 보완 이력은 [285 검증 기록](specs/2026-09-11-scenario-storage-be038.md#검증-기록)을 따른다.
ERD·schema ownership·SCN 구현 상태·도메인 README를 맞추고 요구사항 문서의 BE-038 담당자/Sprint를
실제 Jira와 정렬했다. 요구사항 의미·고정 아키텍처·Event·UI는 유지한다. docs에 활성 Excel 파일은 없다.
승인된 로컬 병합 외 새 기능 커밋·푸시·MR·Jira 상태 변경·공유 DB 적용은 수행하지 않았다.
## 2026-09-11 · S15P21A308-279 / BE-031 커밋·푸시 준비

사용자가 278·279의 커밋·푸시를 요청했다. 기존 279 미커밋 입력 검증을 보존하고,
277 수정본 `5f6a07f`와 Develop `cbc7fb1`의 변경을 함께 반영한다. 카드 ID Migration은
V10이며 Develop의 결과 저장 V8·Job 정정 V9와 SQL 내용을 유지한다. V8 중복과 두 테스트
충돌을 재발시키지 않도록 이미 검증된 277 수정본을 재사용했다(FR-SCN-020·030, BR-034·047).
이번 확인에서 AUTH-I01은 Develop의 READY 구현이며, 아래 미병합 설명은 이전 확인 이력이다.
공개 CARD/SCN은 REVIEW이고 Gateway 경로가 없어 FE·실제 HTTP 연결은 아직 남아 있다.
입력 점검이 비어 있어도 실행 허가·Twin 분모·원가 중복 확인 완료로 간주하지 않는다.
이번 발행 검증은 [279 Spec](specs/2026-09-11-card-validation-be031.md#커밋푸시-전-최신화--2026-09-11)을 따른다.
이번 최종 실행은 **165 suites·848개 테스트(실패/오류/생략 0)·JAR 빌드 통과**다(16:28 KST).
UI·고정 아키텍처·이벤트 계약·기존 418 작업과 ai.zip을 유지하며 MR 생성/병합은 수행하지 않는다.
실제 커밋·푸시 결과는 Git 이력과 MR 인계 파일을 따른다.

## 2026-09-11 · S15P21A308-279 / BE-031 실행 전 입력 검증

사용자가 다음 담당 업무와 **277 로컬 병합 후 진행**을 승인했다. 실제 Jira 279는
`jaemyungp47` 담당 To Do로 확인했으며 상태는 변경하지 않았다. 승인된 기존 worktree의
`feature/be-card-validation-S15P21A308-279`에서 Develop `3ab405f`와 277 `adfaaa7`을
로컬 병합했다(`47f9834`). 278 `8651d25`의 프리셋 구현은 원래 브랜치에 보존한다.

[279 Spec](specs/2026-09-11-card-validation-be031.md)의 내부 입력 점검을 구현했다
(FR-SCN-004·009·014·017·020·023·030, BR-034·047). 저장 카드 Snapshot에서 활성 입력의
누락/확인, 회차 중복·겹침과 12개월 초과, FIRST/EACH_EXECUTION 상대 기간을 검사한다.
미완성 초안 저장과 원본 입력은 보존한다. 사업장·매장 scope/예상 버전 확인 후 문제 필드를
읽기 전용으로 반환하며, 구형 여부는 혼합 Snapshot을 고려해 카드 ID별로 명시한다.
구형 허용 범위를 임의로 새 목록으로 변환하지 않는다. 새로운 READY/실행 허가/Job을 발급하지 않는다.

**실제 프론트 연결은 아직 불가하다.** 최종 fetch의 Develop은 `3ab405f`이며 302/FE-012
카드 화면이 포함되어 있다. Gateway에는 공개 CARD/SCN 경로가 없고 계약은 REVIEW다.
333 `ffc9e25`에는 AUTH-I01 READY와 권한 조회 구현이 있으나 Develop에는 미병합이다.
과거 아래 기록의 “AUTH-I01 미작성”은 당시 상태이며 현재 모든 브랜치의 상태를 뜻하지 않는다.
공개 DTO/권한/Gateway 통합, 고정 Twin 분모·원가 중복 확인·Engine 접수 연결이 남아 있으므로
BE-031 전체/API 통합 완료로 처리하지 않는다. 분할 결제의 실제 지급 달력도 Engine 후속 범위다.

변경 전 테스트는 Docker 초기화 오류로 실패했다. 시작 시 기존 `dockerInference` stale 소켓
오류의 재발을 로그에서 확인했고, Docker 종료 후 두 임시 소켓 폴더만 `.stale.be279-20260911`로
백업·재생성했다. 이미지·볼륨·설정은 유지했다. 엔진 29.6.2와 기존 컨테이너 4개 healthy를 확인했다.
이는 이번 실행 환경 복구이며 Docker 제품 오류의 영구 수정으로 보고하지 않는다.

최종 `:simulation-service:test :simulation-service:bootJar --rerun-tasks --continue`에서
**145개 suite·735개 테스트(실패/오류/생략 0), JAR 빌드 성공(1분 54초)**을 직접 확인했다.
리뷰 보완 이후의 새 실행 결과이며 `git diff --check`도 통과했다. FE·실제 HTTP 검증은 미실행이다.
상세는 [Spec의 검증 기록](specs/2026-09-11-card-validation-be031.md#검증-기록)에 남겼다.
UI·고정 아키텍처·DB/Event 계약은 유지하고, 도메인 README·API 오류/초안 설명·Spec을 맞췄다.
원래 폴더의 418 미커밋 변경과 `ai.zip`은 그대로 보존했다. 승인된 로컬 병합 외 신규 기능
커밋·푸시·MR 생성/병합·공유 DB 적용은 수행하지 않았다.

## 2026-09-11 · S15P21A308-277 / BE-029 MR 충돌 해소

사용자가 기존 277 MR을 충돌 없이 수정하도록 요청했다. source `adfaaa7`과 최신 Develop
`0b2d731` 사이에서 마이그레이션 테스트 두 파일의 충돌 및 V8 중복을 확인했다.
카드 ID Migration을 V10으로 이동하고 Develop의 결과 저장 V8·Job 컬럼명 정정 V9를 유지했다.
기존 SQL 내용·ID 유일성 범위·카드 저장 동작은 바꾸지 않는다(FR-SCN-020, FR-RES-010, BR-034·047).

카드 ID 테스트는 V9 상태에서 V10 한 건이 기존 행·PK/FK·V1~V9 checksum을 보존하는지 검사한다.
V7 메타데이터 테스트는 V6→V7에 고정하고 전체 업그레이드 테스트는 V1→V10을 검증한다.
직접 실행한 전체 Simulation 검증에서 **159개 suite·797개 테스트(실패/오류/생략 0)와
JAR 빌드 성공(1분 46초)**을 확인했다. 이전 브랜치의 테스트 기록과 구분하며 FE/실제 HTTP 검증은 없다.
구현·검증 상세는 [충돌 해소 기록](specs/2026-09-11-card-crud-merge-conflict-be029.md)에 남긴다.

279 미커밋 구현과 원래 폴더의 418 변경·ai.zip을 보존하도록 임시 소스 복사본에서 수정·검증한다.
이번 대상은 기존 277 MR source 브랜치이며 Develop 직접 푸시·MR 병합·공유 DB 적용은 포함하지 않는다.
UI·고정 아키텍처·Engine·공개 API 동작 및 ERD의 제약 정의는 유지한다.

최신 Develop에는 이제 사업장 권한 조회 AUTH-I01과 Gateway Ownership 구현이 포함돼 있다.
아래의 “AUTH-I01 미작성”은 과거 기록이며 현재 상태를 뜻하지 않는다. 공개 CARD/SCN 계약과
경로·전체 프리셋/입력 변환은 후속이므로 이번 충돌 해소를 카드 실제 API 연결 완료로 처리하지 않는다.

> 2026-09-10 S15P21A308-277 / BE-029 발행 준비: 사용자가 프론트 연동이 불가능하면 현재 변경을
> 커밋·푸시하도록 승인했다. 원격을 다시 확인한 Develop은 `0312796`, 228은 `eb4b294`이며
> AUTH-I01·Ownership·공개 CARD/SCN 경로가 아직 준비되지 않아 실제 연결은 막혀 있다.
> 이번 발행 준비에서 Simulation 전체 115개 suite·545개 테스트(실패/오류/생략 0)와 JAR 빌드를
> 다시 실행해 통과했다(1분 47초). FE·실제 HTTP 검증은 실행하지 않았다.
> 발행 대상은 277 내부 CRUD 변경뿐이며 원래 폴더의 418 변경·ai.zip은 보존한다.
> MR 생성·병합·Jira 상태 변경은 포함하지 않는다. 실제 커밋·원격 SHA는 Git 이력과 MR 인계 파일을
> 따른다. 아래 미커밋 표기는 구현 당시 기록이며 공개 API·BE-029 전체 인수 완료를 뜻하지 않는다.

## 2026-09-10 · S15P21A308-277 / BE-029 내부 카드 CRUD — 로컬 구현

사용자가 다음 담당 업무를 요청해 Jira 실제 담당자가 `jaemyungp47`인 277/BE-029를 선택했다.
기존 승인 worktree에서 `feature/be-card-crud-S15P21A308-277`을 만들었다.
이후 사용자에게 276/BE-028의 Develop 병합 소식을 받고 fetch하여 `0312796`과
`a361bd1` 포함을 확인했으며 277 브랜치를 해당 Develop까지 fast-forward했다.

사용자가 [277 설계 Spec](specs/2026-09-10-card-crud-be029.md)의 내부 CRUD 구현을 승인했다.
V8에서 카드/효과 ID의 유일성 범위를 버전/부모 카드로 조정하고 같은 논리 ID로 새 버전에
값을 복사한다. 내부 DRAFT 카드 추가·수정·삭제·잠금·비활성·사용자 확인과 현재/과거 조회를
구현했다. 효과·실행 월 메타데이터·정책·검색 제약·과거 Job/Result 참조를 보존한다.
동시 수정은 하나만 반영하고 이전 예상 버전은 충돌 처리하며 저장 중 실패는 전부 롤백한다.

최종 `:simulation-service:test :simulation-service:bootJar --rerun-tasks`에서 직접
**115개 suite·545개 테스트, 실패/오류/생략 0 및 JAR 빌드 성공**을 확인했다.
금액/비율·null/0·기간/결제/반복 조건·부모 범위·동시성·과거 값 보존을 검증했다.
기존 Java deprecated/JVM class sharing 경고는 유지된다. 이전 276 테스트 기록과 구분한다.

최종 fetch의 Develop은 `0312796`, 새 228은 `eb4b294`이며 AUTH-I01·Ownership은 여전히 미작성/골격이다.
공개 CARD/SCN 계약·생성 멱등성·초안/프리셋 변환·333/410/418의 권한/Gateway 경로가 남아
실제 FE 연결은 수행하지 못했다. 이는 내부 저장 증분이며 BE-029 전체/API 통합 완료가 아니다.
ERD·저장 매핑·소유권·도메인 README와 CARD-04 비활성 필드 오기를 정리했고 UI·고정 아키텍처는 유지했다.
공유 DB 적용, 신규 기능 커밋·푸시·MR·Jira 상태 변경은 없다. 원래 폴더의 418 변경·ai.zip을 보존한다.

> 2026-09-10 S15P21A308-276 / BE-028 발행 준비: 아래 구현·연동 확인 이후 사용자가 현재 변경의
> 커밋·푸시를 별도로 승인했다. 새로 확인한 Develop은 `78d2db2`, 작업 기준은 `e3ef1e7`이며
> 후속 6개 커밋의 로컬 병합은 하지 않았다. 이번 준비에서 Backend 486개·FE 360개 테스트,
> 타입 검사·린트·JAR/FE 빌드를 다시 통과했다. 실제 API 연동·BE-028 전체 인수는 남아 있다.
> 원래 폴더의 418 변경·ai.zip·로컬 하네스는 발행에서 제외한다. MR 생성·병합은 포함하지 않으며
> 실제 커밋·원격 SHA는 Git 이력과 MR 인계 파일을 따른다. 아래 미커밋 표기는 각 구현 시점의 기록이다.

## 2026-09-10 · S15P21A308-276·277·285 / BE-028·029·038 실제 연동 후속 확인

사용자가 API 구현 시 대응 프론트가 있으면 실제 연결까지 같은 작업에서 수행하도록 지시했다.
현재 카드 작업에도 적용하며 공유 하네스와 기존 로컬 AGENTS에 기록했다(FR-SCN-007·020, BR-034).
새로 fetch한 Develop은 `78d2db2`, 작업 HEAD는 `e3ef1e7`이다. 임의 병합/브랜치 이동은 없다.

Jira와 현재 원격 브랜치 코드를 직접 확인한 결과, **333/BE-002-3은 최주연 담당 To Do,
410/AUTH-I01은 미배정 To Do**이며 사업장 권한 계약·구현을 찾지 못했다. 277/BE-029와
285/BE-038도 `jaemyungp47` 담당 To Do다. 최신 Develop의 Simulation 카드/시나리오와
Auth 사업장·Gateway 권한 폴더는 골격 상태이며 CARD/SCN 계약은 REVIEW다.
원격 302/FE-012의 카드 라이브러리 작업은 재사용 대상으로 확인했으며 임의 병합/재구현하지 않았다.

독립적으로 진행 가능한 공통 FE 전송의 헤더 누락·204 JSON 파싱 문제를 수정하고
ETag/Location 접근과 안전한 오류 처리를 보완했다. 직접 **29개 파일·360개 테스트,
타입 검사·린트·빌드·diff 검사**를 통과했다. 기존 청크 크기 경고는 남는다.
이는 Fetch 경계 테스트이며 **실제 카드/초안 API 연동 완료가 아니다.** 앞선 Backend 486개 검증은
이전 저장 기반 작업의 결과이며 이번에는 재실행하지 않았다.

실제 연결에는 333/410의 권한 조회, 276/277/285의 카드·초안 API 및 418의 공개 경로가 필요하다.
계약·구현 확인 근거와 남은 인수 범위는 [연동 후속 Spec](specs/2026-09-10-card-api-integration-followup.md)을 따른다.
UI·고정 아키텍처·앞선 V7 작업과 원래 폴더의 418/ai.zip은 보존했으며 커밋·푸시는 하지 않았다.

## 2026-09-11 · S15P21A308-278 / BE-030 MR 검토 보완·발행 준비

사용자가 278·279의 검토 사항을 반영한 커밋·푸시를 요청했다. 278은 원격 `8651d25`와
최신 Develop `cbc7fb1`을 기준으로, 사용자 정의 나비효과의 켜짐을 필수 정의와 분리했다.
직접 효과는 처음 꺼져 있어도 필수 입력 검사를 우회하지 못하며, 효과 없는 사용자 정의
카드는 보존하되 입력 미완성으로 반환한다(FR-SCN-004·013·014, BR-034).
신규 세 회귀 사례의 실패를 확인한 뒤 수정했다. 현재 상세와 발행 검증은
[278 후속 Spec](specs/2026-09-11-card-presets-validation-fix-be030.md)을 따른다.
이번 최종 실행은 **163 suites·819개 테스트(실패/오류/생략 0)·JAR 빌드 통과**다(16:24 KST).
기존 278 이력은 아래에 보존했다. 별도 277/279 상태 추가와 충돌하지 않도록 관련 저장 기반 앞에 배치한다.

AUTH-I01은 Develop에 READY로 병합됐지만 공개 CARD/SCN 계약은 REVIEW이며 Gateway 경로가 없다.
실제 API·FE 연결과 BE-030 전체 인수는 후속이다. UI·고정 아키텍처·DB/Event·원본 418 작업은 유지한다.
이 기록은 발행 준비 상태이며 실제 커밋·푸시 결과는 Git 이력과 MR 인계 파일을 따른다.

> 2026-09-10 S15P21A308-278 / BE-030 발행 준비: 사용자가 현재 변경의 커밋·푸시를 별도로 승인했다.
> 새로 fetch한 Develop과 작업 기준은 모두 `0312796`이며 추가 병합은 없다. 이번 발행 준비에서
> 23:54 KST에 전체 Simulation **114개 suite·533개 테스트(실패/오류/건너뜀 0)·JAR 빌드**를 다시 통과했다.
> 공개 API/FE 연동은 남아 있어 Draft MR 인계로 준비한다. MR 생성·병합은 승인 범위에 포함하지 않는다.
> 아래 미커밋 표기는 각 구현/복구 시점의 기록이며 실제 발행 SHA는 Git 이력과 MR 인계 파일을 따른다.

## 2026-09-10 · S15P21A308-278 / BE-030 프리셋·직접 입력 — 내부 구현·DB 검증 완료

사용자가 다음 담당 업무를 요청해 Jira의 278/BE-030(실제 Assignee `jaemyungp47`, To Do)을 확인했다.
기존 승인 worktree에서 최신 Develop `0312796` 기반 `feature/be-card-presets-S15P21A308-278`을 만들었다.
277/BE-029 `adfaaa7`은 원격 브랜치에 있고 아직 Develop에는 없다. 선행 276/BE-028은 병합됐다.
첫 카탈로그 증분은 277 저장 코드와 독립적으로 준비하며 다른 브랜치를 병합하지 않았다.

[278 설계안](specs/2026-09-10-card-presets-be030.md)에 최종 원본 26개/6분류와
302/FE-012 `3fd9556`의 기존 표시 모델·업종별 20개 초안·단위/효과 변환 차이를 기록했다.
사용자가 `ㅇㅇ`로 기본 26개 내부 카탈로그·직접 입력 정의와 불변성/미완성 검증 범위를 승인했다.
미합의 효과 유형을 실행 가능한 입력으로 만들거나 기존 UI를 다시 구현하지 않는다.

CARD-01은 전역 Bearer 조회라 AUTH-I01 사업장 권한과 분리할 수 있으나 공개 계약은 REVIEW이고
실제 CARD-01 Gateway 경로는 없다. 카드 저장은 277·285 및 333/410/418의 권한 경로가 필요하다.
공개 조회와 저장의 선행 조건을 구분했다(FR-SCN-007·010~014·021·029, BR-034·042·047).
불변 카탈로그, 카테고리/제목 필터, 새 선택/직접 입력, 미입력·오류·검토 사유 구분을 구현했다.
필수 입력 비활성화·정의 교체 우회와 사용자 정의 효과 조합을 보완하고 예시 숫자를 정성 안내에서 제거했다.
단위 누락은 미입력으로 반환하고, 사용자 정의 효과도 생성·검증의 공통 의미 규칙을 적용한다.
처음 전체 재실행은 114개 suite·492개 중 112개가 Docker 초기화/후속 context 오류로 실패했다.
이후 사용자의 Docker 복구 요청으로 접근 불가능한 기존 런타임 소켓 폴더 두 곳을 백업·재생성했다.
Docker Desktop 4.83.0 / Linux Engine 29.6.2가 시작됐고 기존 4개 서비스가 healthy임을 확인했다.
복구 후 23:43 KST에 전체 테스트·JAR 빌드를 직접 재실행해 **114개 suite·533개 테스트,
실패·오류·건너뜀 0개 및 빌드 성공**을 확인했다. 신규 27개와 실제 PostgreSQL 테스트를 포함한다.
Docker 데이터·볼륨·설정은 초기화하지 않았으며 [복구 근거와 범위](specs/2026-09-10-card-presets-be030.md#docker-복구-후-재검증)를 기록했다.
독립 리뷰의 결함을 수정하고 최종 재검토를 통과했다. 전체 BE-030·공개 API 연동 완료를 뜻하지 않는다.
원래 폴더의 418 변경·ai.zip·고정 아키텍처·기존 UI를 보존한다. 커밋·푸시·MR·Jira 상태 변경은 하지 않았다.

## 2026-09-10 · S15P21A308-276 / BE-028 카드 효과 저장 기반 — 로컬 구현

사용자가 인계받은 **276/BE-028, 277/BE-029, 278/BE-030, 279/BE-031, 285/BE-038,
286/BE-043, 290/BE-045**의 Jira 실제 담당자가 모두 `jaemyungp47`인 것을 확인했다.
기존 418/INF-008·NFR-011·024의 미커밋 작업을 보존하도록 사용자 승인으로 별도
`.worktrees/be-card-scenario`를 만들었다. 시작 시 fetch한 Develop `e3ef1e7`에서
`feature/be-card-effect-schema-S15P21A308-276`을 생성했으며 커밋·푸시·병합은 하지 않았다.

첫 증분은 **BE-028의 SQL 저장 기반 보완**이다(FR-SCN-020·030, BR-034·047).
Simulation 소유의 기존 카드 효과 테이블에 V7으로 역할·활성 상태·증감 방향·연산·비율 분모·범위·변경 원인·비용 연동을 위한
nullable 컬럼 9개를 추가했다. 기존 현금 방향(IN/OUT)과 증감 방향(INCREASE/DECREASE)을
분리하며 과거 행에 값을 추정해 채우지 않는다. 시작 offset의 기본값·NOT NULL을 제거해
미입력과 명시적 0을 구분한다. 기존 V1~V6와 UI·고정 아키텍처는 유지한다.

이번 변경 후 직접 `:simulation-service:test :simulation-service:bootJar`를 실행해
**107개 suite·486개 테스트, 실패·오류·건너뜀 0개 및 JAR 빌드 성공**을 확인했다.
신규 14개 테스트는 PostgreSQL 17.11 Testcontainers에서 기존 데이터·checksum 보존,
독립 효과 값·분모·활성 상태, NULL/0 구분과 SQL 제약을 검증한다. 구현 전 baseline은
106개 suite·472개였으며 최종 실행과 구분한다. 읽기 전용 독립 리뷰에서 P0~P2 결함은 발견되지 않았다.

검토 ERD·저장 매핑·소유권·[276 Spec](specs/2026-09-10-card-effect-storage-be028.md)과
[실행 계획](specs/2026-09-10-card-effect-storage-be028-plan.md)을 동기화했다.
공개 CARD/SCN 계약은 REVIEW이며 공유/운영 DB에는 적용하지 않았다. **BE-028 전체,
CRUD·JSON Schema/ORM·Snapshot 생성 서비스·Gateway 연동 완료를 뜻하지 않는다.**
다음 구현은 BE-028의 도메인/저장 adapter와 277/BE-029·279/BE-031의 카드 CRUD·검증으로
이어진다. 구형 enum 변환과 NULL 메타데이터의 실행 차단을 명시해야 하며, 나머지 인계 범위와
290/BE-045의 별도 Notification 선행 조건은 Spec에 기록했다. 원래 폴더의 418 변경과
무관한 `docs/api-spec/endpoints/ai.zip`은 그대로 보존했다.

> 2026-09-09 연결 후속: FR-DATA-002·BR-038은 **제공 가능한 과거 최대 3년(36개월) 수집**으로 변경됐다. 최근 12개월 보고서/대시보드·미래 12개월·Seed는 유지한다. 연결 시연 문구·복귀, POS 역방향 초안 차단, 보유 카드 지출 계약 미정은 [연결 기준](api-spec/connection-flow-review.md)을 따른다. FE-003(246)·FE-004(249)·FE-020(273) 관련이며 실제 수집/연동 완료를 뜻하지 않는다.

> 기준 문서: 요구사항 정의서 v1.5 및 `docs/requirements/`
>
> 상태 확인일: 2026-09-10

새로운 팀원이나 작업 세션은 이 문서를 먼저 읽고, 담당 영역의 요구사항과 계약을 확인한 뒤 작업한다.

## 2026-09-10 · S15P21A308-231 / BE-001 필수 헤더 누락 오류 보완

사용자 승인으로 Develop `e3ef1e7` 기반 별도 worktree `.worktrees/be231-missing-header`,
`fix/be-missing-header-S15P21A308-231`에서 작업했다. 원본 폴더의 418 Gateway 작업은 수정하지 않는다.
Financial·Gateway·Simulation·Notification의 `MissingRequestHeaderException` 누락을 보완해
일반 필수 입력 헤더가 빠지면 500 대신 공통 `400 VALIDATION_ERROR`를 반환한다.
Auth의 기존 매핑은 유지하고 5개 모듈 모두에 회귀 테스트 3개씩을 추가했다.
인증·내부 문맥 헤더의 기존 401, 도메인별 빈 값 검증은 변경하지 않는다.

공통 API §7·§8·§13.4의 400/401 구분을 명확히 했다. 요구사항 기능·Excel·ERD·Migration·Event·UI·
고정 아키텍처 변경은 없으며 이전 병합 Spec은 보존한다. 검증 결과와 재실행 방법은
[후속 Spec](specs/2026-09-10-missing-request-header-be001.md)을 따른다.
수정 전 8개 신규 사례에서 500을 재현했고, 수정 후 공통 오류 130개 및 전체 백엔드
1,254개 테스트가 통과했다(실패·오류·생략 0, 외부 쓰기 PoC는 실행 대상에서 제외).
최초 구현 인계 후 이번 변경의 커밋·푸시를 별도로 승인받았다. 커밋 전 fetch한 Develop
`c89e701`을 겹치는 파일 없이 fast-forward로 반영했다. 실제 Git 반영 결과와 최신 검증은
후속 Spec 및 MR 인계 파일을 따른다. MR 생성·병합·Jira 상태 변경은 수행하지 않는다.
최신화 후 전체 백엔드 **1,271개 테스트 통과**(실패·오류·생략 0)를 커밋 전에 재확인했다.

## 2026-09-10 · S15P21A308-308 / FE-019 이상 변화 버튼·폐기 화면 제거

사용자 요청으로 ‘평소와 다른 점’의 `계획에 반영`·`평소예요` 버튼 및 자연어 계획 입력·되묻기 화면을 제거했다(FR-TWIN-021·FR-ALERT-006, FR-SCN-001·004). 기존 근거·그래프·현금 영향 설명과 별도 AI 질의 메뉴는 유지한다. 옛 `#ai`·`#ask` 주소는 기존 카드 선택 안내로 복구한다. 현재 UI의 명시적 예외이며 도메인 정상 처리/카드 생성 계약 전체를 폐기하거나 실제 API 연동을 완료한 것은 아니다.

358의 `ef8fcf1`이 `64ed70d`로 Develop에 병합된 것을 fetch로 확인하고, 그 기준에서 `fix/fe-anomaly-legacy-entry-S15P21A308-308`을 만들었다. 최초 구현 이후 사용자가 이번 308 변경의 커밋·푸시를 별도로 승인했다. 커밋 전 새로 fetch한 Develop `4563eda`의 AI·백엔드 변경은 이번 수정 경로와 겹치지 않아 fast-forward로 반영했고 기존 변경 파일과 ai.zip의 해시가 유지됨을 확인했다. 기존 358 브랜치·고정 아키텍처도 보존했다. MR 생성·병합·Jira 개발 상태 직접 변경은 포함하지 않으며, 실제 Git 반영 결과는 작업 브랜치 이력과 MR 인계 파일을 따른다.

이번 변경으로 직접 실행한 검증은 **28개 파일·348개 테스트, 타입 검사·린트·빌드·diff 검사 통과**다. 커밋 전 `4563eda` 반영 후에도 테스트 348개·타입 검사·린트·빌드를 재실행해 통과했다. 구현 단계의 브라우저 확인에서는 두 버튼 제거·설명 4개 유지·옛 주소 복구와 카드 선택 이동을 확인했다. FE 화면 계약·최종 프로토타입 사용자 예외·[308 Spec](specs/2026-09-10-anomaly-legacy-entry-fe019.md)을 동기화했다. 관련 기능 정책/API/ERD/Event 변경은 없으며 358의 아래 검증·브랜치 설명은 당시 이력이다.

## 2026-09-10 · S15P21A308-358 / FE-018-1 핵심 화면 반응형·접근성

본인 담당 FE-018-1(FR-SCN-025·NFR-033)을 사용자 승인으로 진행했다. 시작 시 fetch한 Develop `7b45234`에서 `feature/fe-responsive-accessibility-S15P21A308-358`을 만들고 305·307의 병합 코드를 재사용했다. 최초 구현 이후 사용자가 이번 358 변경의 커밋·푸시를 별도로 승인했다. MR 생성·병합·Jira 개발 상태 직접 변경은 포함하지 않는다. 실제 Git 반영 결과는 이 문서를 포함한 작업 브랜치 이력과 MR 인계 파일을 따른다. 무관한 `docs/api-spec/endpoints/ai.zip`을 보존했다. 아래 305/307/273의 브랜치·테스트 문단은 각 시점의 이력이다.

- 시뮬레이션 안내·5단계·결과 없음, 저장 히스토리, 계획 대시보드의 고정 축소를 해제하고 작은 화면에서 재배열한다. 차트·타임라인·목록은 구역 안에서 스크롤하고 데스크톱의 원본 구획은 유지한다.
- 잠금·비율·선택·나비효과에 네이티브 버튼과 상태 이름, 모달의 Tab 포커스 유지·Escape·복귀를 적용했다. 방향키로 첫 실행 회차를 이동하며 undo/redo·잠금 정책을 재사용한다. 행 이동과 이동 한계 이후의 포커스 유실/강제 이동도 회귀 테스트로 교정했다.
- 기존 배치 Preview의 같은 값으로 12개월 금액 표를 제공한다. 0원 미만과 목표 미달을 문자로 구분한다. 새 계산 정책이나 서버 결과를 만들지 않는다.

이번 최종 코드에서 직접 **27개 파일·346개 테스트**, 타입 검사·린트·빌드와 diff 검사를 통과했다. 실제 320·390·768px의 핵심 9개 화면(27개 조합)에서 페이지 넘침을 검사했고, 원본과 1280×720 유형 화면을 시각 대조했다. 320px 나비효과·히스토리 관리/결과 모달과 포커스 복귀도 확인했다. 경고·검증하지 않은 브라우저/보조기술 범위는 [358 Spec](specs/2026-09-10-responsive-accessibility-fe018-1.md)에 구분한다.

마지막 fetch한 원격 Develop은 `83baba8`(331 Auth/JWT 병합)이다. **커밋 준비 기준 HEAD는 `7b45234`이며 원격 후속 30개 커밋을 임의 병합하지 않았다.** Auth Controller 추가와 별개로 최신 Gateway에 필요한 공개 SCN/CARD/RES/SIM/JOB 경로가 없어 실제 HTTP를 연결하거나 실행하지 않았다. 내부 API 직접 호출과 샘플 재계산 성공 처리도 하지 않는다. FE-018-2(359)의 로딩·실패·복구 확장과 실제 API 연결은 남아 있다.

FE 화면 계약·새 Spec·현재 상태만 동기화했다. 요구사항/통합 정의서/Excel의 정책, API payload, ERD·Event·migration은 바뀌지 않아 수정하지 않았고 고정 아키텍처는 보존했다.

커밋·푸시 준비에서 Develop `83baba8`을 다시 fetch하고 이번 수정 경로에 원격의 추가 변경이 없음을 확인했다. 346개 테스트·타입 검사·린트·빌드·diff 검사를 이 준비 세션에서도 통과했다. 브라우저 검수는 직전 구현 세션의 기록이며 재실행하지 않았다. Jira 358은 본인 담당 Task로 재확인했고 외부 상태를 직접 수정하지 않았다.

## 2026-09-10 · S15P21A308-305 / FE-021 초안 편집 상태

이번 작업은 본인 담당 FE-021(FR-SCN-015·016, FR-RES-007·008·010)이다. 시작 시 원격을 fetch해 최신 Develop `a779891`에서 `feature/fe-draft-workspace-S15P21A308-305`를 만들었다. 앞선 307의 `481ed5a`는 푸시된 별도 브랜치에 보존돼 있으며 이 작업에 임의로 병합하지 않았다. 아래 273/304의 테스트·브랜치 문단은 과거 이력이다.

최종 재확인 시 원격 Develop은 307을 병합한 `1b909c4`로 전진했다. 현재 305 HEAD는 `a779891`, 작업은 미커밋으로 보존했다. 이 상태에서 직접 실행한 검증은 **25개 파일·298개 테스트**, 타입 검사·린트·빌드 통과다. 원격 307을 포함한 통합 검증 숫자가 아니며, 이후 로컬 브랜치 동기화가 필요하다. 공개 API 구현 변화는 없었다. 기존 act/청크 경고와 브라우저 1280×720 검수·리뷰 결과는 Spec에 구분해 기록했다.

- 인스턴스별 단일 초안 store와 전체 상세 불러오기 경계를 구현했다. 사용자·사업장·매장·시나리오·버전·DRAFT·ETag·전체 입력 검증 후 교체하며, 편집 중 전환 확인·늦은 응답·조회 실패·취소를 처리한다. FE-016의 `openEditor` target과 호환되는 내부 경계이며 실제 HTTP 연결은 아니다.
- 예시 편집기의 카드 선택·금액·사용자 카드/효과 편집·기간/자동 배치·유형·배치/잠금을 단계 왕복에 보존한다. 전역 `SIM_MONEY` 수정은 제거했다. 같은 카드의 변경하지 않은 배치·잠금·효과는 다른 카드의 기간 변경으로 초기화하지 않고, 새 초안은 전체를 교체한다.
- 기존 배치 도구에서 잠금도 undo/redo에 포함하고, 배치 메모는 로컬 번호·배치·잠금·입력 기준만 보관한다. 삭제 후 번호 중복, 자동 배치 off 후 단계 왕복 유실, 반복 카드의 추천 배치 메모 복원 오류를 교정했다. 메모 삭제/복원은 최종 결과나 ACTIVE를 변경하지 않는다.
- 원본 헤더의 작은 초안 관리 버튼, 같은 모달 패턴의 이름/새 초안 확인, 서버 저장 미연동·배치 메모 보존 범위를 제공한다. 대시보드 예시 계획 수정은 실제 초안으로 불러온 것처럼 처리하거나 새 계획 생성으로 대체하지 않고 불가 사유를 표시한다.

**공개 SCN/CARD/RES 및 인증/전체 카드 편집 맥락은 미연동이다.** Gateway Controller는 health뿐이며 내부 Simulation API를 직접 호출하지 않았다. 서버 임시 저장은 비활성이고 재접속 복원 성공을 가장하지 않는다. 현재 앱은 예시 세션이며 실제 DTO/Engine 입력으로 사용하지 않는다. 기존 최종 결과 저장·ACTIVE 선택 경계는 유지한다. 검증 결과와 구체적인 남은 연결 조건은 [305 Spec](specs/2026-09-10-draft-workspace-fe021.md)에 기록한다. 최초 요청은 구현이었고 이후 사용자가 이 작업의 커밋·푸시를 별도로 승인했다. MR 생성/병합과 Jira 개발 상태 변경은 포함하지 않는다. 무관한 `docs/api-spec/endpoints/ai.zip`은 보존한다.

요구사항·통합 정의서·Excel의 정책, 고정 아키텍처·ERD·Migration·Event는 바꾸지 않는다. FE 화면 계약·API v6 편집 세션 구현 상태·새 Spec과 이 최신 상태 문단만 동기화한다.

커밋·푸시 준비에서 최신 원격 Develop `4a58a91`(307 관리 화면·417 내부 AI 배선)을 fetch해 비교했다. 작업 기준은 `a779891`이며 별도 승인 없는 로컬 merge/rebase는 하지 않았다. 이 준비 세션에서도 298개 테스트·타입 검사·린트·빌드를 다시 통과했다. 서버 HTTP·브라우저 검수는 재실행하지 않았고 이전 구현 세션 기록과 구분한다. 원격 이력의 문서 삽입 위치와 겹치지 않도록 이 최신 작업 문단을 상단에 배치했으며, 실제 병합 가능 여부·커밋/푸시 SHA는 Git 이력과 MR 인계 파일을 따른다.

## 고정 UI 기준

프론트·디자인은 사용자가 지정한 **최종 오프라인 프로토타입을 99% 그대로 따르는 방향**이다. 현재 원본·구체적 배치·필수 예외는 [최종 프로토타입 기준](PROTOTYPE_FINAL_ALIGNMENT.md)의 §0을 읽는다. 프로토타입을 단순 분위기 참고로 취급해 새 디자인을 만들지 않는다. 계산·권한·실제 데이터 처리는 요구사항/API, 서비스 경계는 아래 고정 아키텍처를 따른다.

## 고정 아키텍처와 개발 중 문서 동기화

2026-09-08 사용자 지정 기준은 [아키텍쳐_v2.html](아키텍쳐_v2.html)이다. **이 HTML은 수정하지 않고**, 서비스 경계·통신·데이터 소유 구조는 이 파일을 따른다. 개발하면서 영향을 받는 요구사항·ERD·API·Event·정책에 명확한 불일치가 있으면 함께 수정한다. 절차와 권한 경계는 [하네스의 상시 확인 규칙](harness/README.md#개발-시-항상-확인할-기준--2026-09-08-사용자-지정)을 따른다.

HTML의 브라우저 제목(v54)과 본문 제목(v53)은 다르므로 숫자만으로 최신성을 판단하지 않는다. 그림 안에서 Gateway의 Job 등록 설명과 Simulation A의 Kafka Producer 화살표가 함께 보이는 등 세부 책임이 모호한 부분은 해당 구현 시 명시적으로 정리하며, 그림이나 이미 구현된 인증·Job 경로를 임의로 다시 설계하지 않는다.

## 브랜치 상태

### FE-016 / Jira S15P21A308-307 · 저장 계획 관리 — 2026-09-10 최신 작업

사용자 `내가 할 일 다음꺼 시작해줘` 요청으로 박재명 담당 FE-016을 시작했다(FR-RES-007·010, FR-SCN-016). 시작 시 fetch한 Develop `4851dd5`에는 이전 273 작업 `b2364c5`가 병합되어 있었고, 이 기준에서 `feature/fe-saved-plan-management-S15P21A308-307`을 만들었다. 아래 273/304 기록은 당시 이력이다. 최초 구현·검증 이후 사용자가 이번 307 변경의 커밋·푸시를 별도로 승인했다. MR 생성·병합과 Jira 상태 직접 변경은 포함하지 않는다. 무관한 `docs/api-spec/endpoints/ai.zip`은 그대로 보존한다.

- 기존 히스토리 상세의 작은 관리 버튼과 PlanDialog에 이름 변경·복제·배치 편집 진입·삭제 확인을 추가했다. 목록·요약 4열·월별 일정 배치는 유지한다.
- DRAFT 이름 1~40자와 실제 ETag를 확인한다. SAVED/ACTIVE는 새 DRAFT 복제 후 편집기로 연결하며 원본·저장 결과를 보존한다. ACTIVE 삭제와 샘플 변경은 차단한다.
- 접수 후 읽기 실패는 조회만 재시도하고, 편집 진입 실패도 이미 만든 초안으로 재시도한다. 확정 버전 충돌은 입력과 이전 목록을 유지한 채 새 정보로 복구한다. 응답 유실처럼 성공 여부가 불명확한 요청은 조회 후에도 자동으로 재제출을 허용하지 않는다.
- 독립 재계산의 최신 평가를 뒤늦은 관리 조회가 덮어쓰지 않으며 오래된 결과 차단도 보존한다. 사용자·사업장·계획 이동의 늦은 응답은 폐기한다.
- **FE 연결 인터페이스/테스트 구현이며 실제 HTTP·편집기 연동 완료는 아니다.** 확인한 Develop에는 공개 SCN CRUD/Gateway 경로와 전체 상세를 읽는 실데이터 편집 연결이 없다. 앱은 읽기 전용 샘플이다. SCN-04가 초안만 명시하므로 SAVED/ACTIVE 이름 변경도 아직 비활성이다. SCN-01 실제 서버 페이지 연동과 전체 Snapshot 복원 검증은 남아 있다.

진행 기준과 이번 검증은 [307 Spec](specs/2026-09-10-saved-plan-management-fe016.md)을 따른다. FE 화면 계약과 SCN 연결 메모를 함께 갱신했다. FR/통합 요구사항은 정책 변경이 없어 유지하며 Excel·고정 아키텍처·ERD·Migration·Event·다른 담당자의 편집기는 수정하지 않았다.

이번 세션 최종 검증: Vitest **22개 파일·307개 테스트**(관리 전용 39개), 타입 검사·린트·빌드 통과. 브라우저에서 샘플 관리 창·비활성 사유·포커스·기존 4열 배치를 확인했다. 기존 번들 크기 경고와 PrototypeV7App 렌더 테스트의 `act` 경고는 남는다. 실제 HTTP/편집 Snapshot E2E 검증과 구분한다.

커밋·푸시 준비에서 원격 Develop `a779891`을 새로 확인했다. 415 AI 변경은 FE 코드와 겹치지 않지만 이 문서의 다른 절이 바뀌어 미커밋 상태의 fast-forward는 Git이 중단했다. 강제 덮어쓰기나 stash를 하지 않았고 작업 기준은 `4851dd5`로 유지한다. 이번 승인 범위의 307 변경을 커밋·푸시하며, 최신 원격과의 병합 가능 여부 및 실제 푸시 SHA는 MR 인계 파일과 Git 이력을 따른다. 현재 작업 트리에서 전체 307개 테스트·타입 검사·린트·빌드를 다시 통과했다. 이번 발행 준비에서 실제 HTTP·브라우저 검증을 재실행하지는 않았다.

### 이전 273 브랜치 인계 이력

2026-09-10 사용자 승인으로 304 히스토리(`ff89092`)를 273 실행 상태 브랜치(`49cf3df`)에 로컬 병합했다(`15657d7`). 두 기능의 import와 아래 이력을 모두 유지했다. 인계 당시 SAVED 재평가 후속 구현은 미커밋 상태였으며, 이후 사용자가 기존 273 브랜치에 후속 변경을 커밋·푸시하도록 별도 승인했다. 이번 승인에 Develop·원격 MR 병합과 Jira 상태 변경은 포함하지 않는다.

### FE-020 / Jira 273 · SAVED 재계산과 히스토리 연결부

2026-09-10 원격 Develop `5a61b51`을 fetch 후 확인했다. `SavedPlanReevaluation`은 기존 FE-015 히스토리 footer에서 실제 저장 계획의 명시적 재계산 접수, 기존 Job 복원, 실패 재시도, 완료 결과 재조회와 상세 모달을 연결한다. 목록/선택만으로 새 Job을 만들지 않는다. 접수 멱등성·cursor·동일 입력 재시도는 기존 273 코드를 재사용한다.

저장 당시 결과는 유지하며 사업장·원본 결과·계획 버전·Twin 버전·REEVALUATED 종류와 최신 히스토리를 대조한 뒤 `latest`와 stale 여부만 갱신한다. 자동 ACTIVE 전환은 하지 않는다. 읽기 실패 시 이전 결과를 유지하고 조회만 재시도한다. 결과 모달도 이 검증을 통과한 동일 스냅샷만 표시한다. 다른 계획으로 이동한 뒤 도착한 응답과 `isSample`이 false로 확인되지 않은 응답은 반영하지 않는다.

**연결부와 adapter 테스트까지 구현했으며 실제 HTTP 연동은 아직 아니다.** Gateway의 공개 RES/JOB/SIM 경로·인증/실제 저장 계획 맥락이 없어 앱은 샘플 히스토리와 비활성 재계산 버튼을 유지한다. Private Simulation Controller를 브라우저에서 호출하거나 샘플을 실제 계산처럼 표시하지 않는다. 관련 API의 REVIEW 상태를 올리지 않았으며 FE-020의 실제 연동·취소·URL/인증 맥락 복원과 Jira Done 처리는 남아 있다. [이번 Spec](specs/2026-09-10-saved-reevaluation-fe020.md)에 검증과 연결 조건을 기록한다.

FR-RES·FR-JOB·BR-048의 기존 정책과 동일하여 요구사항 행·통합 정의서·Excel은 바꾸지 않는다. 고정 아키텍처·ERD·Migration·Event 변경도 없다. RES-04 문서의 담당 서비스 표기를 고정 아키텍처에 맞춰 Simulation Service로 명확히 했다.

커밋·푸시 준비 세션에서 전체 프론트 테스트 **21개 파일·268개**, TypeScript·Oxlint·Vite 빌드를 다시 통과했으며 기존 500 kB 초과 청크 경고는 유지된다. 실제 HTTP·브라우저 통합은 이번 검증에서 실행하지 않았다. 최초 fetch의 `origin/Develop=5a61b51` 이후 사용자 제보한 MR !52 충돌을 확인하면서 원격을 다시 조회했고, 최신 Develop은 304 병합 커밋 `f738de3`으로 확인됐다. 그 파일 트리는 이미 로컬에 병합한 `ff89092`와 동일하다. `HEAD`와 최신 Develop의 실제 공통 조상도 `ff89092`이며 3-way 비교에서 추가 충돌/변경은 없어 기존 로컬 병합 이력을 그대로 푸시한다. 실제 커밋·푸시 및 MR 차단 해소 결과는 Git 이력과 MR 인계 파일을 따른다. 무관한 `docs/api-spec/endpoints/ai.zip`은 제외한다.

### FE-020 / Jira 273 · 시뮬레이션 실행 후속 부분 구현

2026-09-09 원격 Develop `5a61b51`과 기존 273 브랜치/원격의 `422e840`을 재확인했다. 사용자가 이 후속 변경을 기존 273 MR 브랜치에 커밋·푸시하도록 별도로 승인했다. 전체 프론트 215개 테스트·타입 검사·린트·빌드를 다시 통과했으며 기존 500 kB 초과 청크 경고는 남아 있다. 실제 Git 반영 상태는 브랜치 이력과 MR 인계 파일을 확인한다. MR 생성·병합·Jira 상태 직접 변경 및 다음 작업의 발행은 이번 승인에 포함하지 않는다.

`SimulationExecution`은 저장된 입력/버전 binding을 받으면 접수·중복 방지·복원·실패 재시도·검증된 결과 조회를 기존 Job Hook/ResultReport에 연결한다. 접수 기록 읽기/쓰기 실패는 새 키로 우회하지 않으며, 처리 단계·실제 건수와 단위·안전한 실패 이유를 표시한다. 기존 SimPlace 확인 모달·차트·배치 UI는 유지하고 제목 아래 상태 슬롯만 추가한다.

**실제 앱은 아직 미연동이다.** 현재 공개 Gateway SIM/JOB Controller와 인증·저장 시나리오 binding이 준비되지 않아 내부 서비스로 직접 요청하지 않는다. 실제 계산처럼 자동으로 샘플 결과로 이동하던 경로를 제거하고 `결과 예시 보기`를 명시적으로 선택하게 했다. 동일 binding의 Job 복원/결과 연결은 adapter 테스트 범위이며 URL·인증 맥락 복원과 실제 HTTP 통합 완료를 뜻하지 않는다. SAVED 히스토리 연결부는 위 2026-09-10 후속을 확인한다. 실제 재평가 HTTP 연동과 취소는 남아 있다.

[시뮬레이션 후속 Spec](specs/2026-09-09-simulation-execution-fe020.md)에 검증 결과와 연동 조건을 기록한다. 아래 193개 테스트·Git 승인 문단은 `422e840`의 앞선 Initial Sync/연결 작업 기록이며 이번 변경의 승인/검증으로 재사용하지 않는다.

### FE-020 / Jira 273 · 공통 상태·Initial Sync 부분 구현

2026-09-09 원격 Develop `5a61b51`을 확인하고 `feature/fe-job-status-S15P21A308-273`에서 작업한다.
`features/job-status`는 주입 adapter로 기존 Job 복원·상태 조회·안전한 재시도를 처리하며
기존 `sync` 화면의 가짜 건수/진행률/남은 시간과 자동 완료를 제거한다.
앱 진입점은 실제 인증/사업장·SYNC/JOB 연결 전이므로 연결 준비와 명시적인 분석 화면 미리보기로 구분한다.
연결 대상 선택·수정·복귀 상태를 유지하고, 최대 3년 수집 정책과 시연/실제 연결 경계를 문서와 화면에 반영했다.
304 히스토리는 당시 미병합이라 이 브랜치에 포함하지 않는다. Simulation/히스토리 연결도 후속 범위다.
구현과 남은 조건은 [273 Spec](specs/2026-09-09-job-status-fe020.md)을 확인한다.
커밋 준비 시 전체 프론트 193개 테스트·타입 검사·린트·빌드 통과, 통합/분할 요구사항 292개 일치, API JSON 예시 28개 파싱 통과를 재확인했다. 빌드의 500 kB 초과 청크 경고는 남아 있다. 실제 HTTP 연동과 전체 FE-020 완료는 포함하지 않는다.
사용자가 이번 변경의 커밋·푸시를 승인했다. 실제 Git 반영 상태는 이 브랜치의 이력과 MR 인계 파일을 확인한다. 실제 연동이 남아 있으므로 Draft MR로 인계하며, MR 생성·병합·Jira 상태 직접 변경은 이번 범위가 아니다. 아래 브랜치 설명은 이전 작업 이력이다.

### 304 · FE-015 저장 계획·히스토리 이력

2026-09-09 작업 시작 fetch에서 원격 Develop `5317db4`(343 병합)을 확인하고 `feature/fe-simulation-history-S15P21A308-304` 로컬 브랜치를 만들었다. 최초 요청은 구현만이었으며, 후속으로 사용자가 이 작업의 커밋·최신 `Develop` 병합·재검증·작업 브랜치 푸시를 승인했다. MR 생성/병합과 Jira 개발 상태 변경은 포함하지 않는다. 아래 343 등의 브랜치 설명은 당시 이력이다.

커밋·푸시 준비 시 원격을 다시 조회하여 `Develop` `5a61b51`의 22개 추가 커밋을 작업 브랜치에 충돌 없이 반영했다. 구현 보존 커밋은 `f3e712f`이며, 병합된 상태에서 프론트 테스트 180개·타입 검사·린트·빌드와 FR-RES-020 분할/통합 문구 일치를 다시 확인했다. 푸시만으로 실제 API 연동이나 Jira 전체 인수 완료를 의미하지 않는다.

- 화면: `/scenarios/saved` → 선택 계획 상세·요약 4열·월별 실행 일정·최근 저장순 목록. 결과 화면 저장 버튼은 이름 입력 창을 연다.
- 최신 UI 승인 반영: 막대와 별도 카드 줄을 월별 실행 카드로 합치고, 반기 필터·목록의 작은 막대는 제거했다. 같은 월 카드 묶음·반복 회차·연도를 표시하며 실행 없는 달은 생략한다. 목록은 실제 계획 기간·카드 수를 제공한다. 초록색 현재 적용 상태, 실행/선택 강조, 저장 목록의 상태 배지·금액 위계·재계산 시각, 간결한 저장 창은 유지한다. 계산·저장·서버 계약은 변경하지 않았다.
- 원본 재대조 후 `SavedPlans`의 제목·버튼·배지·목록 열 너비·카드 글꼴과 여백을 맞췄다. 월별 일정·최근 저장순·쉬운 설명·읽기 쉬운 보조 문구와 샘플/미연동 안내는 승인된 개선으로 유지한다. 이번 교정은 히스토리 CSS에 한정하며 결과 화면·저장 창 동작은 바꾸지 않았다.
- `features/simulation-history`에 사업장/매장 범위 검증, ID 기반 선택, 저장 당시/최신 평가 구분, 선택 resultId 조회, 저장·활성화의 주입형 명령 경계를 구현한다. 원본의 이름 기반 가짜 저장/자동 ACTIVE 전환과 렌더 시 재계산은 실행 경로에서 제거했다.
- 현재 앱 진입점은 **읽기 전용 샘플**이다. 실제 API 저장·활성화·Job 실행이 된 것으로 보지 않는다. 실서버 연동은 SCN/RES/SIM의 REVIEW 계약 확정 후 어댑터를 연결해야 한다.
- 샘플 상세 결과는 준비된 resultId만 조회하며, 나머지는 결과 없음 상태를 표시한다. 다른 계획의 결과를 대신 띄우지 않는다.
- 273·FE-020 재계산/Job 진행 및 307·FE-016 CRUD 확장은 별도 작업이다. 이 구현만으로 해당 Jira 작업이나 304의 실연동 인수 조건을 Done 처리하지 않는다.
- 기준·구현/검증 경계: [304 Spec](specs/2026-09-09-simulation-history-fe015.md), [FE 화면 계약](FRONTEND_PROTOTYPE_CONTRACT.md#저장-계획히스토리--304--fe-015).

### 이전 작업 이력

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
  **2026-09-14 감사 교정 (OQ-048), 2026-09-15 BE-009 병합 보완.** `SIMULATION_JOB_REQUESTED` 외에
  `FINANCIAL_SYNC_REQUESTED`의 배달 명세 IMPORT 경로도 Producer/Consumer가 구현됐다. 다른 Sync 종류나 공유 배포 완료를 뜻하지 않는다.

  | Topic | Producer | Consumer |
  |---|---|---|
  | `SIMULATION_JOB_REQUESTED` | 있음 (`SimulationJobIntake` → Outbox) | 있음 (`SimulationJobListener`) |
  | `FINANCIAL_SYNC_REQUESTED` | 있음 — `DeliveryImportService` → Outbox (IMPORT) | 있음 — `DeliveryImportListener` → `DeliveryImportWorker` (배달 명세 저장) |
  | `AI_EXPLANATION_REQUESTED` | 없음 | 없음 |
  | `FINANCIAL_TWIN_UPDATED` | **없음** — `financial/batch/`·`twin/` 이 `.java` 0개 | **없음** — BE-041 |
  | `ANOMALY_DETECTED` | **없음** — `financial/anomaly/` 가 `.java` 0개 | 있음 (`AnomalyEventListener`, 단 Alert 저장은 유보) |
  | `SCENARIO_RISK_CHANGED` | **없음** — BE-041 | 있음 (`AnomalyEventListener`, 단 Alert 저장은 유보) |

  Consumer 가 있는 두 토픽도 `EventProcessor.handle()` 이 **카운터 증가만** 한다 — Alert 저장은 "Phase 5" 로 유보돼 있다.
  계약 정본은 [`event-contract.md`](event-contract.md) §2.
- 운영 컨테이너 상시 **11개** (`mem_limit` 약 5.4GB), Server B 를 켜면 **12개** (약 5.9GB). EC2 16GB.

구현 Spec (둘 다 완료):
[`specs/2026-09-07-auth-service-split.md`](specs/2026-09-07-auth-service-split.md) ·
[`specs/2026-09-07-deploy-topology-v53.md`](specs/2026-09-07-deploy-topology-v53.md)

**v53 에서 토폴로지는 다 들어왔고, 남은 것은 기능이다.** `financial/batch/` 는 `.java` 0개,
AI Service 에는 Kafka 라이브러리가 없다. 엔진·SearchPolicy·Butterfly·Risk Analysis 는 전부 미구현이다.

### 데이터 연결

- 앞서가게가 안내하는 앱 서비스 코드를 사용자가 Toss POS에 입력한다. 기존 `POS-05`의 역방향 코드 입력 초안은 구현을 차단한다. 서버 설치 확인·사업장 소유 검증 후 후보 확인·명시적 확정이 필요하며, 계약 보완 사항은 [연결 흐름 검토](api-spec/connection-flow-review.md)를 따른다. `POS-01~04`를 자동 복구하지 않는다.
- 계좌 연결은 `DS-07 → DS-08 → DS-02` 순서로 소유 확인을 시작·검증한 뒤 DataSource를 생성한다. `DS-08` 검증 성공만으로 계좌를 연결하지 않으며, 검증 ID는 `DS-02` 신규 연결 또는 `DS-04` 재연결 성공과 함께 원자적으로 한 번만 소비한다.
- POS 연결 확정과 Initial Sync를 분리한다. 연결된 POS·마스킹 계좌·수집 목표 범위를 확인한 뒤 사용자가 Initial Sync를 시작한다.
- 실패·연결 해제된 POS를 재연결할 때도 `POS-05~08` 확인 흐름을 사용하되 동일한 `adapterMode`·provider 사업장일 때만 기존 DataSource ID와 과거 수집 이력을 유지한다. Mock↔Real 전환은 신규 DataSource로 분리하며, 신규 연결은 Initial Sync, 재연결은 증분 Sync로 이어진다.
- Initial Sync의 목표는 수집 기준일 이전 최대 36개월로 한다. 제공자가 지원하는 실제 범위만 수집하고 부족 기간·거래 건수·분석 신뢰 수준을 표시한다.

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
  - > [!WARNING]
    > **2026-09-10 이전에는 이 문단이 배포 상태에서 사실이 아니었다.** `apseogage.ai.base-url`이 simulation-service의 `application.yml`에 **선언된 적이 없고** compose도 `AI_INTERNAL_BASE_URL`을 simulation 컨테이너에 넣지 않아, `AI-I01`·`AI-I02` 빈이 어떤 환경에서도 만들어지지 않았다. 모든 질문이 `UNAVAILABLE` + **빈 수치**로 답했다 (계획 실패 경로는 조회조차 하지 않는다).
    >
    > 테스트 298건이 통과하는 동안 그랬다 — 단위 테스트가 포트를 mock으로 주입하기 때문이다. 셋 다 고쳤고 `AiServiceWiringTest`가 재발을 막는다. 그 테스트는 `@ConditionalOnExpression`이 참조하는 **모든** 프로퍼티가 `application.yml`에 선언됐는지 확인하므로, 다음에 추가되는 조건부 클라이언트에도 자동으로 적용된다.
  - **아직 아무도 부를 수 없다.** `expectedBasis.twinVersion`이 필수인데 그 값을 알려주는 `AI-14`(질의 가능 범위 조회)가 미구현이다. [S15P21A308-391](https://ssafy.atlassian.net/browse/S15P21A308-391)에서 이어 작업한다.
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

## 2026-09-16 10:56 KST · S15P21A308-353 / INF-006-1 외부 실패 격리·수집 재시도 보완

후속 사전 점검(2026-09-16 12:54 KST): 아래는 구현 당시 기록이다. 최신 Develop `d2b20054`와
MR !135·!136·!137·!138의 순차 반영을 Git tree로 계산했다. 이 353 기록을 기존 문서의 독립된 위치로
옮겨 맨 위 기록 충돌을 제거했고 원문은 보존했다. 선행 MR의 마이그레이션 테스트 2개·생성 API 타입
충돌은 별도로 남는다. 실제 병합·제품 실행 없이 확인한 범위와 SHA는 [후속 검증](reviews/2026-09-16-external-failure-isolation-verification.md#선행-mr-순차-병합-사전-점검--2026-09-16-1254-kst)을 따른다.

Develop `be7976a`에서 `feature/infra-external-failure-isolation-S15P21A308-353` 로컬 브랜치로 진행했다.
Financial batch의 Outbox 발행·금융 수집·lease 복구를 전용 스케줄러로 분리하고 POS 파일 정규화는 별도 기본 스케줄러를 쓴다(NFR-015·016, OI-048).
모든 계좌가 실패하면 재시도 불가 오류를 우선해 불필요한 자동 반복을 막고, 종료 시 계좌별 오류 기록을 보존한다.
Job 완료 선점과 소스 상태 갱신을 같은 트랜잭션으로 묶어 복구 후 이전 워커가 소스 상태·마지막 성공 시각을 덮어쓰지 못하게 했다.
기존 유한 재시도·부분 성공·저장 데이터 조회·AI 실패 시 확정 수치 반환·Import 복구는 재사용한다.

이번 직접 검증: Docker PostgreSQL·Redis 기반 Financial 241 suites / **1,505 tests**, 실패·오류·skip 0, bootJar 성공.
새 장애 검사 7개와 기존 AI 진단 42개·Import 73개가 포함되며, 프론트 Import 17개도 통과했다.
실제 금융/LLM/Toss 장애 주입이나 배포 검증은 아니며, DS·SYNC의 Gateway 공개 라우팅/프론트 실호출은 기준 Develop에 없어 NFR-016 전체 화면 E2E는 남는다.
공개 API·DB/이벤트 구조·고정 아키텍처·UI 변경은 없다. MR 생성·병합·Jira Done 처리는 하지 않았다.
11:02 KST 사용자 커밋·푸시 요청에 따른 직전 점검: 최신 Develop은 같은 `be7976a`이며 회귀·아키텍처 26개와 bootJar를 다시 실행해 통과했다.
제품 코드는 위 전체 검증 후 변경하지 않았고 검증 문서를 함께 게시 범위에 포함한다. NFR-016 공개 연결 인수조건이 남아 Draft MR 인계를 준비한다.
[Spec](specs/2026-09-16-external-failure-isolation-inf006-1.md) · [검증 기록](reviews/2026-09-16-external-failure-isolation-verification.md).

선행 상태도 새로 확인했다. S15P21A308-424 / NFR-026은 MR !130 병합이 Develop `be7976a`에 있고,
GitLab의 **Pipelines must succeed**를 켜고 skipped pipeline 허용은 끈 상태로 저장 성공을 확인했다.
기존 !133에서 `Pipeline must succeed` 병합 차단을 확인했다. 조회 당시 !133·!134·!135는 pipeline 0건이므로
각 소스 브랜치에 최신 CI 구성을 반영하고 성공 파이프라인을 만들어야 한다. 다른 사람의 MR/브랜치는 수정하지 않았다.
Docker 4.91.0 / Engine 29.8.0이 이미 정상 실행 중인 것을 확인해 이번 테스트에 사용했다. 이번 작업에서 Docker를 복구한 것은 아니다.
루트 418·기존 241 미커밋 작업과 무관한 `ai.zip`은 보존했다.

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

## 2026-09-15 · S15P21A308-256 / MR !129 정규화 리뷰 보완

사용자가 MR !129의 두 지적 수정·별도 worktree·커밋·푸시를 승인했다. 기준은 소스 `bf11348`이다.
공통 저장기는 실제 원본의 사업장·종류를 같은 트랜잭션에서 확인·잠금한 뒤 적재한다.
원본 참조가 틀리면 이벤트나 멱등 키를 만들지 않아 올바른 소유자의 후속 처리를 방해하지 않는다.
POS 스윕은 실패 행도 지나가는 ID 커서와 순회별 고정 상한으로 후속 정상 행을 처리하고,
한 순회가 끝나면 실패 원본을 재시도한다. 기존 상태·Import 결과·POS 비현금 성격·유니크는 유지한다.

관련 FR-NORM-001·008·009, NFR-003·007, BR-001·004와 [TX 저장 계약](api-spec/endpoints/tx.md)을 대조했다.
수정은 내부 적재·순회 구현이며 공개 API/이벤트/금액 계산·DB 구조·고정 아키텍처는 바꾸지 않는다.
전체 BE-013 완료나 Twin 연결 완료를 뜻하지 않는다. 실행 결과·원격 기준·제한은
[이번 검증 기록](reviews/2026-09-15-normalization-review-fixes-be013.md)을 따른다.
정규화 등 관련 212개는 통과했고 Financial bootJar는 성공했다. 다만 전체 1,486개 중 POS 동시 업로드
1개가 실패했다. 수정 전 `bf11348`에서도 동일하게 재현돼 이번 수정의 회귀는 아니지만 머지 전 별도
확인이 필요하다. 전체 테스트 통과로 표시하지 않으며 MR 병합·배포·Jira 상태 변경은 수행하지 않는다.

## 2026-09-15 · MR !129 후속 POS 동시 Import 오류 보완

위 검증에서 남은 POS 동시 업로드 실패를 사용자가 후속 수정 요청했다.
원인은 V7의 소스별 RUNNING 유니크가 같은 소스의 서로 다른 IMPORT 파일까지 차단한 것이었다.
V7은 보존하고 V10에서 파일 ID가 있는 IMPORT만 파일별 1개로 제한한다. 일반 수집 및 파일 ID가
없는 과거 IMPORT는 기존 소스별 제한을 유지한다. POS 저장 시 사업장 잠금·중복 재검사도 유지한다.
일반 수집의 소스/다음 Job 조회·선점은 IMPORT를 제외하여 전용 Consumer와의 잘못된 경합을 막는다.

선택 회귀 73건과 최종 Financial 전체 **1,498건 모두 통과**했고 bootJar도 성공했다(17:18 KST).
실패·오류·생략은 0이며 앞선 POS 동시 업로드 실패는 해소됐다. V10 추가로 기존 migration 개수
검사 3곳을 보완하되 데이터/체크섬 보존 검사는 유지했다.
[후속 검증 기록](reviews/2026-09-15-import-concurrency-fix.md)에 결과와 적용 주의사항을 기록했다.
V10은 기존 행과 이전 migration checksum을 보존하며 데이터 초기화가 필요 없다.
공유 DB에 직접 적용하거나 MR을 병합·배포한 것은 아니다. 공개 HTTP/이벤트/고정 아키텍처는 변경하지 않는다.

## 2026-09-15 · S15P21A308-258 / BE-018 Financial Twin 현금·구성요소

브랜치 `feature/be-twin-cash-snapshot-S15P21A308-258`, 기준 `origin/Develop` = `e192e63`.
이 서비스에 Twin 을 만드는 코드가 처음 생겼다. 세 테이블에 INSERT 하는 운영 코드가 없어
읽는 쪽 넷이 전부 빈 테이블을 보고 있었고 그것이 OI-045 가 가리킨 상태다.

V12 로 `financial_twin.store_id` 를 NULL 허용으로 바꾸고 유니크를 부분 유니크 둘로 나눴다
(OI-040). 매장이 있으면 매장당 하나, 없으면 사업장당 하나다. DDL 만 바꾸면 읽는 쪽 다섯
조회가 `NULL = NULL` 때문에 공용 Twin 을 조용히 못 찾으므로 함께 고쳤다.

`TwinVersionWriter` 가 소유 확인된 계좌 잔액을 합산해 `current_cash_balance` 에 넣는다.
부채는 NULL 이다 — `loan_account` 적재 코드가 없어 근거가 없고 0 은 "부채 없음" 으로 읽힌다.
FIN-I01 조회를 붙였고 `limitations` 가 비거나 0 인 자리마다 사유를 한 줄씩 싣는다.

OQ-031 을 닫았다. 월별 전망 소유는 Financial 로 확정했고 `monthToDate` 는 이번에 냈다.
`monthly[].revenue` 12칸은 앞으로의 12개월이라 전망이고 규칙은 FR-TWIN-012 · BE-020 이라
내지 않았다 — 0 이나 null 로 채우면 Simulation 의 `MonthlyGoals` 가 거부하거나 오해한다.

완료 기준은 부분 충족이다. 현금 합계·구성요소·출처는 조회되고 부채 잔액은 미제공이다.
Twin 버전을 언제 만들지는 BE-019 범위라 스케줄러를 두지 않았다.

## 2026-09-16 · MR !134 리뷰 수정 — 반복비 불변성과 사용자 문맥

구현·환경 검증 단계는 전용 `be258-review-fix` worktree에서 수행했고 당시 커밋·푸시·머지는 하지 않았다.
V13으로 반복비 복사 완료 상태/공개 ID/효력 구간을 추가하고, 확정 금액·분류·종료일을
버전 생성 때 고정했다. 구버전을 현재 반복비로 소급 해석하지 않으며 새 버전이 필요하다.
잔액과 거래·반복비·자료 범위를 일치시켰고 현재 월간 입력으로 표현하지 못하는 반복 주기는
조용히 제외하지 않고 `TWIN_NOT_READY`로 반환한다.

Gateway 인증 사용자 인자부터 Simulation 접수·Job 저장·Worker·최적화·CARD-08·FIN-I01까지
실제 사용자 문맥을 연결했다. actor 없는 자동/구 Job은 임의 사용자로 보정하지 않는다.
자동 실행 권한 계약, BE-019 트리거, BE-020 전망, 부채 적재와 Gateway 공개 접수 진입점은 남아 있다.

최초 집중 테스트 110건과 세 서비스 bootJar는 통과했으나 DB 실행은 Docker 초기화에서 실패했다.
후속 요청으로 접근 불가 런타임 소켓 폴더를 백업·격리해 Docker를 복구했고,
실제 PostgreSQL/Redis 기반 전체 검증이 완료됐다. Financial **1,534건**, Simulation **1,205건**,
Gateway **310건**, 합계 **3,049건** 모두 통과했고 실패·오류·생략은 0이다. 세 서비스 bootJar도 성공했다.
과거 집중 건수와 중복 합산하지 않는다. 반복비 복사·범위·V13 기존 데이터 보존과 실제 Job 사용자 저장·재조회가 포함된다.
최초 환경 실패와 ArchUnit 임시 출력 경로 문제, 복구 후 결과는
[검증 기록](reviews/2026-09-16-twin-review-fixes-verification.md)에 구분했다.
기존 데이터 디스크·컨테이너·볼륨·설정은 초기화하지 않았다. 공개 E2E·자동 실행 권한·공유 배포 검증은 별도다.

Docker는 사용자 승인으로 Desktop 4.91.0 / Engine 29.8.0까지 업데이트했다. 기존 컨테이너 ID 12개와
프로젝트 named volume 4개가 유지됐고, 원래 가동 중이던 서비스 4개도 복원했다. 설정 비교에서 변경된
항목은 업데이트 시각·이전 버전 기록뿐이다. 다만 **정상 재시작 시 런타임 소켓 rename 실패는 새 버전에서도
재현됐다.** 소켓 폴더를 보존·격리하여 현재 기동은 복구했지만 재발 문제의 완전 해결로 표시하지 않는다.
Windows 재부팅은 임의 수행하지 않았으며 다음 환경 진단은 사용자 승인 후 진행해야 한다.
4.91.0 기동 복구 후에도 캐시 없이 전체 검증을 다시 수행하여 같은 **3,049건 통과**, 세 서비스
bootJar 성공을 확인했다. 업데이트 전 결과와 합산하지 않는다. 코드 검증 완료와 Docker 재시작
안정성 미해결을 구분한다.

후속 요청으로 관련 검증 문서를 포함한 커밋·푸시가 승인됐다. 발행 전 fetch한 작업 원격은
`767c1a3`, Develop은 `be7976a`이며 공통 조상 이후 Develop의 6커밋은 CI/프런트 변경이다.
기존 원격 모든 ref에서 Financial V13 중복은 없었다. 최신 Develop을 임의 병합하지 않으며
원격 MR 병합·Jira 수동 변경·배포는 하지 않는다. 발행 전 재확인의 정확한 결과는 검증 기록을 따른다.

## 2026-09-15 · S15P21A308-257 / BE-015 POS 매출·정산 예정 분리

브랜치 `feature/be-pos-settlement-split-S15P21A308-257`, 기준 `origin/Develop` = `e192e63`.
승인된 정산 가정(BE-008)이 있는 POS 카드 매출에 정산 예정 이벤트와
`settlement_expectation` 행을 한 트랜잭션으로 만든다. FR-REC-001·002·006 범위이며
매칭(FR-REC-003·005·007)은 BE-016, 조회·수동 대사(FR-REC-004·008)는 BE-017이다.

같은 POS 원본이 이벤트 둘을 갖는다. `POS_SALE`은 OBSERVED·현금 아님(BR-001), 정산 예정은
SETTLEMENT·EXPECTED·현금(BR-002)이다. V9의 원본당 1건 유니크가 두 번째 적재를 막으므로
V11에서 `(source_record_id, event_type)`으로 바꿨다. OI-054가 예고한 경우이고 그 항목은 닫았다.
다만 전제는 달랐다 — 정산 예정 전용 원본이 생기는 것이 아니라 파일 없이 POS 매출과 승인
가정으로 계산한다. `settlement_expectation`에도 이벤트별 1건 유니크를 더했다.

계산식은 `SettlementEstimator.project` 한 곳이며 BE-008 `forecast`와 공유한다.
`source_type`은 `POS`다 — 이 경로에는 정산 파일이 없어 `SETTLEMENT_FILE`이 사실과 어긋난다.
[field-mapping §8.1.1](integration/field-mapping.md)에 POS 파생 경로를 추가했고
TX 저장 계약의 유니크 정의와 소스 표도 갱신했다.

만들지 않는 경우를 계약에 고정했다. 승인 가정 없음·`DEFERRED`, 한 POS 소스에 승인 가정
둘 이상, 카드 외 결제수단, 매출일이 과거·당일이다. 마지막 것은 BE-008 내부 계약이 과거·당일
요청을 거부하기 때문이며 계약을 임의로 완화하지 않았다. **그 결과 이미 적재된 POS 매출은
전부 과거라 현재 데이터로는 예정이 만들어지지 않는다.** 완료 기준을 실데이터로 확인하려면
계약 변경이 선행이고 별도 안건으로 남겼다.

OI-055는 BE-015에서 풀리지 않는다. 범위가 POS이고 배달 명세의 예정일·금액 기준·중복 식별을
정하지 않는다. BE-009 저장 계약은 바꾸지 않았고 기한 재조정이 필요하다고 적었다.
MR 생성·병합·푸시·Jira 상태 변경은 수행하지 않았다.

## 2026-09-16 · S15P21A308-238 / BE-006 부채 계정·대출 잔액·상환 정보 분리

브랜치 `feature/be-loan-account-debt-S15P21A308-238`, 기준 `origin/Develop`.
이 서비스에서 `loan_account` 에 쓰는 코드가 처음 생겼다. `FinancialAccountPort
.fetchLoanAccounts` 는 포트에 선언돼 있고 SSAFY·Mock 어댑터가 둘 다 완전히 구현했는데
부르는 코드가 없어 테이블이 비어 있었다. 그것이 BE-018 이 `debt_balance` 를 NULL 로 둔
이유다.

수집은 SYNC-01 에 붙였다. DS-02 연결 시 1회 수집은 갱신 경로가 없어 값이 낡고, 동기 API 에
외부 호출을 넣는 것은 OI-005 가 이미 금지한 패턴이다. `SyncStage` 에 값을 더하지 않고
`ACCOUNT_FETCH` 안에서 분기한다.

대출은 시점 조회라 구간이 없다. `sync_job.range_*` 를 NULL 로 두고 `collection_end_at` 만
시점으로 전진시키는 `recordLoanCollection` 을 따로 뒀다. 공용 완료 경로는
`range_end_at` 을 `collectedTo` 로 받아 NULL 이면 0행이 갱신되고, 빈 슬라이스 경로
(`NOTHING_COLLECTED`)는 수집 지점을 밀지 않아 증분에서 대출이 영영 빠진다.

재수집 멱등은 V1 의 `loan_account_external_loan_uq`(`UNIQUE (data_source_id,
external_loan_id)`)가 이미 막는다. 착수 조사에서 `CREATE TABLE` 블록만 보고 "유니크가 없다"
로 판단해 V15 에 부분 유니크를 만들려 했으나, V1 은 제약을 테이블 정의와 떨어진 자리에
모아 두고 635행에 이미 있었다. V15 는 컬럼 주석만 남긴다.
V16 이 `financial_twin_version.debt_snapshot JSONB` 를 더해 부채 구성 내역을 버전에
고정한다 — V14 의 `account_balance_snapshot` 과 대칭이고, 라이브로 읽으면 과거 버전 조회에서
부채만 오늘 값이 나온다 (FR-TWIN-004).

`debt_balance` 는 부채 소스가 **연결되지 않았을 때만** NULL 이다. 연결돼 있고 부채가 0건이면
0 이고 둘은 뜻이 다르다 — 앞은 "모른다", 뒤는 "확인했고 없다". `limitations` 가 그 구분을
문장으로 말한다.

FIN-I01 에 `debtSchedule` 을 냈다. 계약이 `array<object>` 타입만 정해 BE-006 이 필드를
정의했다. **원금·이자 분리는 내지 않는다** — 상환 방식별 상각 규칙이 계약에 없고
`repayment_type` 이 enum 이 아닌 자유 문자열이다. 12개월 전개는 BE-020 이 한다.

REAL 대출 경로는 열지 않았다 (OI-005 Q2 미결). MOCK/SEED 만 수집한다.

완료 기준은 부분 충족이다. 현금·부채 분리와 수집·표시는 충족이고, "대출 효과의 세 현금·부채
변화가 함께 계산된다" 는 계산 주체가 Simulation 이라 이 티켓으로 닫지 않는다 (BR-032 ·
FR-SIM-020). Financial 은 재료까지다.

이 작업으로 BE-018 완료 기준의 미충족 항목(부채 잔액 조회)이 닫힌다.
OI-056~061 여섯을 등록했다. 공유 DB 에 직접 적용하거나 MR 을 병합·배포한 것은 아니다.

## 2026-09-16 · S15P21A308-242 / BE-011 예정 수입·지출 등록

브랜치 `feature/be-planned-cashflow-exclusion-S15P21A308-242`, 기준 `origin/Develop`.
사용자가 계좌에 나타나지 않은 예정 수입·지출을 직접 등록·수정·삭제하는 경로가 생겼다.
`tx.md` 에 TX-06~09 를 정의했다.

마이그레이션이 없다. 필요한 컬럼이 전부 V1 에 있었고 `recurrence_rule` 은 컬럼 주석이
"FR-DATA-012 사용자 등록 예정 수입/지출의 반복 규칙" 이라 이 티켓을 위해 만들어져 있었다.
`source_record_id` NULL 허용과 V9 의 부분 유니크도 BE-013 이 이 경우를 지목해 둔 것이다.

분석 제외는 이 티켓이 만들지 않았다. TX-02(박상은, BE-012-1)가 이미 구현했고 그쪽 계약의
요구사항에 FR-DATA-013 이 적혀 있다. 규칙 생성·되돌리기·감사 이력까지 묶여 있어 제외만
떼어 다른 경로로 만들면 그 이력이 갈린다. BE-011 은 응답에 `excluded` 를 싣되 바꾸지 않는다.

반복 규칙은 `recurrence_rule` JSONB 에 FIN-I01 `recurringFlows[]` 와 같은 필드 이름으로
저장한다. 다만 지금은 그 경로로 흘러가지 않는다 — `recurringFlows` 는
`recurring_pattern` → `financial_twin_pattern` 에서만 온다. 예정 이벤트 자체는
`financial_twin_cash_flow` 로 복사돼 Twin 버전에 들어간다.

`classification_source` 는 `USER_INPUT` 이다. 컬럼 주석은 `USER` 지만 BE-019 의 입력 지문이
`USER_INPUT` 으로 조회해서, `USER` 로 넣으면 Twin 변경 감지에서 빠진다 (OI-049 에 덧붙였다).

`affects_cash_balance` 는 `true` 이고 임의 기본값이다. POS 매출이 `false` 인 것과 다른
이유는 POS 는 정산 입금이라는 짝이 있어 둘을 다 세면 중복이지만(BR-001·BR-003) 사용자
예정에는 그런 짝이 없어서다.

완료 기준은 부분 충족이다. 예정 저장·재조회는 충족, 제외 설정은 TX-02 로 이미 충족,
"Twin 입력 조회에서 즉시 반영" 은 입력 지문에는 들어가지만 자동 갱신 스위치
(`apseogage.twin.refresh.enabled`)가 BE-019 결정으로 꺼져 있다.

공유 DB 에 직접 적용하거나 MR 을 병합·배포한 것은 아니다.

## 2026-09-16 · S15P21A308-265 / BE-014 원본 출처·신뢰도·정규화 감사 추적

브랜치 `feature/be-normalization-audit-trail-S15P21A308-265`, 기준 `origin/Develop` `f31c61ad`.
정규화 이벤트에서 원본·변환 규칙·분류 근거를 역추적하는 경로가 생겼다. `tx.md` 에 TX-10,
`internal/financial.md` 에 FIN-I28 을 정의했다.

"변환 규칙" 을 둘로 갈랐다. 어떤 매핑을 탔는가와 그 매핑의 어느 판인가다. `field-mapping`
§3.2·§7.1·§8.1 이 각각 한 변환기의 매핑 정본이고, 그 판을 `normalizerId`·`mappingVersion`
두 값으로 남긴다. 저장 위치는 `cash_flow_event.event_metadata` JSONB 이며 키 이름의 정본은
field-mapping §0.2 다. 정규 컬럼을 쓰지 않은 이유는 이 값을 조건으로 걸어 행을 찾는 요구가
아직 없어서다 — 같은 자리에 `derivedOccurredAt`·`assumptionVersion` 이 이미 있다. 요구가
생기면 컬럼으로 옮기고 기존 행은 JSONB 에서 읽어 채운다.

찍는 것은 `CashFlowEventWriter` 한 곳이다. 변환기가 직접 넣게 하면 키 이름이 흩어지고
새 변환기를 붙이는 사람이 빠뜨린다. `CashFlowNormalizer.rule()` 을 기본 구현 없이 뒀다.

변환 실패 원본을 `source_record.record_status = 'FAILED'` 로 남긴다. BE-013 은 이 값을 쓰지
않고 `RECEIVED` 로 뒀는데, 그 근거로 적었던 "수집 실패 쪽 의미로 쓰이고 있다" 는 코드로
확인되지 않았다 — 서비스 전체에서 그 값을 쓰는 곳이 없었다. `FAILED` 가 재시도를 멈추지
않는다는 것을 V19 주석·리포지터리 javadoc·field-mapping §0.3·OI-052 네 곳에 적었다.
미변환 판별은 `record_status` 가 아니라 `cash_flow_event` 부재이고(OI-052) `markNormalized`
조건을 `IN ('RECEIVED','FAILED')` 로 넓혔다. 사유는 로그에만 남는다.

감사 축 넷(`source_record_id`·`classification_source`·`classification_confidence`·
`user_confirmed`)을 Twin 버전에 고정하고 `copyCashFlows` 가 함께 복사한다. 계산값은 BE-018 이
이미 얼렸지만 그 값의 근거는 얼려지지 않아, 과거 버전에서 "그때 그 분류가 사용자 확정이었나
추정이었나" 를 답할 수 없었다. BE-019 소유 테이블이지만 그 티켓이 머지돼 더 넣을 수 없어
사용자 승인을 받고 여기서 더했다 — BE-006 의 V16 과 같은 경로다.
기존 버전은 NULL 이고 backfill 하지 않는다. V13·V14·V16 이 같은 방식이다.

넷 중 둘은 BE-020(V17)이 이미 넣었다. 259 가 `financial_twin_cash_flow` 에
`source_record_id`·`user_confirmed` 를 더하고 `copyCashFlows` 가 채우므로 V19 는 남은
`classification_source`·`classification_confidence` 둘만 더하고 그 둘에는 `COMMENT` 만 붙인다.
259 가 주석을 달지 않아 그대로 두면 다음 사람이 그 컬럼의 용도를 알 수 없다.

TX-10 은 `origin`·`transformation` 을 통째로 뺄 수 있다. 각각 원본 없는 이벤트(BE-011)와
BE-014 이전 변환 행이다. 빈 객체를 내면 "모른다" 와 "없다" 가 섞인다. 스냅샷은 최근 버전부터
20건까지 낸다. 내부 PK 를 내지 않고 연결은 `data_source.public_id`, Twin 버전은
`financial_twin_version.public_id` 로 나간다.

완료 기준은 부분 충족이다. 이벤트 상세·원본 역추적·사용자 확인 여부·변환 규칙과 판·변환 실패
보존은 충족이고, 재정규화 비파괴(`ON CONFLICT DO NOTHING`)와 과거 실행 입력 Snapshot 은
이미 닫혀 있었다. **추정 신뢰도는 닫지 못한다** — 낼 자리는 만들었지만 값을 채우는 것은
AI-007 이다. 분류 근거(`classification_evidence`)도 형태가 정해진 적이 없어 내지 않았고
OI-064 로 등록했다.

`api-spec/README.md` §7 의 계획 수치가 실제 등록 행보다 3건 적었다. TX-10 을 더하면서 다시
세어 132·116 으로 맞추고 경위를 각주로 남겼다. `endpoints/README.md` 의 카테고리 표도 tx.md 행이
실제와 달라 이번에 만진 행만 고쳤다.

OI-064 하나를 등록하고 OI-052 에 덧붙였다. 처음에는 OI-062 였는데 S15P21A308-449 가 그 번호와
OI-063 을 먼저 가져가 밀었다. 공유 DB 에 직접 적용하거나 MR 을 병합·배포한 것은
아니다.

## 2026-09-16 · S15P21A308-235 / BE-005 계좌 거래 증분 동기화·중복 방지

브랜치 `feature/be-account-incremental-sync-S15P21A308-235`, 기준 `origin/Develop` `f31c61ad`.

**착수 조사에서 상세 동작과 처리·권한·예외가 이미 구현돼 있는 것으로 나왔다.** 증분 범위
계산(`CollectionRange.incremental`), 수집 지점 없는 소스 제외(`SyncJobIntake.resolveTargets`),
외부 식별자 기준 멱등 저장(`source_record_external_record_uq`), OI-024 부분 수집 시
`collection_end_at` 미전진이 전부 BE-004-2 때 들어가 있었다.

**없던 것은 그것을 고정하는 테스트였다.** 기준선 1,624건 중 `CollectionRange.incremental` 을
부르는 테스트가 0건이고, 접수의 `INCREMENTAL` 필터를 보는 테스트도, 워커가 증분 Job 을 돌린
테스트도 없었다. `SyncType.INCREMENTAL` 을 참조하는 운영 코드가 `SyncJobIntake` 한 곳뿐이라
그 필터가 지워져도 빌드가 통과한다. `SyncJobWorkerTest` 가 없어 "아무도 계좌 행을 만들지
않는다" 를 로컬 구동에서야 알았던 것과 같은 자리다. `IncrementalSyncTest` 여덟 건이 그 경로를
끝까지 실행한다.

완료 기준의 "현금흐름 **합계**" 를 보는 단언도 없었다. 기존 테스트는 건수만 봤다. 건수가
같으면 합계도 같은 것이 사실이지만 완료 기준이 둘을 따로 적고 있다.

V20 이 `financial_account.opened_at DATE` 를 더해 OI-029 를 닫는다. 값은 이미 들어오고
있었다 — `SsafyFinancialAccountAdapter` 의 `accountCreatedDate` 와 Seed fixture 가 둘 다
`NormalizedAccount.openedAt` 을 채우는데 저장할 자리가 없어 버려졌다. 지금까지 DS-01 이
**계좌가 아직 없던 기간을 `PROVIDER_LIMIT`("제공자가 주지 않았다")으로 표시**했고, 사용자는
고칠 것이 없는 문제를 두고 연결을 의심하게 된다. `GapReason.NO_SOURCE_DATA` 가 그 구간을
가져간다. `ds.md` 는 고치지 않았다 — 세 사유가 처음부터 계약에 있었고 구현이 따라간 것이다.

기존 계좌 행은 NULL 이고 backfill 하지 않는다. 마이그레이션이 채울 값이 DB 안에 없고
마이그레이션에서 제공자를 부르지 않는다. 대신 다음 수집이 `opened_at IS NULL` 인 행에만
채운다(`recordOpenedAt`). 그래서 `NO_SOURCE_DATA` 는 해당 소스를 한 번 더 수집한 뒤부터
나온다. 개설일을 모르는 계좌가 하나라도 섞인 소스는 이 사유를 내지 않는다 — 아는 계좌만 보고
경계를 잡으면 모르는 계좌가 더 오래된 경우 자료가 있을 수 있는 기간을 "계좌가 없었다" 로
단정한다.

**증분 트리거는 범위 밖으로 뒀다 (OI-065).** 증분 Job 을 만드는 주체가 없다 —
`QueuedSyncDispatchScheduler` 는 이미 `QUEUED` 인 Job 만 집어간다. 계약이 주체와 주기를
정하지 않았고(`ds.md` DS-04 의 `nextAction` 이 유일한 규정이며 그것은 클라이언트가 건다),
스케줄러를 만들면 주기 값이 근거 없는 임의 기본값이 되면서 제공자 호출 한도와 409 정책까지
그 값에 딸려 온다.

`sync.md` §3.1 의 upsert 와 구현의 불일치를 OI-066 로 등록했다. 계약은 "취소·정정 필드는
최신 제공자 버전으로 갱신한다" 인데 구현은 INSERT 전용이고, 갱신할 값이 포트에도 제공자
응답에도 없다. `source_record.record_status` 의 Reconciliation 네 값이 어디서도 쓰이지 않는
것도 같은 자리다 — BE-014 직전의 `FAILED` 와 같은 상태다.

OI-065·OI-066 을 등록하고 OI-029 를 닫았다. 처음에는 V18·OI-063·OI-064 였는데
S15P21A308-259(V18) · S15P21A308-265(V19·OI-064) · S15P21A308-449(OI-062·063)가 그 번호를
먼저 가져가 밀었다. 공유 DB 에 직접 적용하거나 MR 을 병합·배포한
것은 아니다.


## 2026-09-17 · S15P21A308-266 / BE-016 정산 예정·계좌 입금 자동 매칭

브랜치 `feature/be-settlement-match-S15P21A308-266`, 기준 `origin/Develop` `631559a8`.
정산 예정과 실제 계좌 입금을 잇는 경로가 생겼다. `settlement_match` 의 첫 writer 다 —
그 테이블은 V1 이후 아무도 쓰지 않았다.

공개 API 를 만들지 않았다. `SET-01`~`SET-04` 는 BE-017 몫이고 이 티켓은 스윕뿐이다.
그래서 진입점에서 매장 범위를 검증할 자리가 없고 범위 조건이 전부 조회와 UPDATE 의 WHERE
에만 있다. `SettlementMatchIsolationTest` 넷이 그것을 고정한다 — 조건 하나를 지우면 그중
하나가 깨지는 것을 실제로 확인했다.

매칭 규칙 다섯 중 셋은 유도했고 둘이 임의 기본값이다 (OI-067). 금액 허용 오차는
`SettlementEstimator.MAX_SPREAD`(0.0025)에서 유도했다 — BE-008 이 그 폭 안의 공제율 편차를
"같은 공제율" 로 보므로 그것을 금액으로 환산했다. 후보가 여럿일 때 하나로 안 정해지면
고르지 않는 것은 이 코드베이스가 세 층에서 이미 쓰는 규칙이고 네 번째 층이다. 임의
기본값은 시차 폭 3일과 점수 가중치 0.5/0.5 둘이다. 점수는 판정에 쓰지 않는다 — 자동 확정은
금액 차이 0원과 시차 1일 이내가 가른다.

`settlement_expectation.settlement_status` 의 첫 갱신자다. BE-015 가 `PENDING` 으로 넣고
아무도 바꾸지 않았다. 스윕 대상은 `PENDING`·`UNMATCHED` 이고 `UNMATCHED` 는 종착이 아니다 —
나중에 입금이 들어오면 다시 후보가 생긴다. 이미 연결이 있는 셋은 다시 보지 않는다. 더 나은
후보를 찾겠다고 기존 연결을 갈아 끼우면 사용자가 본 것이 바뀐다.

`cash_flow_event.affects_cash_balance` 를 갱신하는 첫 경로가 생겼다 (FR-REC-006 · BR-003).
그 컬럼은 V1 이후 INSERT 때만 정해졌고 UPDATE 하는 코드가 0건이었는데, V1 컬럼 주석이
"BR-003 실제 입금이 잔액 기준" 이라고 그 동작을 적고 있었다. 예정 이벤트와 실제 입금이 둘 다
`affects_cash_balance = true` 이고 `TwinRepository.copyCashFlows` 가 `flow_status` 를 보지
않아, 대사가 확정되면 같은 돈이 두 번 잔액에 들었다. 자동 확정된 연결에서만 예정 쪽을
내린다 — `DELAYED`·`AMOUNT_MISMATCH` 는 사람이 확인해야 하는 연결이라 잔액을 건드리지
않는다. `is_excluded` 를 쓰지 않은 이유는 그것이 사용자의 분석 제외이고 TX-02 소유라서다.
되돌리는 쪽(`restoreCashBalance`)은 BE-017 의 `SET-04` 가 쓴다 — 매칭 해제만 보면 되고
별도 표시가 필요 없다. 연결이 남아 있으면 되돌리지 않는다.

미대사는 `settlement_match` 로 표현할 수 없다. FK 둘이 다 `NOT NULL` 이라 입금 없는 행을
만들 수 없고, `match_status = 'UNMATCHED'` 는 이 스키마에서 죽은 값이다 (OI-067).

V21 이 `settlement_match` 에 `public_id`(`rcn_`)와 유니크 둘을 더한다. 기존 행이 0건이라
backfill 없이 `NOT NULL` 로 걸었다. `rcn_` 은 `PublicId.Prefix` 에 없어 5개 서비스 복제본에
함께 등록했다. `CHECK` 는 걸지 않았다 — 값 도메인에 CHECK 를 두지 않는 것이 이 프로젝트의
선례다 (OQ-046).

`settlement_lag_days` 는 실제 입금일 − 매출일이다. 자동 확정 판정에 쓰는 축(실제 입금일 −
예정일)과 다르다. V1 컬럼 주석이 "POS 발생 시점과 계좌 입금 시점" 으로 저장 축을 못 박아
뒀고, 헷갈리기 쉬운 자리라 마이그레이션 주석·도메인 javadoc·리포지터리 javadoc·테스트
이름 넷에 적었다.

입금 후보 조건은 BE-008 의 `SettlementEvidenceReader` 것을 가져오되 `user_confirmed` 하나만
뺐다. 그쪽은 공제율을 추정하는 쪽이라 사용자가 확인한 입금만 증거로 쓰는데, 자동 매칭은
사람이 보기 전에 후보를 만드는 일이라 그 조건을 쓰면 영영 돌지 않는다. 나머지 조건은 한
글자도 바꾸지 않았고 그 사실을 리포지터리 javadoc 에 적었다.

배달 정산은 대상이 아니다. `settlement_expectation` 행이 없어 매칭될 수 없고 OI-055 가
그대로다. OI-067 을 등록하고 OI-048·OI-055 에 덧붙였다. 공유 DB 에 직접 적용하거나 MR 을
병합·배포한 것은 아니다.
