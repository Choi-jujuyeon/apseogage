# CI 가이드

> **CI 가 빨간 X 로 떴을 때 뭘 보면 되는지**를 정리한 문서입니다.
> 파이프라인 정의는 저장소 루트의 `.gitlab-ci.yml` 하나입니다.
>
> **2026-09-15 · S15P21A308-424 / NFR-026**: MR 생성·갱신과 `Develop`/기본 브랜치에서 검사하도록 변경했습니다.
> 이 문서는 해당 변경이 포함된 브랜치의 동작입니다. 발행·Runner 실행·프로젝트 설정 적용 여부는
> [424 검증 기록](../reviews/2026-09-15-mr-ci-nfr026-verification.md)을 확인합니다.

---

## CI 가 하는 일

MR 을 열거나 갱신하면 GitLab 이 변경 영역의 검사를 실행합니다. 병합 후 `Develop` 검사도 유지합니다.

왜 필요하냐면 — 사람은 "내가 고친 부분"만 확인합니다. 내가 고친 코드가 **남의 코드를 깼는지**는
전체 테스트를 돌려보기 전엔 모릅니다. 그런데 매번 전체를 돌리는 사람은 없습니다.

그래서 기계에게 시킵니다. 그게 CI 입니다.

요구사항 문서의 `NFR-026` 은 이렇게 쓰여 있습니다.

| ID | 항목 | 검증 방법 |
|---|---|---|
| NFR-026 | 핵심 계산·제약·카드 입력 검증·AI 설명 근거에 자동 테스트가 있어야 한다 | **CI 통과** |

즉 CI 는 "있으면 좋은 것"이 아니라 요구사항의 **합격 기준 그 자체**입니다.

---

## 지금 CI 가 검사하는 것

정의된 job 은 7개입니다. 무거운 검사는 변경 영역에 따라 선택하고, 가벼운 `parity` 는 항상 실행합니다.
`contract` 는 `backend` 성공과 OpenAPI artifact 를 기다립니다. 다른 작업의 실행 시점은 stage/needs 와 Runner 가용량을 따릅니다.
현재 Runner 수·동시 실행 수는 GitLab/운영 설정에서 별도로 확인합니다. 과거 기록을 현재 운영값으로 단정하지 않습니다.

| job | 검사 내용 | 언제 도나 |
|---|---|---|
| **seed-fixture** | 생성기와 커밋된 Seed 산출물 일치 | `infra/seed/**` 변경 |
| **backend** | `./gradlew test --rerun-tasks --no-build-cache` — 단위 + 통합 테스트 실제 실행 | backend·Gradle·Seed·공개 API 타입 변경 |
| **frontend** | `npm ci` → 타입검사 → 린트 → 테스트 → 빌드 (CI 선택 규칙 회귀 검사 포함) | `frontend/**` 변경 |
| **ai** | `uv sync --frozen` → `pytest` | `ai/**` 변경 |
| **compose** | `docker compose config` — local / prod 양쪽 | compose·`infra/**`·`.env.example` 변경 |
| **contract** | backend OpenAPI 명세 ↔ 프론트 타입 드리프트 | backend 와 같은 조건 |
| **parity** | AI 계약 검증 코드의 서비스 간 복제 정합 | 허용된 모든 파이프라인 |

`.gitlab-ci.yml` 변경은 7개 검사를 모두 선택합니다. 테스트 개수는 각 실행의 리포트를 확인합니다.

### backend 안에는 이런 것들이 들어 있습니다

| 종류 | 뭘 막는가 |
|---|---|
| ArchUnit 규칙 | Scenario 가 Financial 스키마를 직접 조회하는 것 같은 **아키텍처 경계 위반** |
| 공통 에러 응답 | 컨트롤러마다 다른 형식으로 오류를 내는 것 (API 공통규약 §8.1) |
| 엔진 결정론 | 같은 입력인데 결과가 달라지는 것 (`NFR-001`) |
| 멱등성 | 같은 이벤트를 두 번 처리해서 금액이 두 배가 되는 것 (`NFR-003`) |
| Flyway 마이그레이션 | 마이그레이션 SQL 이 실제로 안 도는 것 |

---

## 언제 도는가

```
MR 생성·새 커밋 push          →  변경 영역 검사 + parity
Develop / 기본 브랜치 push    →  변경 영역 검사 + parity
일반 작업 브랜치 push         →  별도 push 파이프라인 없음
태그 push                    →  없음
```

MR 파이프라인은 `CI_PIPELINE_SOURCE == "merge_request_event"` 로 허용합니다.
일반 작업 브랜치 push 는 workflow 에서 제외하므로 같은 작업 브랜치에 push/MR 파이프라인이 중복 생성되지 않습니다.
`Develop`/기본 브랜치의 기존 수동·예약 실행은 유지합니다. push/MR 비교 정보가 없는 실행에서는 `changes` 가 참으로 평가되어 전체 검사가 선택될 수 있습니다.

MR 의 변경 파일은 대상 브랜치와 비교하고, branch push 는 이전 커밋과 비교합니다.
일반 MR 파이프라인은 소스 브랜치를 검사하므로 대상 브랜치와 합친 결과의 검증까지 자동 보장하지 않습니다.
병합 직전 최신 대상과의 호환성을 확인합니다. Merged results pipelines 활성화는 이번 변경에 포함하지 않습니다.

문서만 변경한 경우에도 `parity` 가 실행되어 빈 파이프라인으로 남지 않습니다.
`parity.rules` 를 지우면 규칙 없는 job 의 기본 MR 제외 동작이 적용되므로 `when: on_success` 를 명시합니다.
프로젝트의 `Auto-cancel redundant pipelines` 설정과 모든 job 의 `interruptible: true` 를 함께 사용하면
같은 브랜치/MR 에 새 커밋이 왔을 때 오래된 실행을 줄일 수 있습니다. 서로 다른 MR 을 모두 취소하는 기능은 아닙니다.

설정의 근거는 GitLab 공식 [MR 파이프라인](https://docs.gitlab.com/ci/pipelines/merge_request_pipelines/),
[job rules](https://docs.gitlab.com/ci/jobs/job_rules/), [파이프라인 설정](https://docs.gitlab.com/ci/pipelines/settings/)입니다.

---

## 빨간 X 가 떴을 때

### 1. 어떤 job 이 실패했는지 먼저 봅니다

MR 화면 하단에 job 이름이 뜹니다. 이름만 봐도 범위가 좁혀집니다.

### 2. backend 라면 — 로그를 먼저 뒤지지 마세요

MR 화면에 **실패한 테스트 이름이 직접 표시됩니다.** (`Tests` 탭)
JUnit 리포트를 아티팩트로 올려두기 때문입니다.

로컬에서 그 테스트만 다시 돌려봅니다.

```bash
./gradlew :simulation-service:test --tests '*MoneyTest'
```

### 3. frontend 라면 — 어느 스텝인지 봅니다

| 실패 스텝 | 의미 |
|---|---|
| `npm ci` | `package-lock.json` 이 `package.json` 과 안 맞습니다. `npm install` 후 lock 파일도 커밋했는지 확인 |
| `npm run typecheck` | **타입 에러입니다.** `vite build` 는 타입 에러를 무시하고 성공하기 때문에 이 스텝을 따로 둡니다 |
| `npm run lint` | oxlint 규칙 위반 |
| `npm test` | vitest 실패 |
| `npm run build` | 번들 단계 실패 (여기까지 왔다면 타입은 통과한 것) |

### 4. ai 라면

`uv sync --frozen` 실패는 대개 **`pyproject.toml` 을 고치고 `uv.lock` 을 같이 커밋하지 않은 경우**입니다.
로컬에서 `uv lock` 후 두 파일을 같이 커밋합니다.

### 5. compose 라면 — 십중팔구 `.env.example`

이 job 의 진짜 목적은 YAML 문법 검사가 아니라 **`.env.example` 이 최신인지** 확인하는 것입니다.

`docker-compose.*.yml` 에 새 환경변수를 추가했는데 `.env.example` 에 안 적으면 여기서 실패합니다.
그대로 두면 팀원은 clone 하고 기동할 때가 되어서야 그 사실을 알게 됩니다.

**compose 에 환경변수를 추가했으면 `.env.example` 에도 반드시 같은 키를 추가하세요.**

로컬에서 CI 와 똑같이 재현하는 법:

```bash
cp .env.example .env.ci
sed -i 's/^\([A-Z_][A-Z0-9_]*\)=$/\1=ci-placeholder/' .env.ci
docker compose --env-file .env.ci -f docker-compose.local.yml config -q
docker compose --env-file .env.ci -f docker-compose.prod.yml config -q
```

(`.env.ci` 는 `.gitignore` 의 `.env.*` 규칙에 걸려 커밋되지 않습니다)

---

## 올리기 전에 로컬에서 미리 돌리기

CI 를 기다리는 것보다 빠릅니다. CI 와 **같은 명령**입니다.

```bash
# backend (실제 실행 시간은 테스트와 Docker 상태에 따라 다름)
./gradlew test --rerun-tasks --no-build-cache

# frontend
cd frontend && npm ci && npm run typecheck && npm run lint && npm test && npm run build

# ai
cd ai/ai-service && uv sync --frozen && uv run pytest
```

CI 선택 규칙만 빠르게 확인하려면 `frontend` 에서 `npm test -- ci/ci-policy.test.ts` 를 실행합니다.
실제 YAML 과 anchor 를 읽어 MR·push·문서 전용 변경·job 의존관계를 확인하는 제한된 로컬 규칙 모델입니다.
GitLab CI Lint, 실제 MR 생성, Runner 실행을 대체하지 않습니다. 새로운 rules 문법을 추가하면 서버 검증도 필요합니다.

backend 통합 테스트는 Testcontainers 가 PostgreSQL / Kafka 컨테이너를 띄우므로
**Docker Desktop 이 켜져 있어야** 합니다.

---

## 실패한 CI 를 통과시키는 방법

**테스트를 고치지 말고 코드를 고칩니다.**

특히 계산 결과가 안 맞아서 실패했을 때, 기대값을 실제값으로 바꿔서 통과시키면 안 됩니다.
그 테스트들은 `NFR-001`(결정론) · `NFR-002`(골든 데이터셋) · `NFR-003`(멱등성)을 지키려고 있는 것이고,
**금액이 조용히 틀어지는 것을 막는 마지막 방어선**입니다.

값을 바꿔야 할 정당한 이유가 있다면 MR 설명에 그 이유를 적습니다.

---

## 병합 후 Jenkins 검증과의 관계

MR 검사와 별도로, 기존 `Jenkinsfile` 은 배포 대상 커밋의 CI 결과를 확인합니다.
이번 424 변경은 Jenkins·이미지 빌드·배포 절차를 수정하지 않습니다.
실패한 MR 의 병합 자체를 막으려면 아래 적용 순서에 따라 `Pipelines must succeed` 를 별도로 켜야 합니다.

```
머지 → Develop
        ├─ GitLab CI  (검증)
        └─ Jenkins    ── CI 결과 조회 ──> 통과일 때만 배포
```

Jenkins 가 `소스 갱신` 뒤 `CI 검증` 스테이지에서 그 커밋의 파이프라인 상태를 GitLab API 로
확인합니다. 상태별 동작은 이렇습니다.

| CI 상태 | Jenkins |
|---|---|
| `success` | 배포 진행 |
| `running` · `pending` | 끝날 때까지 대기 (최대 30분) |
| `failed` | **배포 안 함. Jenkins 빨간불** |
| `canceled` · `skipped` | 이 빌드는 넘김 (더 새 커밋이 온다는 뜻) |
| 파이프라인 없음 | 3분 기다린 뒤 경고와 함께 배포 (노란불) |

**머지 직후 배포가 바로 안 나가는 것이 정상입니다.** CI 가 끝나야 시작합니다.

`canceled`/`skipped` 가 항상 새 커밋의 존재를 뜻하지는 않습니다. 수동 취소나 `[ci skip]` 여부도 확인합니다.
문서 변경도 이제 `parity` 파이프라인을 생성하므로 "문서만 변경해서 파이프라인 없음"은 정상 예외가 아닙니다.
기존 Jenkins 의 파이프라인 부재 시 경고 후 배포 정책은 남아 있습니다. 따라서 모든 경우의 배포 차단을 보장한다고 보고하지 않습니다.

> 이 검증에는 `read_api` 스코프를 가진 Access Token 이 필요합니다.
> Jenkins Credential `gitlab-api-token` 으로 등록돼 있습니다 (EC2 배포 런북 §7-5).
> 기존 `gitlab-deploy-token` 은 Deploy Token 이라 API 를 호출할 수 없습니다.

---

## 아직 안 하는 것

| 항목 | 언제 |
|---|---|
| 이미지 빌드 · Registry Push · 배포 | 기존 Jenkins/CD 의 책임이며 GitLab CI job 에 추가하지 않음 |
| 실제 MR Runner 실행·설정 검증 | 424 발행/접근 확인 후 수행, 로컬 검사와 구분 |
| Merged results pipelines·Jira 자동화 규칙 수정 | 이번 CI 설정 변경 범위 밖 |

Seed/Engine 골든 검증과 OpenAPI 계약 드리프트 검사는 이미 등록되어 있으므로 새로 만드는 업무가 아닙니다.

**커버리지 게이트는 넣지 않습니다.** 요구사항에 없고, 스켈레톤 단계의 커버리지 임계값은
의미 없는 숫자 맞추기를 유발합니다.

---

## Runner 관련 (관리자용)

### MR CI 적용 순서 — S15P21A308-424 / NFR-026

1. 변경 YAML 을 해당 GitLab 버전의 CI Lint 에서 검증한 뒤 승인된 424 브랜치를 발행합니다.
2. 424 MR 에서 실제 `merge_request_event` 파이프라인과 7개 job 생성을 확인합니다.
   `contract` 가 backend artifact 를 받아야 하며, backend 테스트가 UP-TO-DATE/FROM-CACHE 로 끝나면 완료로 보지 않습니다.
3. Runner 가 MR 소스 브랜치의 job 을 받을 수 있는지 확인합니다. protected-only Runner/변수의 접근 조건과
   dind 사용 가능 여부를 점검하되 운영 비밀값 공개, Runner 권한 확대, 동시 실행 수 증가는 자동으로 하지 않습니다.
4. 설정 병합 후 기존 MR 은 대상 브랜치를 갱신해야 새 YAML 을 사용합니다. 문서 전용 MR 은 parity 만,
   backend MR 은 backend·contract·parity, 실패한 검사는 실패 상태로 표시되는지 실제로 확인합니다.
5. MR 파이프라인이 정상 생성·실행되는 것을 확인한 다음 `Settings > Merge requests > Pipelines must succeed` 를 적용합니다.
   설정을 먼저 켜면 아직 새 YAML 이 없는 MR 이 파이프라인을 생성하지 못한 채 막힐 수 있습니다.
   검사 실패를 `allow_failure` 로 숨기거나 skipped pipeline 을 성공으로 취급해 우회하지 않습니다.
6. `Auto-cancel redundant pipelines` 를 확인하고 같은 MR 에 새 커밋을 올렸을 때 이전 실행이 취소되는지 검증합니다.
   Runner 대기/실행 시간을 측정해 기존 자원 한도 내 운영 가능 여부를 확인합니다.

위 원격 발행·프로젝트 설정 변경은 각각 승인이 필요한 단계입니다. 이 문서 갱신만으로 적용되지는 않습니다.
2026-09-15 후속 조회에서 Runner #2046은 UI상 Online/Idle, untagged 허용·Protected/Paused 해제,
Auto-cancel 켜짐·Pipelines must succeed 꺼짐을 확인했습니다. Runner 버전은 19.3.1이며 GitLab 서버 버전과
호스트 동시 실행/메모리는 미확인입니다. 424 YAML의 서버 문법·Develop 조건 시뮬레이션은 통과했지만 실제 MR 실행은 남아 있습니다.
현재 관찰과 기존 Develop 테스트 실패는 [424 검증 기록](../reviews/2026-09-15-mr-ci-nfr026-verification.md)의 후속 기록을 따릅니다.
CI Lint 의 기본 시뮬레이션은 기본 브랜치 push 를 가정하므로 실제 MR 이벤트 검증도 필요합니다
([공식 CI Lint 설명](https://docs.gitlab.com/ci/yaml/lint/)).

### 바뀐 영역만 검사합니다

`rules:changes` 로 job 별 실행 조건을 걸었습니다.
README 오타 하나에 무거운 통합테스트가 도는 일을 막습니다.

| 고친 것 | 도는 job |
|---|---|
| 문서만 | parity |
| `frontend/**` (공개 API 타입 제외) | frontend + parity |
| `frontend/src/shared/api/**` | backend → contract + frontend + parity |
| `ai/**` | ai + parity |
| `backend/**`, Gradle 설정/wrapper | backend → contract + parity |
| `infra/seed/**` | seed-fixture + backend → contract + compose + parity |
| 그 외 `infra/**`, compose, `.env.example` | compose + parity |
| `.gitlab-ci.yml` | **전부** (파이프라인 정의 변경은 반드시 검증) |

> ⚠ **`contract` 의 조건은 `backend` 의 부분집합이어야 합니다.**
> `contract` 는 `backend` 의 artifact(`build/openapi.json`)를 받습니다.
> `backend` 가 skip 되면 artifact 가 없어 `contract` 가 실패합니다.
> 그래서 `frontend/src/shared/api/**` 를 `backend` 목록에도 넣어두었습니다 —
> 생성 파일을 손으로 고친 경우에도 `backend` 가 같이 돌아야 드리프트 검사가 성립합니다.
> **`contract` 의 경로를 늘릴 때는 `backend` 에도 같이 넣으십시오.**

### API 타입의 속성 순서만 달라 contract가 실패한다면

`api:types`와 `api:types:file`은 모두 `openapi-typescript --alphabetize`로 객체 키를 정렬합니다.
JVM의 속성 탐색 순서가 달라도 같은 API 명세는 같은 타입 파일을 생성하도록 두 경로의 옵션을 유지합니다.
`frontend/ci/api-types.test.ts`는 실제 CLI로 순서가 다른 입력의 일치와 실제 타입 변경의 불일치를 검사합니다.
생성 파일을 손으로 재배열하거나 `git diff` 검사를 제거하지 말고, backend 산출물에서 `npm run api:types:file`로 재생성합니다.

### backend job 은 Docker 가 필요합니다

Testcontainers 가 PostgreSQL / Kafka 컨테이너를 띄우기 때문에,
GitLab Runner 안에서 Docker 를 쓸 수 있어야 합니다 (`docker:28-dind` 서비스).

**dind 는 Runner 가 `privileged = true` 여야 동작합니다.**

### backend job 만 실패하고 로그에 Docker 연결 오류가 뜬다면

Runner 가 privileged 가 아니거나 dind 를 못 씁니다. 선택지는 둘입니다.

1. 팀 EC2 에 Runner 를 직접 등록한다 (`docker` executor + `privileged = true`)
2. backend job 을 **Docker 가 필요 없는 테스트만** 돌도록 축소한다

**과거 구축 기록 (2026-09-01, 현재값 재확인 필요)**: 1번으로 해결했습니다. 당시 SSAFY GitLab 에는 이 프로젝트가 쓸 수 있는
Runner 가 하나도 없어서(Instance/Group/Project 전부 비어 있음) 팀 EC2 에 직접 등록했습니다.

```toml
# /home/ubuntu/gitlab-runner-config/config.toml
concurrent = 2                # job 2개 병렬. 3 은 하지 마십시오 (아래 참고)
[runners.docker]
  privileged = true           # dind 에 필요
  volumes = ["/cache"]        # 호스트 docker.sock 을 job 에 넣지 않습니다
```

> ⚠ **job 컨테이너에 `/var/run/docker.sock` 을 마운트하지 마십시오.**
> Testcontainers 가 호스트 데몬에 컨테이너를 만들어놓고 접속은 dind(`docker`)로 시도해
> `ConnectException` 이 납니다. 실제로 겪은 문제입니다.
> `.gitlab-ci.yml` 이 `docker:28-dind` 를 service 로 띄우고 `DOCKER_HOST=tcp://docker:2375` 를 쓰므로
> 소켓을 따로 넣을 이유가 없습니다. 보안상으로도 job 스크립트가 운영 컨테이너를 조작할 수 있게 됩니다.

아래 자원 값은 2026-09-01 당시 기록입니다. 운영과 Runner 가 같은 EC2 를 사용하므로
MR 활성화를 이유로 기존 `concurrent = 2` 를 올리지 않습니다. 현재 컨테이너 수·사용량은 따로 측정합니다.

| | 메모리 |
|---|---|
| 운영 컨테이너 11개 | 5.4GB (`mem_limit` 합계) |
| backend job (Testcontainers 포함) | 약 3.3GB |
| frontend / ai / compose | 각 1GB 미만 |
| 전체 | 15GB |

같은 파이프라인의 job 2개가 동시에 돌면 약 9.2GB 로 여유가 있습니다.
3 으로 올리면 Jenkins 배포 빌드까지 겹칠 때 넘칩니다.

컨테이너 `mem_limit` 만으로 호스트 메모리 고갈 때 운영 프로세스가 보호된다고 보장할 수는 없습니다.
CI 활성화 후 실제 메모리와 Runner 대기 시간을 확인해야 합니다.

2번으로 축소해도 CI 는 여전히 의미가 있습니다.
ArchUnit 아키텍처 규칙, 공통 에러 응답 규약, 엔진 결정론 테스트는 전부 Docker 없이 돕니다.
즉 **경계 위반과 계산 회귀는 Runner 가 빈약해도 잡힙니다.**

### 캐시

`.gradle/caches/modules-2` (의존성 jar) 와 `.gradle/wrapper` 만 캐시합니다.

`.gradle/caches` 를 통째로 캐시하면 Gradle **build-cache** 까지 잡혀서
테스트가 `FROM-CACHE` 로 **실행되지 않고 통과 처리**됩니다.
CI 의 목적은 테스트를 실제로 돌리는 것이므로 그러면 안 됩니다.
`--rerun-tasks --no-build-cache` 도 명시해 UP-TO-DATE 판정과 build-cache 결과 재사용을 막습니다.
의존성 다운로드 캐시는 유지하므로 매번 의존성을 새로 받을 필요는 없습니다.
