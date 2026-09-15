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
