# S15P21A308-424 / NFR-026 · MR CI 설정 검증

## 범위와 기준

- 2026-09-15 사용자 `진행해줘` 요청으로 MR 에서 검사가 생성되지 않는 문제를 수정했다.
- 담당 업무: 박재명, S15P21A308-424 / NFR-026. Jira 는 To Do 로 읽었으며 상태를 변경하지 않았다.
- 기준: fetch한 Develop `453428b1ea80d4eb3a694a46840df4de6b41bd35`.
  이 기준에는 411 계약 문서와 290/BE-045 알림 구현이 이미 병합되어 있다.
- 브랜치: `fix/infra-mr-ci-gates-S15P21A308-424`, 기존 승인된 `be-card-scenario` worktree 재사용.
- NFR-026 원문(핵심 계산·제약·카드 입력 검증·AI 설명 근거의 자동 테스트)과 고정 아키텍처의
  GitLab CI 검증 / Jenkins CD 구분을 따른다. 애플리케이션 API·UI·DB·서비스 경계는 변경하지 않는다.

## 변경

1. `.gitlab-ci.yml` workflow 에 `merge_request_event` 를 허용했다.
   기존 Develop/기본 브랜치 검사를 유지하며 일반 작업 브랜치 push 와 태그는 허용하지 않는다.
2. 무거운 job 의 변경 파일 조건은 유지했다. backend 와 contract 는 같은 anchor 를 사용하고
   contract 의 필수 backend artifact 의존관계도 유지한다.
3. parity 는 모든 허용된 파이프라인에서 소스를 검사한다. 문서 전용 MR 에도 실제 검사 결과가 남는다.
   `rules` 없는 job 의 MR 기본 제외 동작을 피하도록 `when: on_success` 를 명시했다.
4. Gradle 에 `--rerun-tasks --no-build-cache` 를 추가했다. 의존성 다운로드 캐시는 유지한다.
5. `frontend/ci/ci-policy.test.ts` 에 실제 YAML/anchor 를 읽는 회귀 검사 20개를 추가했다.
   기존 잠금 파일에 있던 `js-yaml` 4.3.1 을 명시적인 devDependency 로 승격했고 Node 용 tsconfig 에 검사 경로를 추가했다.
   프로덕션 브라우저 코드와 번들에 YAML 파서를 추가하지 않는다.
6. [CI 가이드](../environment/CI-가이드.md)의 오래된 MR 비활성 설명·job/테스트 개수·생성 타입 경로를 바로잡고
   발행 → 실제 MR 실행 → 성공 필수 설정 순서를 기록했다.

## 이번에 직접 실행한 검사

| 검사 | 관찰 결과 |
|---|---|
| 변경 전 CI 규칙 회귀 검사 | 20개 중 15개 실패. MR 전체 미생성, 문서 전용 pipeline 미생성, Gradle 재실행 옵션 누락을 재현 |
| 변경 후 CI 규칙 회귀 검사 | 20개 통과 |
| 프론트 전체 Vitest | 최종 57 files / 657 tests 통과, 새 CI 검사 20개 포함 |
| `tsc -b` | 통과. 초기에는 CI 테스트를 브라우저 tsconfig 대상에 두어 Node 타입 오류가 있었고, 전용 `ci/` 경로와 Node tsconfig 로 수정 후 재검증 |
| oxlint | 오류 0, 기존 경고 2개 (`SocialCallbackScreen.tsx`, `AlertCards.tsx`) |
| `vite build` | 통과. 기존 500 kB 초과 번들 경고 유지 |
| `node docs/reviews/tools/validate-ai-contract-parity.cjs` | 기계 파일 46개 일치 |
| `python infra/seed/tools/generate_seed.py --verify` | 종료 코드 0, 생성 산출물 15개 일치 |
| `git diff --check` | 통과 |
| 의존성·문서 정합 | manifest/lock devDependencies 일치, 기존 resolved packages 변경 없음, 변경 가이드/검증 문서의 상대 파일 링크 존재 |
| 기존 작업 보존 | 원래 418 checkout 의 HEAD/status/20개 파일 해시 및 무관한 `ai.zip` 동일 |

전체 Vitest 에서 기존 jsdom `Window.scrollTo()` 미구현 메시지가 출력되지만 테스트 실패는 없다.
반복 실행 횟수와 이전 290 검증 수를 합산하지 않는다. 전체 테스트의 로컬 로그/JSON 은
workspace 외부 작업 보조 폴더 `.codex-tmp/be424-ci-20260915` 에 보관했다.

규칙 검사는 현재 사용하는 equality/changes/when 만 평가하는 제한된 로컬 모델이다.
MR/branch 변경 경로·문서 전용·API 타입·Seed·혼합 변경·태그·수동/예약 실행과 필수 job 의존관계를 확인한다.
이 결과를 GitLab CI Lint 또는 실제 Runner 실행 성공으로 보고하지 않는다.
이번에는 backend 전체 Gradle/Testcontainers, AI pytest, Compose 실행, `npm ci` 를 다시 실행하지 않았다.
프론트 검사는 기존 설치된 Node 24.19.0 의존성을 사용했고 새 npm 패키지 해석/다운로드는 없었다.

## 실제 서버 확인과 적용에 남은 것

- GitLab 파이프라인 페이지를 브라우저 도구로 열려던 요청이 자동 승인 심사에서 거절됐다.
  요청 URL 은 이 프로젝트의 `lab.ssafy.com/.../-/pipelines` 였지만 심사는 이를
  `project.ssafy.com` 비공개 origin 접근으로 판정하고 현재 업무와의 관련성 미확인을 이유로 들었다.
  이후 사용자가 **GitLab 읽기 전용 재조회**를 명시적으로 허용해 같은 URL 을 다시 요청했지만 재차 거절됐다.
  두 번째 심사는 `lab.ssafy.com`만 승인됐고 별도 비공개 origin 인 `project.ssafy.com`은 명시적 승인이 없다고 설명했다.
  다른 경로나 자격증명 추출로 우회하지 않았다. 해당 origin 에 대한 별도 접근 승인 또는 도구 차단 해소가 필요하다.
- 현재 GitLab 버전, Runner 가용 상태/protected 조건/동시 실행 수,
  Auto-cancel redundant pipelines 와 Pipelines must succeed 의 실제 설정값은 미확인이다.
- 승인 후 서버 CI Lint, 브랜치 발행 후 실제 MR 생성·7개 job·artifact 전달·실패 표시·새 커밋 취소 동작을 확인해야 한다.
  문서 전용 MR 과 변경 영역별 선택도 실제 MR 에서 확인한다.
- 성공 필수 설정은 새 YAML 발행과 MR 실행을 확인한 뒤 적용한다. 기존 MR 도 새 설정이 포함되도록 갱신해야 한다.
  일반 MR 파이프라인은 소스 브랜치 검사이며 대상 브랜치와의 병합 결과 검사까지 의미하지 않는다.
- Jira 자동화의 이슈 오종료 문제, Jenkins 의 CI 부재 시 경고 후 배포 정책은 이번 변경에 포함하지 않는다.
  따라서 424 전체 또는 배포 차단이 완료되었다고 판단하지 않는다.

위 구현 단계에서는 커밋·푸시·MR 생성/병합·Runner/프로젝트 설정 변경·배포를 하지 않았다.

## 2026-09-15 16:30 KST · 승인된 커밋·푸시 전 재검증

사용자 `그럼 커밋 및 푸시해줘` 요청으로 위 구현과 관련 검증 문서를 함께 발행한다.
원격 fetch 를 새로 실행했으며 Develop `453428b`와 HEAD 가 동일해 추가 병합이 필요 없었다.
일반 실행 환경의 Git 네트워크 연결 실패는 허용된 Git fetch 실행으로 해소했다.
이는 Git 원격 최신성 확인이며 앞선 브라우저/GitLab CI 조회 차단을 우회한 것이 아니다.

이번 발행 전 직접 재실행: Vitest **57 files / 657 tests**, 타입 검사·빌드 성공,
린트 오류 0/기존 경고 2, parity **46개**·Seed 생성물 **15개** 일치.
기존 418 HEAD/status/20개 파일 해시와 ai.zip도 다시 확인했다.
로그는 같은 작업 보조 폴더의 `publish-tests.json`, `publish-tests.log`, `publish-types.log`,
`publish-lint.log`, `publish-build.log`로 이전 구현 단계 기록과 구분했다.

실제 GitLab MR/Runner·서버 CI Lint, backend 전체 Gradle/Testcontainers, AI pytest, Compose,
`npm ci`는 이번 발행 준비에서도 다시 실행하지 않았다. 앞선 제한은 유지한다.
MR 인계는 Draft이며 실제 원격 SHA와 푸시 결과는 Git 이력 및 저장소 외부 MR 본문 파일로 확인한다.
MR 생성/병합·프로젝트 설정 변경·배포·Jira 상태 직접 변경은 이번 승인에 포함하지 않는다.

## 문서 정합

수정: CI 가이드, CURRENT_STATE, 이 검증 기록.
유지: NFR/통합 요구사항(요구 자체 변경 없음), 고정 아키텍처(수정 금지), API/ERD/Event/정책/Excel(계약·데이터 변경 없음),
과거 병합된 Specs/검증 이력. CI 가이드의 요구사항 인용만 실제 NFR-026 원문에 맞췄다.

## 2026-09-15 16:46 KST · GitLab 서버 검증 후속 기록

사용자가 추가 도메인 읽기 접근을 허용하고 브라우저에서 직접 로그인했다.
`project.ssafy.com`이 GitLab의 실제 SSAFY 통합 로그인 경로임을 확인했으며 앞선 조회 차단은 해소됐다.
검증 대상 424 원격/로컬 HEAD는 `301b49f15d9d8a730b7182b7303fb62c9aa8c342`, Develop은 `453428b`로 동일했다.

| 직접 확인한 항목 | 결과 |
|---|---|
| 424 브랜치 Pipeline editor 문법 검사 | `Pipeline syntax is correct` |
| 동일 YAML, Develop 선택 후 Validate pipeline | `Simulation completed successfully`, seed-fixture/backend/frontend/ai/compose/contract/parity 7개 job과 rules/needs 평가 성공 |
| 동일 YAML, 424 작업 브랜치 선택 후 Validate pipeline | push 시뮬레이션이 workflow에서 제외됨. 일반 작업 브랜치 push 미실행 정책과 일치하며 MR 이벤트 검증은 아님 |
| Runner #2046 `apseogage-ec2` | UI상 Online/Idle, 버전 19.3.1. Run untagged jobs 켜짐, Protected/Paused 꺼짐, 태그 없음 |
| Runner 접속 시각/자원 | 마지막 표시 contact 16:00:28 KST. 실제 새 job 처리·호스트 concurrent/메모리·GitLab 서버 버전은 미확인 |
| Auto-cancel redundant pipelines | 켜짐 |
| Pipelines must succeed | 꺼짐 |
| Skipped pipelines are considered successful | 꺼짐 |
| 424 MR | 전체 상태 검색 결과 0개, 브랜치의 Create merge request 안내 표시 |

실제 MR을 생성하거나 pipeline/job을 실행·재시도하지 않았다. 서버 시뮬레이션 성공을 실제 Runner 테스트 성공으로 합산하지 않는다.
설정 저장·Runner 권한 변경·MR 생성/병합·배포도 하지 않았다.

### 기존 Develop 실패 확인

424 구현 전의 [Pipeline #196111](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/pipelines/196111),
Develop `453428b`, 15:48:54~16:00:28 KST, 총 11분 33초/queue 1초에서 다음 실패를 직접 읽었다.

- [backend #540873](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/jobs/540873):
  Financial `PosFileImportTransactionTest.simultaneousFilesReconcileNewlySavedIdenticalRows()`가 line 133에서
  `ExecutionException → BusinessException: 서비스가 일시적으로 중단되었습니다.`로 실패했다.
  Financial 로그는 1442 tests/1 failed, GitLab backend 전체 JUnit 요약은 3349 tests/1 failure였다.
  Docker 컨테이너 정리 404 메시지도 있으나 테스트의 근본 원인으로 단정하지 않는다.
- [frontend #540874](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/jobs/540874):
  `social-callback-flow.test.tsx:86`에서 첫 로그인 후 AUTH-04와 AUTH-11 호출을 기대했으나 AUTH-04만 관찰했다.
  결과는 637 tests 중 1 failed/636 passed였다. 앞선 발행 전 로컬 통과와 이번에 조회한 서버 실패를 구분하며 비동기 완료 시점 차이를 추가 조사해야 한다.

두 실패는 424 CI 설정이 들어가기 전 실행이며 해당 테스트/제품 코드를 이번에 수정하지 않았다.
이 결과로 424 또는 Develop CI 전체 성공을 보고하지 않는다.

근거 화면: [424 Pipeline editor](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/ci/editor?branch_name=fix%2Finfra-mr-ci-gates-S15P21A308-424),
[CI 설정](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/settings/ci_cd),
[Runner 설정](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/runners/2046/edit),
[병합 검사 설정](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/settings/merge_requests).

다음 검증에는 Draft MR 생성 후 실제 MR pipeline이 필요하다. 기존 테스트 실패 재현/수정과 병합 성공 필수 설정은 별도로 처리해야 한다.
사용자의 검증 문서 상시 발행 동의에 따라 이 후속 기록과 current-state/CI 가이드 변경을 같은 424 브랜치에 커밋·푸시한다.

## 2026-09-15 16:59 KST · 실제 Draft MR 생성 및 실행 확인

사용자는 준비된 본문으로 Draft MR을 생성하고 CI를 검증하도록 추가 승인했다.
검증 문서 커밋 `bef824362344a148c8e09675a7e8383324edc25c`의 푸시와 원격 SHA 일치를 확인한 뒤
[MR !130](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/merge_requests/130)을 생성했다.
Source는 424 작업 브랜치, Target은 Develop이며 생성 시 커밋 2개·변경 파일 8개, Assignee 박재명·Reviewer 최태선을 확인했다.
Draft 상태를 유지하며 source branch 자동 삭제는 선택하지 않았다. 병합·설정 변경은 하지 않았다.

[Pipeline #196451](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/pipelines/196451)은 16:57:55 KST에 생성됐고
`merge request` 배지, commit `bef82436`, queue 2초, 7개 job을 직접 확인했다.

| Job | ID | 첫 실행 확인 상태 |
|---|---|---|
| seed-fixture | 542093 | Passed |
| backend | 542094 | Running |
| frontend | 542095 | Running |
| ai | 542096 | Pending |
| compose | 542097 | Pending |
| contract | 542098 | Created |
| parity | 542099 | Pending |

이는 서버 시뮬레이션을 넘어 실제 MR 파이프라인 생성·Runner 수신이 확인된 결과다. 전체 테스트 통과나 artifact 전달 성공을 뜻하지 않는다.
이 기록을 발행한 뒤 새 커밋에 대한 이전 pipeline 자동 취소와 최신 pipeline 최종 상태를 확인한다.
최종 실행 결과는 [MR의 Pipelines 탭](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/merge_requests/130/pipelines)과
MR 본문 후속 결과를 기준으로 인계한다. 실행 결과 기록 자체로 또 파이프라인을 만드는 반복 발행은 하지 않는다.

## 2026-09-16 09:23 KST · 실패 수정이 병합된 Develop 반영

사용자가 실패한 MR !130의 수정·커밋·푸시를 요청했고, 별도 작업 폴더 생성 및 최신 Develop의
424 로컬 병합을 명시 승인했다. 원격 fetch에서 424 `ad2ff55`와 Develop `e192e63`은 각각 3/16개
독자 커밋이 있었으며, 사전 merge-tree와 실제 `--no-commit` 병합 모두 충돌이 없었다.
병합 직후 tree는 `186ef9393736feb8dc37741dafdb664c2088cc89`이며 backend와 고정 아키텍처는 Develop과 동일하다.

### 원격 실패와 적용한 수정

- 실제 MR [Pipeline #196481](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/pipelines/196481)은
  수정 전 소스 `ad2ff55`에서 backend JUnit 3,349개 중 POS 동시 Import 1개가 실패했다.
  frontend·AI·Compose·Seed·parity는 통과했고 backend에 의존하는 contract는 미실행이었다.
- 근본 원인은 V7의 소스별 RUNNING 하나 제약이 서로 다른 파일 Import까지 차단한 것이다.
  Develop에 병합된 BE-013의 `dff4df3`이 V10에서 파일 ID가 있는 IMPORT를 파일별 실행 제한으로
  구분하고 일반 수집 조회/선점에서 IMPORT를 제외했다. [이미 병합된 수정 기록](2026-09-15-import-concurrency-fix.md)을 따른다.
- 이 수정과 최신 Develop을 424에 그대로 반영했다. 새 제품 코드, 추가 migration, 테스트 제외,
  allow_failure, CI 오류 무시는 추가하지 않았다. 파일 원본 준비의 병렬성과 기존 원자 저장/중복 방지를 유지한다.
- 앞서 다른 241 작업 폴더에서 준비한 QUEUED/nack 방식의 대안은 이번 병합에 포함하지 않는다.
  그 폴더의 미커밋 변경과 원래 418 작업/ai.zip은 보존한다.

### 이번 로컬 실행

| 검사 | 직접 관찰한 결과 |
|---|---|
| 새 작업 폴더 npm ci | 잠금 파일 기준 259개 설치, 성공. 번들 Node 24와 임시 npm 11.19.1 사용, 전역 설정 변경 없음 |
| 프론트 전체 | 57 files / 657 tests, 실패·pending 0. CI 규칙 20개 포함 |
| 타입 / 린트 / 빌드 | 타입·빌드 성공, 린트 오류 0/기존 경고 2. 기존 scrollTo 및 큰 번들 경고 유지 |
| AI 계약 parity / Seed | 46개 기계 파일 일치 / 15개 생성 산출물 일치 |
| Financial Java 컴파일 / bootJar | 완료. 전체 Gradle 실행 성공과는 구분한다 |
| Financial 전체 테스트 | 239 suites / 1,433 tests, 523 failed. PostgreSQL/Redis/Kafka 컨테이너 시작 전 Docker 연결 실패로 Spring context 검사들이 연쇄 실패. 새 코드 검증 통과로 보고하지 않는다 |

Financial 명령은 Java 21, 기존 UTF-8 컴파일 init script와
`:financial-service:test :financial-service:bootJar --rerun-tasks --no-build-cache --max-workers=2`를 사용했다.
실제 금융망 쓰기 태그는 기존대로 제외했다. 이 기록의 로컬 테스트는 전날 241의 1,443개 및
BE-013 작성자의 1,498개 성공 기록과 다른 실행이며 건수를 합산하거나 성공을 전용하지 않는다.

Docker API의 `dockerDesktopLinuxEngine` 파이프가 없었고 `docker desktop status`도 미기동을 반환했다.
기존 Desktop을 시작했지만 로그에 `initializing Inference manager` 및
`dockerInference: The file cannot be accessed by the system` 오류가 기록됐다.
해당 항목은 2026-09-15 09:25의 0바이트 reparse 항목이었다. 이번에 시작했다 실패한 프로세스만
종료하고 임시 소켓의 보존 이동/이름 변경을 시도했으나 OS가 거부했다. 소켓 삭제, 설정 수정,
factory reset, 컨테이너·볼륨 초기화는 하지 않았다. 로컬 Docker 복구는 이 MR 변경과 구분한다.

로컬 증거는 저장소 밖 `.codex-tmp/be424-ci-fix-20260916/`의 financial-full.log, npm-ci.log,
frontend-tests.json/log, frontend-typecheck.log, frontend-lint.log, frontend-build.log에 보관한다.
이 실패는 실제 GitLab Runner의 재실행으로 검증하며, 성공을 확인하기 전 Draft를 유지한다.
새 파이프라인의 SHA·각 job 최종 결과·contract artifact 전달은 MR 본문에 후속 기록한다.
기록 자체를 재커밋하며 동일 CI를 무한 재실행하지 않는다.

## 2026-09-16 09:47 KST · 원격 backend 성공과 계약 출력 순서 수정

`fa7faa41`의 [Pipeline #197441](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/pipelines/197441)은
09:25:31~09:38:04 KST에 실행됐다. backend #545356은 Passed이며 Tests 탭에서 3,414 tests,
0 failures / 0 errors / 0 skipped / 100% success를 직접 확인했다. frontend #545357, ai #545358,
compose #545359, seed-fixture #545355, parity #545361도 Passed다.
이는 로컬 Docker 실패와 별개의 실제 Runner 검증이며 이전 POS 동시 Import 실패를 해소했다.

[contract #545360](https://lab.ssafy.com/s15-fintech-finance-sub1/S15P21A308/-/jobs/545360)은 backend artifact를
정상 수신하고 openapi-typescript 7.13.0으로 타입을 생성한 뒤 `git diff --exit-code`에서 실패했다.
로그의 유일한 차이는 JsonNode의 string/valueNode/숫자 관련 속성 출력 순서이며 필드와 타입은 같았다.
현재 생성기에 정렬 옵션이 없어 실행 환경의 명세 속성 탐색 순서가 그대로 출력되는 문제다.

수정은 frontend/package.json의 URL/파일 생성 경로 양쪽에 `--alphabetize`를 적용하고 생성 타입을 갱신하는 것이다.
CI 실패 무시, 테스트 제외, API/DB/서비스 경계 변경은 없다. 실제 CLI를 실행하는 회귀 테스트 2개는
수정 전 동일 속성의 순서 변경으로 실패했고 수정 후 통과했다. 실제 boolean→string 변경은 계속 출력 차이를 만든다.

로컬 Docker가 시작되지 않아 기존 241 폴더의 OpenAPI 산출물을 읽기 전용으로 사용했다.
우선 정렬 없이 재생성하여 현재 커밋의 schema.d.ts와 diff 0임을 확인한 뒤 정렬 옵션을 적용했다.
재생성 전후 TypeScript AST를 멤버 순서/주석만 정규화해 비교한 결과 동일하다.
이는 새로운 Gateway 실행으로 명세를 수집했다는 뜻이 아니며, 최종 일치는 새 CI의 실제 backend artifact로 검증한다.

직접 실행 결과: 프론트 58 files / 659 tests, CI 전용 22 tests 포함 전부 통과. 타입 검사 및 빌드 성공,
린트 오류 0/기존 경고 2. 잠금 파일과 backend 코드는 이번 후속 수정에서 바꾸지 않았다.
로컬 자료는 `.codex-tmp/be424-ci-fix-20260916/`의 frontend-final-tests.json/log,
frontend-final-build.log, check-schema-order.cjs, schema-local-unsorted.d.ts에 보관한다.
이번 변경·검증 문서를 추가 커밋·푸시하고, 최종 원격 결과는 MR 본문에 기록한다.
