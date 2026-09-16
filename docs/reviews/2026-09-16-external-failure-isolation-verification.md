# S15P21A308-353 / INF-006-1 검증 기록

요구사항: NFR-015·016·003, FR-DATA-002·014, FR-JOB-009.
기준: Develop `be7976a`, 작업 브랜치 `feature/infra-external-failure-isolation-S15P21A308-353`.
[Spec](../specs/2026-09-16-external-failure-isolation-inf006-1.md)을 따른다.

## 직접 실행한 검증 — 2026-09-16 KST

| 검사 | 결과 |
| --- | --- |
| 변경 전 수집 기준선 | `SyncJobWorkerTest` 8 + `CollectionOutcomeTest` 6 = 14개 통과. Docker PostgreSQL·Redis 사용 |
| 수정 전 장애 재현 | Outbox/수집 대기 중 lease 복구 중단 2건, 혼합 오류의 잘못된 재큐 1건, 이전 워커의 성공 시각 덮어쓰기 1건, 이전 워커의 실패 처리 중 트랜잭션 없는 UPDATE 예외 1건 재현 |
| 수정 후 집중 회귀 | 위 기존 14개 + `SchedulingIsolationTest` 2 + `SyncFailureIsolationTest` 5 = 21개, 실패·오류·skip 0 |
| 프론트 Import | `src/features/importfile/importfile.test.tsx`: 17개 통과. 기존 실제 요청 경로와 재접수 키 보존 등을 테스트 대역으로 검증 |
| Financial 전체 테스트·bootJar | 10:56 종료, 241 suites / 1,505 tests, 실패·오류·skip 0. `BUILD SUCCESSFUL in 4m 45s`, 7 tasks 모두 실행. AI 진단 서비스/HTTP 어댑터 42개와 Import 73개 포함 |
| 커밋 직전 회귀·아키텍처·bootJar | 11:02 종료, 5 suites / 26 tests, 실패·오류·skip 0. `BUILD SUCCESSFUL in 1m 11s`, 7 tasks 모두 실행. 위 전체 검사 이후 제품 코드 변경 없음 |

첫 장애 테스트 실행에는 DS-01의 `currentBalance`를 계좌 합계로 잘못 기대한 테스트 오류도 1건 있었다.
기존 계약의 대표 계좌 잔액(1,000원)과 DB의 두 계좌 합계(2,000원)를 각각 검증하도록 고쳤다.
제품 코드를 이 잘못된 기대에 맞추지는 않았다.

실행 명령(루트, Java 21):

```text
gradlew :financial-service:test --tests '*SyncJobWorkerTest' --tests '*CollectionOutcomeTest' --rerun-tasks --no-build-cache --max-workers=2
gradlew :financial-service:test --tests '*SchedulingIsolationTest' --tests '*SyncFailureIsolationTest' --tests '*SyncJobWorkerTest' --tests '*CollectionOutcomeTest' --max-workers=2
gradlew :financial-service:test :financial-service:bootJar --rerun-tasks --no-build-cache --max-workers=2
gradlew :financial-service:test --tests '*SchedulingIsolationTest' --tests '*SyncFailureIsolationTest' --tests '*SyncJobWorkerTest' --tests '*CollectionOutcomeTest' --tests '*ArchitectureRulesTest' :financial-service:bootJar --rerun-tasks --no-build-cache --max-workers=2
node node_modules/vitest/vitest.mjs run src/features/importfile/importfile.test.tsx
```

Windows 실행에는 기존 UTF-8 컴파일 init script와 Gradle JVM `-Xmx1g -Dfile.encoding=MS949 -Duser.timezone=Asia/Seoul`을 적용했다.
Gradle 경고는 기존 deprecated API·JVM class-data-sharing 경고다. 실금융 쓰기 테스트 태그는 제외한다.

## 무엇을 확인했는가

- 실제 Spring `@Scheduled` 등록을 사용하되 외부 대기 작업만 latch로 멈췄다. Outbox 또는 수집이 대기 중이어도 lease 복구, POS 정규화, 다른 외부 작업이 실행된다. latch는 테스트 종료 때 해제한다.
- 실제 PostgreSQL에서 제공자 포트에 일시/인증 오류를 주입했다. 재시도 불가 오류 우선, 자동 시도 상한 3회, 부분 성공 유지, 소스 조회·마지막 성공 시각 보존, 장애 해소 후 새 수집 성공을 확인했다.
- 복구로 실행 자격을 잃은 워커의 성공/실패 완료가 소스 상태와 마지막 성공 시각을 덮어쓰지 않는다. 실패 종료 시 계좌별 오류 기록도 남긴다.
- 기존 SSAFY HTTP 접속/읽기 타임아웃과 금융 작업 멱등성, AI 실패 시 확정 수치 제공·제한 재생성, Import 재접수는 재사용한다.

## 운영 시 확인할 것

Financial batch 안에서 `financial-outbox-*`, `financial-sync-*`, `financial-recovery-*`, `financial-local-*` 실행 자원이 분리된다. 기본 스레드는 각각 1개다. 새 서비스/포트/DB/이벤트는 없다.

| 실패 | 기존/보완된 동작 | 복구 확인 |
| --- | --- | --- |
| 금융 일시 오류·호출 제한 | 다음 수집 스윕에 재시도. 기존 `attempt_no/max_retries` 상한 유지 | Job 시도 횟수·오류, DS 마지막 성공 시각 확인 |
| 금융 인증 오류가 섞임 | 자동 반복을 중단하고 `EXTERNAL_AUTH_FAILED`로 종료 | 자격증명 복구 후 새 수집 요청 필요 |
| 일부 계좌 성공 | 성공 데이터 보존, 소스 PARTIAL, 수집 완료 지점 보존 | 미확보 계좌/구간 확인 후 재수집 |
| Kafka/수집 대기 | 다른 스케줄러와 lease 회수 계속 실행 | 전용 스레드 실행과 대기 Job/lease 확인 |
| AI 생성 장애 | 기존 진단의 확정 수치 + UNAVAILABLE | 원인 해소 후 기존 조회 재요청 |
| POS 파일 실패 | 기존 Import Job/재접수 흐름 | 파일·정책·멱등 키 보존과 결과 확인 |

## 아직 검증하지 않은 범위

- Toss Place 실시간 어댑터는 미구현(OI-001). SSAFY/LLM 실제 계정 장애, 운영 Kafka 중단, 배포 스모크는 실행하지 않았다.
- DS·SYNC 공개 Gateway 라우팅 및 해당 프론트 실호출은 기준 Develop에 없다. NFR-016의 연결 화면 전체 E2E/수동 재연결 완료로 보고하지 않는다.
- 외부 제공자별 circuit breaker·지수 backoff는 추가하지 않았다. 기존 유한 재시도·타임아웃과 실행 자원 격리를 유지하며, 다른 금융 POST를 자동 반복하지 않는다.
- MR 생성·병합·배포·Jira Done 처리는 하지 않았다. 사용자 커밋·푸시 요청에 따라 이 검증 기록도 같은 작업 브랜치의 게시 범위에 포함한다.

Docker는 이번 확인 시 4.91.0 / Engine 29.8.0으로 정상 응답했다. 이전 오류 후 이미 실행 중인 엔진을 사용했으며 이번 작업에서 Docker 복구·재설치·초기화는 하지 않았다.

## 변경 검토·보존

- `git diff --check` 통과. 루트 418의 HEAD·status·기존 20개 파일, 분리 폴더 241의 HEAD·status·기존 10개 파일을 보존 스냅샷과 비교했다. 파일 SHA-256 일치.
- 무관한 `docs/api-spec/endpoints/ai.zip` SHA-256 `b623da78ebd70ff70b0d07a94c93ebc342244ccccf8ec5061270866b51cc287d` 유지.
- Spec·현재 상태·OI-048·이 검증 기록을 갱신했다. 요구사항 문구, 공개 API/스키마 타입, ERD/마이그레이션/소유권, Kafka 이벤트, 고정 아키텍처, 프론트는 변경하지 않았다. 기존 계약 안의 실행 격리·재시도·완료 전이 보완이기 때문이다. Excel 요구사항 대응본의 수정 대상도 없다.
- 커밋 전 `git fetch origin` 후 Develop `be7976a`와 HEAD가 동일함을 확인했다. 미리 존재하는 353 원격 브랜치는 없었다. 이번 게시 준비에서 418·241 보존 비교도 다시 통과했다.
