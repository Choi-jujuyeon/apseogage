# 앞서가게

> 자영업자의 금융·매출 데이터를 Cashflow 중심 **Financial Twin** 으로 복제하고,
> 카드 라이브러리와 직접 입력으로 미래 계획을 **Decision Card / 실행 조건** 으로 구성한 뒤
> 여러 미래를 시뮬레이션해 **언제·얼마가 부족한지와 대안** 을 계산하는 AI CFO 서비스.

**제1원칙: 숫자 판정은 Backend, 의미 해석은 AI.**

---

## 시작하기 (clone 후 15분)

### 0. 사전 준비

| 도구 | 버전 | 확인 |
|---|---|---|
| JDK | **Temurin 21** | `java -version` |
| Node | **24 LTS** | `node -v` |
| Python | **3.12** + `uv` | `python --version` · `uv --version` |
| Docker Desktop | 최신 | `docker info` |

> **Windows 사용자 주의 — 경로를 짧게 잡는다.**
> 이 저장소의 가장 긴 파일 경로가 129자다. 깊은 폴더(`문서\SSAFY\2학기\...`)에 clone 하면
> Windows MAX_PATH(260자)에 걸려 **일부 파일이 조용히 체크아웃되지 않는다.**
> `C:\dev\` 같은 짧은 경로에 두거나, 아래를 한 번 실행한다.
> ```bash
> git config --global core.longpaths true
> ```
> 이미 clone 했다면 `git status` 가 깨끗한지 확인한다. 삭제로 표시된 파일이 있으면 다시 clone 한다.

### 1. 환경변수

```bash
cp .env.example .env
```

**복사만 하면 안 된다.** 값이 비어 있는 항목을 채워야 컨테이너가 뜬다.
지금 단계에서 반드시 필요한 것은 아래 5개다. 로컬용이라 뻔한 값이어도 된다.

```bash
POSTGRES_PASSWORD=localdev
EDGE_DB_PASSWORD=localdev_edge
FINANCIAL_DB_PASSWORD=localdev_financial
SCENARIO_DB_PASSWORD=localdev_scenario
NOTIFICATION_DB_PASSWORD=localdev_notification
```

나머지(`JWT_SECRET`·`LLM_API_KEY` 등)는 Phase 4 에서 채운다.

> `.env` 는 커밋되지 않는다. `.env.example` 만 공유한다.
> 값이 비어 있으면 `docker compose` 가 컨테이너를 띄우기 **전에** 거부한다 —
> 빈 값으로 넘어가면 나중에 `password authentication failed` 라는 엉뚱한 에러로 나타나기 때문이다.

### 2. 인프라 기동

```bash
docker compose -f docker-compose.local.yml up -d
```

PostgreSQL · Redis · Kafka · MinIO 4개가 뜬다 (~1.4GB). 앱은 뜨지 않는다.

```bash
docker compose -f docker-compose.local.yml ps    # 4개 모두 healthy 확인
```

### 3. Kafka 토픽 생성

**자동으로 만들어지지 않는다.** `auto.create.topics.enable=false` 이기 때문이다 —
오타 난 토픽이 조용히 생기면 Producer 는 성공하고 Consumer 는 영원히 기다린다.

```bash
docker exec -i apseogage-kafka bash < infra/kafka/create-topics.sh
```

Windows PowerShell 은 파이프에 BOM 을 붙여 shebang 이 깨진다. 이렇게 한다.

```powershell
docker cp infra\kafka\create-topics.sh apseogage-kafka:/tmp/create-topics.sh
docker exec apseogage-kafka bash /tmp/create-topics.sh
```

멱등하다. 여러 번 돌려도 된다.

### 4. 앱 실행

**인프라만 Docker, 앱은 IDE 에서 띄운다.** 코드 고칠 때마다 이미지를 다시 빌드하지 않기 위해서다.

```bash
# 환경변수를 셸에 올리고 실행
set -a && . ./.env && set +a
export SPRING_PROFILES_ACTIVE=local
./gradlew :edge-api:bootRun
```

IDE(IntelliJ / VSCode)에서 실행할 때는 두 가지를 설정한다.

- VM options 또는 환경변수: `SPRING_PROFILES_ACTIVE=local`
- `.env` 파일을 환경변수로 로드 (VSCode `launch.json` 의 `envFile`, IntelliJ 의 EnvFile 플러그인)

첫 실행 시 **Flyway 가 자기 스키마에 테이블을 만든다.** 로그에 `Successfully applied` 가 보이면 된다.

| 서비스 | 포트 | 스키마 |
|---|---|---|
| edge-api | 8080 | `core` |
| financial-service | 8081 | `financial` |
| scenario-service | 8082 | `simulation` |
| notification-service | 8083 | `notification` |
| ai-service | 8000 | (DB 없음) |

### 5. 확인

```bash
./gradlew test                          # 백엔드 120개
cd frontend && npm ci && npm test -- --run   # 21개
cd ai/ai-service && uv sync && uv run pytest # 2개
```

전부 통과하면 개발을 시작할 수 있다.

---

## 어디에 코드를 쓰는가

**기능 우선 구조**다. `{서비스}/{기능}/{domain,application,infrastructure,presentation}`

```
backend/financial-service/src/main/java/com/ssafy/apseogage/financial/
├── transaction/          ← 기능 폴더. 여기 안에서 4레이어로 나눈다
│   ├── domain/
│   ├── application/
│   ├── infrastructure/
│   ├── presentation/
│   └── README.md         ← 담당 요구사항 ID · 업무 규칙 · 담당 테이블
├── twin/
├── outbox/               ← 레퍼런스 B. 4레이어 예시
└── common/               ← 이 서비스 안에서만 공유
```

**`domain/` · `application/` 을 서비스 최상위에 두지 않는다.**
레이어 우선 구조는 기능 하나를 고칠 때 4개 폴더를 오가게 만들고, 여러 명이 같은 폴더에서 충돌한다.

각 기능 폴더의 `README.md` 를 먼저 읽는다. 담당 요구사항 ID 와 업무 규칙, **담당 테이블**이 적혀 있다.

### 두 개의 레퍼런스

새로 쓸 때 이 둘을 본다.

| | 위치 | 무엇의 예시인가 |
|---|---|---|
| **A** | `scenario/engine/domain/` | 순수 도메인. Spring·JPA·시계 의존 0. 컨테이너 없이 테스트가 돈다 |
| **B** | `financial/outbox/` | 4레이어 CRUD + Transactional Outbox |

---

## 반드시 지켜야 하는 것

이 규칙들은 문서가 아니라 **`./gradlew test` 가 막는다** (`ArchitectureRulesTest`).

| 규칙 | 왜 |
|---|---|
| 다른 서비스 패키지를 import 하지 않는다 | 서비스를 나눈 이유(독립 배포)가 컴파일 의존성으로 다시 붙는다 |
| 서비스 최상위에 `domain`·`application` 패키지 금지 | 위 참조 |
| `engine.domain` 에 Spring·JPA·Repository 금지 | 컨테이너 없이 테스트할 수 없게 되고 결정론이 깨진다 |
| `engine.domain` 에서 `LocalDate.now()` 금지 | 같은 입력인데 어제와 오늘 결과가 달라진다 (NFR-001) |
| `engine.domain` 에 `Double`·`BigDecimal` 금지 | 금액은 원 단위 정수다 (FR-NORM-003) |

테스트로 잡히지 않지만 리뷰에서 보는 것:

- **다른 서비스의 스키마를 직접 조회하지 않는다.** Internal REST · Kafka Event · Snapshot Contract 를 쓴다
- **AI 는 금액·날짜를 계산하지 않는다.** 사용자가 입력한 카드 효과를 요약하고 Engine 결과와 근거 기반 질의에 답한다
- **모든 금액은 원 단위 정수다**
- **Secret 을 커밋하지 않는다.** `.env.example` 만 추적한다

---

## 문서

| 문서 | 언제 보는가 |
|---|---|
| [`docs/CURRENT_STATE.md`](docs/CURRENT_STATE.md) | 새 작업을 시작할 때. 현재 버전·확정 결정·폐기 기능·안전한 다음 작업 |
| [`docs/requirements/`](docs/requirements/README.md) | FR/NFR/BR 정본과 작업 도메인별 요구사항 |
| [`docs/요구사항 정의서.md`](docs/요구사항%20정의서.md) | v1.5 서비스 범위·화면·데이터·E2E 인수 시나리오 |
| [`docs/api-spec/`](docs/api-spec/README.md) | HTTP 계약과 API 승인 상태. `READY` 계약만 구현·연동의 최종 기준 |
| [`docs/API_WORK_ASSIGNMENT.md`](docs/API_WORK_ASSIGNMENT.md) | API 명세 책임자, 구현 담당, 공동 검토 경계와 미배정 FE 업무 |
| [`docs/event-contract.md`](docs/event-contract.md) | Kafka 비동기 메시지 계약 |
| [`docs/아키텍쳐.html`](docs/아키텍쳐.html) | 서비스·Topic·네트워크 경계의 배경 자료 |
| [`docs/README.md`](docs/README.md) | 전체 문서의 권한 순서와 변경 시 함께 확인할 문서 |
| [`docs/기획서.md`](docs/기획서.md) | 도메인 배경. 현재 요구사항과 충돌하면 v1.5 정본을 우선 |
| [`docs/APSEOGAGE_PROJECT_SETUP_GUIDE.md`](docs/APSEOGAGE_PROJECT_SETUP_GUIDE.md) | 왜 이렇게 세팅했는지. **패키지 구조는 §1-3** |
| [`docs/APSEOGAGE_PROJECT_SETUP_CHECKLIST.md`](docs/APSEOGAGE_PROJECT_SETUP_CHECKLIST.md) | 어디까지 됐고 뭐가 남았는지 |
| [`docs/schema-ownership.md`](docs/schema-ownership.md) | 테이블이 어느 서비스 소유인지 |
| [`docs/environment/CI-가이드.md`](docs/environment/CI-가이드.md) | **MR 에 CI 가 빨간 X 로 실패했을 때** |

새 세션은 `CURRENT_STATE → requirements → API/Event → 아키텍처 배경` 순서로 읽는다.
아키텍처·기획·프로토타입에 남은 이전 명칭이나 흐름은 구현 기준이 아니며, 충돌하면 v1.5 요구사항 정본을 우선한다.

---

## DB 스키마 (Flyway)

**Schema 의 소유자는 Flyway 하나다.** Hibernate 는 `ddl-auto: none` 이라 손대지 않는다.

- 서비스마다 자기 스키마만 마이그레이션한다
- 히스토리 테이블이 서비스별로 분리돼 있다 (`flyway_schema_history_core` 등) — 같은 DB 를 쓰므로 공유하면 버전 번호가 충돌한다
- **적용된 마이그레이션 파일을 수정하지 않는다.** checksum 이 안 맞으면 기동에 실패한다

지금은 아직 초기라 스키마를 고쳐도 된다. 고쳤으면 **팀 전체에 알리고** 각자 아래를 실행한다.

```bash
docker compose -f docker-compose.local.yml down -v
docker compose -f docker-compose.local.yml up -d
```

운영에 배포한 뒤부터는 `V4`, `V5` 로 쌓는다.

---

## 자주 막히는 곳

| 증상 | 원인 |
|---|---|
| `required variable ..._DB_PASSWORD is missing` | `.env` 에 값을 안 채웠다 |
| `password authentication failed` | `.env` 값과 DB 계정이 다르다. `down -v` 후 재기동 |
| `Migration checksum mismatch` | 적용된 마이그레이션 파일을 고쳤다. `down -v` 하거나 새 버전으로 만든다 |
| `\r: command not found` (컨테이너 안) | `.sh` 가 CRLF 로 체크아웃됐다. `.gitattributes` 가 막지만, 이미 받았다면 다시 clone |
| Consumer 가 아무것도 못 받음 | 토픽을 안 만들었다. `create-topics.sh` 실행 |
| 테스트에서 Docker 를 못 찾음 | Docker Desktop 이 꺼져 있거나, `~/.testcontainers.properties` 에 옛 설정이 남아 있다 |
| `git status` 에 파일이 삭제로 표시됨 | 경로가 너무 길다. 짧은 경로에 다시 clone |
