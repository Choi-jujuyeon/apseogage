# 앞서가게 프로젝트 초기 세팅 체크리스트

> 목표: **빈 Repository → 팀원이 바로 개발 가능한 로컬 환경 → EC2 자동 배포 → 기본 운영 안정성 확보**
>
> 공통 규칙: **PLAN → DEVELOP → 실제 검증 → REVIEW → Commit/MR → 다음 단계**
>
> 한 단계가 완전히 검증되기 전에는 다음 단계로 넘어가지 않는다.



# 0. 착수 전 확인

## 버전 검증 — 완료 (2026-08-27)

- [x] **Spring Boot 4.0.8** 실존 (Maven Central 4.0.0~4.0.8)
- [x] **Gradle 8.14.4** 실존 (8.14.1~8.14.5) — Spring Boot 4.x 요건 **Gradle 8.14+ / Java 17+** 충족
- [x] Docker 이미지 태그 전부 실존
      `postgres:17.11` · `redis:7.4.11` · `apache/kafka:4.1.2` · `node:24-alpine` · `nginx:1.27-alpine` · `minio/minio`
- [x] **springdoc-openapi 3.0.3** 확정 — 근거는 아래 표

| springdoc | 대응 Spring Boot |
|---|---|
| 2.x | Spring Boot **3.x** — 쓰면 안 됨 |
| 3.0.3 | **4.0.5** ← 4.0.x 계열 최신, **이걸 사용** |
| 3.1.0 | 4.1.0 — 4.0.8과 어긋남 |

> springdoc 3.x는 `spring-boot-tomcat`·`spring-boot-health` 등 Spring Boot 4의 분리된 모듈을
> 참조하므로 마이너 버전을 맞춰야 한다.

## 로컬 개발 환경 — 완료 (2026-08-27, 작업 PC 1대 기준)

- [x] **Java: Temurin 21.0.12.1 LTS** 설치 (`winget install EclipseAdoptium.Temurin.21.JDK`)
      경로 `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`
- [x] **`JAVA_HOME` 설정** — 설치 전에는 미설정 상태였다. Gradle·IntelliJ가 이걸 본다
- [x] PATH 우선순위 확인 — JDK 21이 17보다 앞. `java`/`javac` 모두 21로 해석됨
- [x] **Node 24.18.1 / npm 11.16.0** — 이미 설치되어 있어 추가 작업 없음
- [ ] **팀원 각자의 PC에도 동일 적용** ← 위는 작업 PC 1대 결과다

> 기존 JDK 17은 제거하지 않았다. 다른 프로젝트에서 필요할 수 있고, PATH 우선순위가 21이라 충돌하지 않는다.
> **설치 후 터미널과 IntelliJ를 재시작해야** 새 `JAVA_HOME`이 반영된다.

## 남은 확인

- [ ] EC2 인스턴스 사양 확보: **최소 8GB RAM** (JVM 5개 = Edge·Financial·Scenario·Notification·Kafka)
- [ ] 아키텍처 기준 문서 확인: `docs/LocalFlow_architecture_1차최종안.html` (v41)
      ※ 문서 내 **`LocalFlow`는 `앞서가게`의 이전 명칭**이다. 같은 서비스를 가리킨다.
- [ ] Jenkins 에이전트 Java 21 · Node 24 — **Phase 6에서 처리** (현재 Jenkins 미구축)

## 확정된 결정 (변경하려면 팀 합의 필요)

- [x] **Java: Temurin 21 LTS** — Virtual Threads 사용 목적. Spring Boot 4 최소 요건은 17이지만 21로 간다
- [x] **Node: 24 LTS** — 22는 2025-10 유지보수 전환, 24가 Active LTS (지원 2028-04까지)
- [x] 프론트엔드: **React + TypeScript / Vite / npm**
- [x] API 문서: **springdoc-openapi 3.0.3**, dev·local만 노출하고 운영은 차단
- [x] API 경로: **상대경로 `/api/v1`** — Nginx가 같은 오리진에서 서빙하므로 CORS 불필요
- [x] Job 상태 조회: **Polling** (TanStack Query `refetchInterval`)
- [x] JWT 저장: **httpOnly Cookie** + `SameSite=Lax` + `Secure`
- [x] 스타일링: **Tailwind + Radix Primitives**
- [x] DB: **UTF8 / `C.UTF-8`** — initdb 시점 고정, 나중에 못 바꿈
- [x] 타임존: **`Asia/Seoul`** (컬럼 `TIMESTAMPTZ` / PostgreSQL / JVM / 컨테이너 4곳 일치)
- [x] 로컬 실행: **인프라만 Docker, 앱은 IDE** (`SPRING_PROFILES_ACTIVE=local`)
- [ ] Spring Batch 메타 테이블 위치 — **ERD 확정 후 결정** (그 전까지 Batch Job 구현 보류)

---

# 1. 프로젝트 기준선 / Skeleton

## 버전 고정
- [x] Java: Eclipse Temurin **21.0.12.1 LTS** — 설치 + `JAVA_HOME` 설정 완료
- [x] Gradle: **8.14.4 Wrapper** — `gradle-wrapper.properties` 고정, `./gradlew --version` 검증
- [x] Python: **3.12.10** + **uv 0.12.6** 설치, `.python-version` 커밋
- [x] Node: **24.18.1** / npm 11.16.0, `.nvmrc` 커밋
- [x] `.gitattributes` — `gradlew` LF 고정 (CRLF로 변환되면 Linux·CI에서 실행 불가)
- [x] Spring Boot: **4.0.8** — 루트 `build.gradle` 플러그인 버전으로 고정
      ※ Initializr는 `bootVersion=4.0.8` 형식만 받는다. `4.0.8.RELEASE`는 BOM 해석 실패
      ※ Spring Boot 4는 starter 이름이 바뀌었다 — `spring-boot-starter-web` → **`spring-boot-starter-webmvc`**
- [x] Gradle DSL: **Groovy** — `settings.gradle` · `build.gradle`
- [x] PostgreSQL: **17.11** / **UTF8** / **C.UTF-8** — 컨테이너에서 실측 확인
- [x] Redis: **7.4.11** — `INFO server` 확인
- [x] Kafka: **4.1.2** / KRaft Single Broker — `kafka-topics.sh --version` 확인
- [x] Frontend: React 19 + TypeScript **5.9** / Vite 8 / npm
      ※ TS 6은 `openapi-typescript`(peer `^5.x`)와 충돌해 5.9로 고정했다
- [x] Docker Compose: **v5.3.0** (v2 계열 플러그인) — Docker Engine 29.6.1
- [x] Docker `latest` 태그 금지 — Compose·Dockerfile 전수 검사, `latest` 0건
- [x] Timezone: `Asia/Seoul` — 컨테이너 10개 전수 · PostgreSQL · JVM · Jackson 확인
      ※ 컬럼 `TIMESTAMPTZ` 적용은 Phase 3 (테이블 생성 시)

## Monorepo
- [x] `backend/edge-api`
- [x] `backend/financial-service`
- [x] `backend/scenario-service`
- [x] `backend/notification-service`
- [x] `ai/ai-service`
- [x] `frontend/`
- [x] `infra/` — `infra/nginx` · `infra/seed`
- [x] `docs/`

> 빈 디렉터리는 git이 추적하지 않으므로 각 디렉터리에 `.gitkeep`을 두었다.

## Gradle / App
- [x] Root `settings.gradle` — `projectDir` 매핑으로 중간 `:backend` 프로젝트 생성 회피
- [x] Root `build.gradle` — `subprojects` 공통 설정, Boot 플러그인 `apply false`
- [x] `gradlew`
- [x] `gradlew.bat`
- [x] `gradle/wrapper/gradle-wrapper.jar` **커밋됨** (`.gitignore`의 `*.jar`에 걸리지 않는지 확인)
- [x] 4개 Spring Boot App 실행 가능 — 8080·8081·8082·8083 `/actuator/health` 200
- [x] FastAPI App 실행 가능 — 8000 `/health` 200

## Frontend Skeleton (React + TypeScript)
- [x] Node 24 LTS 고정 (`.nvmrc` + `package.json` `engines`)
- [x] Vite + React + TypeScript 초기화
- [x] `tsconfig.app.json` `"strict": true` — Vite 템플릿에 없어서 추가함
- [x] Lint + Prettier — Vite 9 템플릿이 **oxlint** 를 기본 제공하므로 ESLint 대신 oxlint 사용
- [x] React Router 뼈대 — `SCR-01`~`SCR-16` 라우트 stub
- [x] TanStack Query Provider
- [x] Zustand store 뼈대 — 초안 최대 6개 제한 (FR-SCN-015)
- [x] Tailwind v4 (`@tailwindcss/vite`) + Radix 설정
- [x] **API 호출은 상대경로 `/api/v1`** — Base URL을 번들에 박지 않는다
- [x] Vite dev proxy (`/api` → `localhost:8080`)
- [x] 공통 컴포넌트 — 전부 Vitest 로 검증 (21 tests passed)
  - [x] 상태 뱃지 — **색 + 아이콘 + 텍스트 3종 필수** (NFR-023, FR-TWIN-011)
  - [x] 금액 표시 — 원 단위 정수 + `Intl.NumberFormat('ko-KR')`, 프론트 연산 금지
  - [x] 계좌번호 마스킹 (NFR-006)
  - [x] Cash Gap / 최소 유지 잔액 위반 **구분 표기** (FR-RES-014)
- [x] `npm run build` → `frontend/dist` 산출
- [x] 타입 검사 통과 — ⚠️ **`tsc --noEmit` 은 프로젝트 참조 구조에서 실제 검사를 하지 않는다. `tsc -b` 를 써야 한다**

## API 계약 / Swagger
- [x] Edge에 `springdoc-openapi-starter-webmvc-ui:3.0.3` 추가 (2.x는 Spring Boot 3용이라 사용 금지)
- [x] `/v3/api-docs` 응답 확인 — OpenAPI 3.1.0, `/swagger-ui.html` 200
- [x] **운영 차단**: `application-prod.yml`에 `springdoc.api-docs.enabled=false` + `swagger-ui.enabled=false`
- [x] Nginx에서 `/swagger-ui`·`/v3/api-docs` 이중 차단 — 404 확인 (Phase 2 에서 선반영)
- [x] `openapi-typescript`로 `frontend/src/api/schema.d.ts` 생성 — `npm run api:types`
- [x] URL 버저닝 `/api/v1` 적용 — `ApiPaths.V1`
- [x] 에러 응답 표준 `{ code, message, requestId, fieldErrors[] }` 공통 스키마 등록
- [x] Pagination 규약 `?page=&size=` + `totalElements`·`hasNext`
- [x] 금액은 JSON `number`(원 단위 정수), 시각은 ISO-8601 + offset — 응답에 `+09:00` 확인

## 설정
- [x] `.gitignore`
- [x] `.env.example` — 59개 항목, 아래 전부 포함
  - [x] 서비스별 DB URL·계정 4벌 (`EDGE_DB_*` / `FINANCIAL_DB_*` / `SCENARIO_DB_*` / `NOTIFICATION_DB_*`)
  - [x] `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` (컨테이너 부트스트랩용)
  - [x] `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD`
  - [x] `KAFKA_BOOTSTRAP_SERVERS`
  - [x] `JWT_SECRET`
  - [x] `KAKAO_CLIENT_ID` / `KAKAO_CLIENT_SECRET`
  - [x] `TOSS_CLIENT_ID` / `TOSS_CLIENT_SECRET`
  - [x] `PORTONE_API_SECRET` / `PORTONE_STORE_ID` / `PORTONE_CHANNEL_KEY`
  - [x] `CI_HASH_SECRET` (CI Keyed Hash용)
  - [x] `AWS_REGION` / `S3_BUCKET_NAME` (+ 로컬 개발용 Access Key, EC2는 IAM Role)
  - [x] `LLM_API_KEY` / `LLM_MODEL`
  - [x] `SPRING_PROFILES_ACTIVE`
  - [x] 서비스별 PORT
  - [x] `VITE_DEV_API_PROXY_TARGET` (로컬 dev proxy 전용 — 운영은 상대경로라 불필요)
- [x] `.env.example` 복사만으로 인프라 기동 확인 (Compose 기본값이 빈 값을 대체)
      ※ 앱의 실제 DB 연결 검증은 Phase 3 (JPA 의존성 추가 후)
- [x] `application.yml` (공통)
- [x] `application-local.yml` — **IDE 실행용, 호스트는 `localhost`**
- [x] `application-docker.yml` — **컨테이너 실행용, 호스트는 서비스명**
- [x] `application-test.yml` (Testcontainers)
- [x] `application-prod.yml` (EC2) — Actuator `health,info` 만 노출
- [x] 환경변수 파일은 `.env` 한 벌만 — 두 벌 만들지 않고 Spring profile로 가른다
- [x] Secret Git 저장 금지

## 리소스 제한 (Phase 2 에서 수행)
- [x] Compose에 서비스별 `mem_limit` 지정 — 실측 후 조정
- [x] JVM 서비스에 `-XX:MaxRAMPercentage=70` 지정
- [x] Kafka `KAFKA_HEAP_OPTS="-Xmx512m -Xms512m"` 명시

## Health
- [x] Edge — `/actuator/health` + `/api/v1/health` (집계는 Phase 2)
- [x] Financial
- [x] Scenario
- [x] Notification
- [x] AI — `/health`

## 검증
- [x] `./gradlew clean test` **BUILD SUCCESSFUL** 또는 `.\gradlew.bat clean test`
- [x] Python test 성공 — `uv run pytest` 2 passed
- [x] REVIEW 완료 — 2026-08-28. HIGH 1건(운영 private-network `internal: true` 가 외부 API 호출 차단) 발견·수정, MEDIUM 4건 기록

---

# 2. 로컬 Docker 인프라

## Dockerfile
- [x] Edge
- [x] Financial
- [x] Scenario
- [x] Notification
- [x] AI
- [x] **Frontend** — 멀티스테이지 (node build → nginx), 운영 이미지에 Node 미포함

## Compose
- [x] Nginx (프론트 정적 서빙 + `/api` 프록시)
- [x] PostgreSQL 17.11 (`POSTGRES_INITDB_ARGS="--encoding=UTF8 --locale=C.UTF-8"`)
- [x] Redis 7.4.11
- [x] Kafka 4.1.2 — KRaft 이중 리스너 (컨테이너 kafka:9092 / 호스트 localhost:9092)
- [x] **MinIO** (로컬 전용 — 운영 Compose에는 제외)
- [x] Edge
- [x] Financial
- [x] Scenario
- [x] Notification
- [x] AI

## Network / Volume
- [x] `public-network` — **Nginx + Edge** (Nginx만 인터넷 노출)
- [x] `private-network` — Edge · Financial · Scenario · Notification · AI · PostgreSQL · Redis · Kafka · MinIO
- [x] Edge는 두 네트워크에 모두 속함
- [x] `docker-compose.prod.yml`에는 Nginx 80/443 외 Host Port 없음
- [x] PostgreSQL Volume
- [x] MinIO Volume — Kafka 볼륨도 함께
- [x] 데이터 초기화 방법 문서화 — `infra/postgres/init/README.md`

## 로컬 개발 실행 방식
- [x] **인프라(PostgreSQL·Redis·Kafka·MinIO)에는 Compose profile을 달지 않음** → `docker compose up -d`로 기본 기동
- [x] 앱 서비스는 `profiles: ["all"]`
- [x] Nginx는 `profiles: ["nginx"]`
- [x] `docker-compose.local.yml`에 Host Port 매핑
  - [x] PostgreSQL 5432 / Redis 6379 / Kafka 9092 / MinIO 9000·9001
  - [x] Edge 8080 / Financial 8081 / Scenario 8082 / Notification 8083 / AI 8000
- [x] IDE Run Configuration에 `SPRING_PROFILES_ACTIVE=local`
- [x] IDE에서 서비스 1개 기동 → 컨테이너 인프라에 연결되는지 확인
- [x] 프론트는 `npm run dev` (5173) + Vite proxy → `localhost:8080`
- [ ] 팀원이 이 절차만 보고 로컬 실행에 성공하는지 확인

## 리소스 / 로그
- [x] 서비스별 `mem_limit` — 실측 후 조정 (Spring 640m→512m, MinIO 256m→384m)
- [x] JVM `-XX:MaxRAMPercentage=70`
- [x] Kafka `KAFKA_HEAP_OPTS="-Xmx512m -Xms512m"`
- [x] 모든 서비스에 로그 로테이션 `max-size: 10m` / `max-file: 3`
      ※ 기본값은 무한 증가라 EBS가 꽉 찬다
- [x] 모든 컨테이너 `TZ=Asia/Seoul`

## Healthcheck
- [x] PostgreSQL (`pg_isready`)
- [x] Redis (`redis-cli ping`)
- [x] Kafka (Produce/Consume Smoke)
- [x] MinIO
- [x] Spring Services (`/actuator/health`)
- [x] AI (`/health`)
- [x] **JVM 서비스에 `start_period: 60s`** — 없으면 기동 중 unhealthy 판정으로 재시작 루프

## 검증
- [x] `docker compose config` — local · prod 양쪽 통과
- [x] `docker compose up -d`
- [x] `docker compose ps` — 10 컨테이너 전부 healthy
- [x] PostgreSQL 연결 + 인코딩·Collation 확인 — UTF8 / C.UTF-8 / Asia/Seoul (`SHOW server_encoding;` / `SHOW lc_collate;`)
- [x] Redis `PING` — PONG
- [x] Kafka Produce/Consume Smoke Test — `__consumer_offsets` 생성 확인
- [x] MinIO 버킷 생성 및 업로드 확인
- [x] 각 Service Health 200
- [x] **Nginx 경로 1회 검증** — `docker compose --profile all --profile nginx up -d`
  - [x] `http://localhost` 접속 성공
  - [x] 라우트 이동 후 **새로고침 시 404 아님** (`try_files` — 없으면 `FR-JOB-004`·`E2E-09`가 깨진다)
  - [x] `/api/v1/...` 프록시 동작
  - [x] `/internal/` · `/swagger-ui` · `/actuator/` 차단 확인 (전부 404)
- [x] `docker stats`로 메모리 실측 → `mem_limit` 재조정
- [x] REVIEW 완료 — 2026-08-28. HIGH 1건(운영 private-network `internal: true` 가 외부 API 호출 차단) 발견·수정, MEDIUM 4건 기록

---

# 3. PostgreSQL / Flyway / Kafka / Outbox

## Schema
- [ ] `core`
- [ ] `financial`
- [ ] `simulation`
- [ ] `notification`
- [ ] 인코딩 `UTF8` · Collation `C.UTF-8` (initdb 시점 고정 — 나중에 못 바꿈)
- [ ] 컬럼은 `TIMESTAMPTZ` (`TIMESTAMP` 아님)
- [ ] PostgreSQL `timezone=Asia/Seoul` · JVM `-Duser.timezone=Asia/Seoul` · 컨테이너 `TZ` 일치
- [ ] Spring Batch 메타 테이블 위치 — **ERD 확정 후 결정** (후보: `financial` 스키마 / `batch` 전용 스키마)
- [ ] Connection Pool: 서비스당 `hikari.maximum-pool-size=8` (합계 32, `max_connections=100` 여유 확보)

## DB Account / 권한
- [ ] `edge_app`
- [ ] `financial_app`
- [ ] `scenario_app`
- [ ] `notification_app`
- [ ] 타 서비스 Schema 직접 접근 제한

## Flyway
- [ ] Edge/core Migration
- [ ] Financial Migration
- [ ] Scenario Migration
- [ ] Notification Migration
- [ ] **서비스별 `spring.flyway.schemas` 지정** (자기 스키마만)
- [ ] **서비스별 `spring.flyway.table` 분리** (예: `flyway_schema_history_financial`)
      ※ 4개 서비스가 같은 DB를 쓰므로 히스토리 테이블을 공유하면 버전 번호가 충돌한다
- [ ] 적용된 Migration 파일 수정 금지 (checksum 불일치 → 기동 실패). 정정은 새 Migration으로
- [ ] 금액 컬럼은 `BIGINT` 또는 `NUMERIC(19,0)` — `FLOAT`/`DOUBLE` 금지 (FR-NORM-003)
- [ ] 운영 DB 직접 ALTER 금지

## Kafka Topic
- [ ] `SIMULATION_JOB_REQUESTED` (Edge → Scenario)
- [ ] `FINANCIAL_TWIN_UPDATED` (Financial → Scenario)
- [ ] `ANOMALY_DETECTED` (Financial → Notification)
- [ ] `SCENARIO_RISK_CHANGED` (Scenario → Notification)
- [ ] `TRANSACTION_CLASSIFICATION_CORRECTED`는 **만들지 않음** → `FINANCIAL_TWIN_UPDATED`의 `changeReason` 필드로 표현
- [ ] `auto.create.topics.enable=false` (오타 토픽 자동 생성 차단)
- [ ] 파티션 **3** / 복제계수 **1** (단일 브로커, Key가 `businessId`라 순서는 보장)
- [ ] Consumer Group 명명 `{service}-{purpose}-{live|replay}` (예: `scenario-twin-live`)
- [ ] DLT 명명 `{topic}.DLT`

## Event Contract
- [ ] Key = `businessId`
- [ ] `eventId`
- [ ] `eventType`
- [ ] `schemaVersion` — **Envelope 스키마 버전** (Consumer version guard 기준)
- [ ] `occurredAt`
- [ ] `businessId`
- [ ] `payload` — 도메인 버전(`twinVersion` 등)은 **payload 안에** 둔다
      ※ `schemaVersion`과 `twinVersion`을 하나의 `version` 필드로 합치지 않는다
- [ ] Producer/Consumer 책임 문서화

## Simulation Job 접수 경로
- [ ] Edge가 Redis에 `idempotency key → jobId` 저장 (FR-JOB-006)
- [ ] Edge가 `202 Accepted` + `jobId` 즉시 반환 (FR-JOB-003)
- [ ] Edge는 `simulation` 스키마에 직접 쓰지 않음
- [ ] Scenario가 CONSUME 후 `SimulationRun(QUEUED)` 생성
- [ ] **레코드 생성 전 상태 조회에 404가 아니라 `QUEUED` 반환** (FR-JOB-004, E2E-09)
- [ ] Redis 소실 대비 DB에 idempotency key UNIQUE 제약

## Outbox / Consumer
- [ ] Transactional Outbox
- [ ] Publisher
- [ ] 재시도 (상한 + backoff, 무한 재시도 금지)
- [ ] **멱등성 키 = `UNIQUE(event_id, processor, processor_version)`**
      ※ `event_id` 단독 UNIQUE는 금지. 기획서 §49 — V1에서 처리한 Event를 V2로 Replay할 수 없게 된다
- [ ] `processed_event` 테이블에 `processing_mode` 포함 (Replay 시 알림 억제용)
- [ ] Version Guard
- [ ] DLT (실패 원인·시도 횟수·원본 offset 기록)
- [ ] Replay 전략 — Live/Replay Consumer Group 분리

## 검증
- [ ] 빈 DB Migration 성공
- [ ] Schema 권한 테스트
- [ ] Kafka 왕복 테스트
- [ ] Outbox Commit → Publish
- [ ] Duplicate Event
- [ ] Consumer 재시작
- [ ] REVIEW 완료

---

# 4. 외부 Adapter / S3 / 인증

## Adapter
- [ ] Financial Provider
- [ ] POS Provider
- [ ] Identity Provider
- [ ] LLM Provider
- [ ] 각 Mock Adapter
- [ ] **전환 스위치** `ADAPTER_*=real|mock` 환경변수 (`@ConditionalOnProperty`) — 재빌드 없이 전환
- [ ] Mock과 실제 Adapter가 **같은 정규화 결과**를 내는지 테스트 (FR-DATA-015)
- [ ] LLM 상한: `LLM_MAX_TOKENS` / `LLM_TIMEOUT_SECONDS` / `LLM_DAILY_CALL_LIMIT`
- [ ] 상한 초과 시 수동 편집 경로로 fallback (FR-AI-013), Schema 재시도 최대 2회 (FR-AI-016)

## S3
- [ ] Private Import Bucket 설계
- [ ] Block Public Access
- [ ] S3 Key 규칙
- [ ] `ImportFile` Metadata
- [ ] File Hash
- [ ] Duplicate Import 방지
- [ ] **로컬은 MinIO** — `S3_ENDPOINT` + `S3_PATH_STYLE_ACCESS=true`
- [ ] 운영은 실제 S3 + IAM Role (Access Key 미사용)

## 개발용 데이터
- [ ] `infra/seed/` 로컬 시드 데이터 (화면 확인용)
- [ ] 골든 데이터셋과 **별도 관리** (골든은 검증 기준이라 함부로 바꾸지 않는다)

## 인증 — 로그인 수단 3종 (FR-AUTH-001, MVP 성공 기준 #1)
- [ ] **서비스 자체 이메일·비밀번호 회원가입·로그인** ← 외부 의존 0, 가장 먼저
- [ ] 이메일 중복 검증 / 비밀번호 정책 검증 (FR-AUTH-002)
- [ ] 비밀번호 단방향 Hash (bcrypt/argon2), 원문 저장 금지
- [ ] Kakao OAuth
- [ ] Toss OAuth
- [ ] 세 방식 모두 **동일 형식의 서비스 Token 발급**
- [ ] PortOne Identity (본인인증 — 로그인 제공자가 아님, BR-024)
- [ ] `User` (Canonical Account)
- [ ] **`AuthIdentity(provider: LOCAL|TOSS|KAKAO, providerUserId)`**
      ※ `SocialAccount`라는 이름으로는 `LOCAL`을 담을 수 없다 (요구사항 §9)
- [ ] `UNIQUE(provider, providerUserId)`
- [ ] `IdentityVerification(ciHash)` — Raw CI 저장 금지 (NFR-032)
- [ ] Account Linking — **CI 일치 + 사용자 명시 동의 둘 다** 충족 시에만 (FR-AUTH-009, BR-026)
- [ ] PortOne 결과를 **서버에서 재조회**해 `VERIFIED` 확인 (FR-AUTH-007, Client 응답만 신뢰 금지)
- [ ] 마지막 로그인 수단 해제 차단 (FR-AUTH-011)

> **착수 순서 권장**: 자체 로그인(P0 전반) → Kakao(P0 후반) → Toss(P1) → PortOne 계정 연결(P1)
> OAuth 승인·PortOne 계약은 외부 리드타임이 있어 크리티컬 패스에 두지 않는다.
> 자체 로그인만으로 `E2E-01`~`E2E-10` 전부 시연 가능하다.

## Redis
- [ ] Edge Ownership/Auth Cache
- [ ] Financial Access Token Cache
- [ ] Notification Dedup/Cooldown
- [ ] Redis를 영속 SoT로 사용하지 않음

## Secret / 검증
- [ ] `.env.example` 정리
- [ ] Secret Source Code 저장 금지
- [ ] 실제 Credential 없어도 Mock으로 개발 가능
- [ ] S3 Adapter Test
- [ ] 자체 회원가입·로그인 Test (중복 이메일 차단 / 해시 저장 확인)
- [ ] Account Linking Test (CI 불일치 시 병합 안 됨)
- [ ] **타 `businessId` 접근 차단 Test** (NFR-007, IDOR)
- [ ] Redis TTL/MISS Test
- [ ] 로그에 Token·계좌번호·Raw CI가 없는지 실제 출력 확인
- [ ] REVIEW 완료

---

# 5. AWS EC2 / Nginx / HTTPS / 운영 Compose

## AWS
- [ ] EC2
- [ ] Ubuntu LTS
- [ ] EBS
- [ ] Elastic IP
- [ ] IAM Role
- [ ] S3 최소 권한

## Security Group
- [ ] 22 = 관리 IP만
- [ ] 80 = Public
- [ ] 443 = Public
- [ ] 5432 Public 차단
- [ ] 6379 Public 차단
- [ ] 9092 Public 차단
- [ ] 내부 Service Port Public 차단

## EC2 사양
- [ ] **최소 8GB RAM** — JVM 5개(Edge·Financial·Scenario·Notification·Kafka) + FastAPI + PostgreSQL + Redis + Nginx = 9 컨테이너
      ※ t3.medium(4GB)에서는 컨테이너가 `exit 137`(OOM Killer)로 죽는다
- [ ] Kafka **KRaft 모드** (Zookeeper 컨테이너 없음)
- [ ] 서비스별 `mem_limit` 지정 (기획서 §61-⑦)
- [ ] `docker stats`로 실측 후 제한값 재조정

## Domain / Prod Compose
- [ ] Domain/DNS
- [ ] OAuth Redirect URI
- [ ] `docker-compose.prod.yml`
- [ ] Exact Image Tag
- [ ] Nginx만 Public
- [ ] Internal Network
- [ ] Restart Policy
- [ ] Healthcheck
- [ ] PostgreSQL named volume (볼륨 없으면 컨테이너 재생성 시 데이터 전멸)

## Nginx / HTTPS
- [ ] Edge Reverse Proxy
- [ ] **Frontend 정적 파일 서빙 + SPA 라우팅** (`try_files $uri /index.html`)
- [ ] **`location /internal/ { deny all; }`** — Edge의 internal 엔드포인트 외부 차단
- [ ] **`/swagger-ui`·`/v3/api-docs` 차단** — `application-prod.yml`과 이중 방어
- [ ] `/actuator/` 외부 미노출
- [ ] `/api/` → `edge-api` 프록시 + `X-Forwarded-*` 헤더
- [ ] `/assets/` 장기 캐시, `index.html`은 캐시하지 않음 (배포 후 옛 번들 참조 방지)
- [ ] Upload Size (`client_max_body_size` — Import 10,000행 기준, NFR-014)
- [ ] Timeout
- [ ] TLS Certificate
- [ ] **인증서 자동 갱신** — certbot `--webroot` + cron `certbot renew --deploy-hook "nginx -s reload"`
      ※ Let's Encrypt는 90일 만료. 갱신을 안 걸면 서비스가 조용히 멈춘다
- [ ] `certbot renew --dry-run` 리허설 성공
- [ ] ACME 챌린지 경로 `/.well-known/acme-challenge/` 개방
- [ ] HTTP → HTTPS Redirect
- [ ] `nginx -t` 통과

## 운영 보안
- [ ] **Actuator 노출 제한**: `management.endpoints.web.exposure.include=health,info`
      ※ 기본값이면 `/actuator/env`로 **DB 비밀번호·JWT Secret이 그대로 노출**된다
- [ ] `health.show-details=never` (prod)
- [ ] `env` · `heapdump` · `beans` · `configprops` 미노출 확인

## 검증
- [ ] EC2 재부팅 후 복구
- [ ] 5432/6379/9092 외부 접근 불가
- [ ] HTTPS 정상
- [ ] Edge Health 정상
- [ ] 내부 Service 직접 인터넷 접근 불가
- [ ] REVIEW 완료

---

# 6. Jenkins / Registry / CI

## Registry
- [ ] GitLab Container Registry
- [ ] Service별 이미지명
- [ ] Commit SHA Tag
- [ ] `latest` 단독 의존 금지

## Jenkins
- [ ] Jenkins LTS
- [ ] Jenkins Volume
- [ ] **에이전트에 Java 21 (Temurin)** — 로컬과 동일 버전
- [ ] **에이전트에 Node 24 LTS** — 프론트 빌드용
- [ ] GitLab Credential
- [ ] Registry Credential
- [ ] 운영 Secret Credential
- [ ] Secret 로그 노출 차단

## CI
- [ ] Checkout
- [ ] Compile
- [ ] Unit Test
- [ ] Integration Test
- [ ] AI Test
- [ ] **Frontend — 4스텝으로 분리**
  - [ ] `npm ci`
  - [ ] `npx tsc --noEmit` ← **필수.** `vite build`는 타입 에러를 무시하고 성공한다
  - [ ] `npx eslint .`
  - [ ] `npx vitest run`
  - [ ] `npm run build`
- [ ] **API 계약 드리프트 검사** — `openapi-typescript` 재생성 후 `git diff --exit-code`
- [ ] Jenkins npm 캐시 설정
- [ ] Docker Build
- [ ] Compose Config Validation
- [ ] 실패 시 Pipeline 즉시 중단

## CI — 계산 정확성 게이트 (이 프로젝트 필수)
- [ ] **결정론 테스트** — 동일 엔진 버전 + 동일 입력 2회 실행 → 원 단위까지 동일 (NFR-001, FR-SIM-002)
- [ ] **골든 데이터셋 테스트** — 수작업 정답과 원 단위 일치 (NFR-002, FR-BT-003)
      ※ 골든 데이터셋은 저장소에서 버전 관리한다 (FR-BT-001). `.gitignore`에 걸리지 않는지 확인
- [ ] **멱등성 테스트** — 동일 요청·파일·이벤트 2회 → 건수·합계 불변 (NFR-003)
- [ ] **AI ↔ Engine 교차검증** — AI 설명의 금액·날짜가 Engine 결과와 일치 (NFR-005)
- [ ] 위 항목 실패 시 배포 중단

## Testcontainers
- [ ] PostgreSQL
- [ ] Kafka
- [ ] Redis

## 검증
- [ ] MR/Develop Push 시 CI
- [ ] 실패 Test → Pipeline 실패
- [ ] Image Build
- [ ] Registry Push
- [ ] REVIEW 완료

---

# 7. CD / Health / Rollback

## CD
- [ ] Registry Pull
- [ ] Commit SHA 버전 지정
- [ ] Compose Update
- [ ] Service Start
- [ ] Health Check
- [ ] 성공/실패 판정

## Health Aggregation
- [ ] Edge에서 주요 서비스 Health 확인
- [ ] 배포 후 Edge Health 검사

## Rollback
- [ ] 이전 Commit SHA 기록
- [ ] 이전 Image Tag 유지
- [ ] Health 실패 시 Rollback
- [ ] 수동 Rollback 명령 문서화

## 알림 / 검증
- [ ] Jenkins 배포 성공/실패 기록
- [ ] 정상 배포 테스트
- [ ] 의도적 실패 배포 테스트
- [ ] Rollback 성공 확인
- [ ] REVIEW 완료

---

# 8. 운영 안정화 / 로그 / 백업 / 팀 가이드

## Logging
- [ ] timestamp
- [ ] level
- [ ] service
- [ ] requestId
- [ ] eventId
- [ ] jobId
- [ ] 필요 시 businessId
- [ ] 민감정보 마스킹

## 절대 로그 금지
- [ ] JWT 전체
- [ ] Access/Refresh Token
- [ ] Raw CI
- [ ] Secret
- [ ] 계좌번호 전체
- [ ] 민감 금융 Raw Data

## Batch/Job
- [ ] jobId
- [ ] status
- [ ] startedAt
- [ ] finishedAt
- [ ] processedCount
- [ ] failedCount
- [ ] errorCode

## Monitoring
- [ ] Health
- [ ] CPU
- [ ] Memory
- [ ] Disk
- [ ] Docker 상태
- [ ] Kafka Consumer Lag 확인법
- [ ] Jenkins 상태

## Backup
- [ ] PostgreSQL Backup (`pg_dump` + cron 스케줄 명시)
- [ ] S3 저장
- [ ] 보관 기간
- [ ] Restore 1회 성공
- [ ] S3 Import Lifecycle

## 시연 준비
- [ ] 발표 시나리오용 데모 데이터셋 준비 (시드·골든과 별도)
- [ ] `E2E-01`~`E2E-11` 중 시연할 흐름 선정 및 리허설
- [ ] 외부 연동 실패 시 Mock 경로로 전환해 시연 가능한지 확인 (MVP 성공 기준 #15)

## README
- [ ] Clone
- [ ] 요구 버전
- [ ] `.env.example`
- [ ] Local 실행
- [ ] 서비스 실행
- [ ] Migration
- [ ] Kafka Topic
- [ ] Port
- [ ] Test
- [ ] Branch/MR
- [ ] 환경변수 추가
- [ ] 로그
- [ ] 배포
- [ ] 장애 확인
- [ ] Rollback

## 최종 검증
- [ ] 신규 팀원이 README만 보고 Local 실행
- [ ] CI 통과
- [ ] CD 성공
- [ ] Health 정상
- [ ] Backup/Restore 성공
- [ ] Architecture Review
- [ ] Security Review
- [ ] Infra Review

---

# 최종 Stack

```text
Project         앞서가게
Java            Eclipse Temurin 21 LTS
Spring Boot     4.0.8
Gradle          8.14.4 Wrapper / Groovy
API Docs        springdoc-openapi 3.0.3 (dev·local 전용)
PostgreSQL      17.11 / UTF8 / C.UTF-8
Redis           7.4.11
Kafka           4.1.2 / KRaft Single Broker
Python          3.12
AI              FastAPI / Pydantic v2 / pytest
Node            24 LTS
Frontend        React + TypeScript / Vite / npm
                React Router · TanStack Query · Zustand
                RHF + Zod · Recharts · dnd-kit · Tailwind + Radix
Infra           Docker Compose v2 (EC2 최소 8GB)
Object Storage  AWS S3 (운영) / MinIO (로컬)
Reverse Proxy   Nginx
Cloud           AWS EC2 + S3
CI/CD           Jenkins LTS + GitLab Container Registry
Testing         JUnit + Testcontainers / Vitest + Testing Library
Timezone        Asia/Seoul (전 구간)
```

# 공통 완료 판정

아래는 **완료가 아니다.**

- 파일만 만들고 실제 실행하지 않음
- 실패 Test를 무시
- Health 실패
- Secret을 임의 값으로 넣음
- 요구사항 밖 Refactor 포함
- Architecture Ownership 위반
- `latest`에 의존
- 외부 권한이 필요한데 완료한 척함
- REVIEW 없이 다음 Phase로 넘어감
