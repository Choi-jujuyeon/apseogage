# S15P21A308-311 / FE-017 검증 기록

2026-09-17 · `feature/fe-saved-reevaluation-integration-S15P21A308-311` · `baeced702` 기준 · 미커밋.

## 관측한 결과

- Gateway `SavedScenarioGatewayTest` 7건, Simulation `ScenarioLifecycleServiceTest` 27건 + `SavedScenarioHistoryQueryTest` 2건 + `SavedScenarioReevaluationTest` 3건: 39건, 실패/skip 0.
- lifecycle 27건은 Testcontainers PostgreSQL 17.11의 실제 Migration/트랜잭션/저장 결과 검증이다. Snapshot ID와 계산 버전 유지 테스트의 구현 전 RED(ClassNotFound)를 관측했다. 히스토리·Gateway·RES04 replay 테스트도 누락 클래스/경로 RED를 먼저 확인했다. 모든 FE 추가 테스트에 개별 RED가 있었다고 주장하지 않는다.
- 프런트 전체 69파일·801건 통과. 이후 추가한 비재시도 terminal reset 테스트를 포함한 PublicReevaluation 5건 통과. 타입 검사, lint, Vite 빌드 통과. 기존 SocialCallback/AlertCards lint 경고 2건, jsdom scrollTo/act 및 큰 번들 경고가 남는다.
- 마지막 미배치 카드(`executionMonths=[]`) 회귀 테스트의 RED를 확인한 뒤 실제 빈 배치를 허용했다. 이후 history 전체 6파일·106건 및 타입 검사를 다시 통과했다. 임의 실행 월을 생성하지 않는다.
- 리뷰 반영: null 계산 시각의 epoch 변환 제거, SaveTarget의 무관 필드 제거, Job progress의 생략/null 허용, retry-parent를 Job 상세에서 검증, 실패/취소 후 명시적 새 계산 준비, 잘린 페이지를 전체 목록으로 오인하지 않는 검사.

## 실제 HTTP

부모 작업이 만든 폐기 가능한 `fe303-pg-183b022f`/Redis에 합성 FINAL 결과(ScenarioVersion 7, TwinVersion 18)를 사용했다. 공유 `ssabangpalbang` 컨테이너나 운영 DB는 수정하지 않았다. 검증용 Java는 311 Auth/Gateway/Simulation/Notification jar이며 Financial 서버는 의도적으로 없는 상태다.

| 확인 | 관측 |
| --- | --- |
| 실제 Auth 로그인 후 인증/외부 매장 격리 | 무인증 401, 외부 매장 404 |
| 잘못된 If-Match | 409, 저장하지 않음 |
| 정확한 FINAL 저장 | 200, ETag `"7"`, scenarioVersion 7, 별도 `snp_` |
| 저장 히스토리 반복 조회 | 두 번 모두 200, 같은 snapshotId·저장 결과 |
| Financial 불가 시 RES-04 | 503, Job 개수 증가 없음 |
| 실제 Notification 동의 후 RES-02 | 200, 실제 동의 false 유지 |
| ACTIVE 목록·반복 활성화 | 목록 200, 반복 요청 409 |

로컬 재현 자료는 작업 루트 밖 `.codex-tmp/fe311-public-integration/runtime.ps1`, `verify.ps1`, `verification.json`이다. 결과 JSON에는 토큰을 저장하지 않았다. 초기 fixture는 합성 성공 Run의 누락 완료 시각을 채워 저장 계약에 맞췄다. 실제 엔진 실행, 실제 금융 데이터, 외부 제공자 검증이 아니다.

검증 후 해당 311 Java 프로세스와 허가된 폐기용 PostgreSQL/Redis 컨테이너만 정리했다. 별도 담당자가 303 Vite도 종료했으며 공유 컨테이너는 유지했다.

## 남은 통합 증거

- 303의 공개 SIM-02/03, 306의 공개 REEVALUATION JOB-01/03를 함께 둔 브라우저 왕복은 미검증이다. 독립 311 Gateway에는 이 별도 작업의 코드를 복제하지 않았다.
- 실제 ready Financial과 Worker를 통한 RES-04 성공 완료·최신 결과 readback은 아직 확인하지 않았다. 단위/접수 테스트 또는 실패 경로를 그 증거로 바꾸지 않는다.
- 새 snapshotId가 없는 기존 SAVED 데이터는 null이며 저장 시각·결과 필수 값이 없는 행은 FE 오류로 표시한다. 허위 수치를 넣지 않는다.
- V25(448) → V26(306) → V27(311)의 통합/배포 순서를 확인해야 한다. 운영 Migration 적용, 원격 CI, 커밋·푸시·MR은 수행하지 않았다.

## 문서 정합성

SCN/RES, 내부 Simulation 계약, FR-RES, 통합 요구사항의 보존 규칙, ERD, schema ownership, Spec/current-state를 함께 갱신했다. 고정 아키텍처는 수정하지 않았으며 기존 Job/Event 흐름을 재사용하므로 Event 계약 형식도 변경하지 않았다. 저장된 XLSX 대응 문서는 확인되지 않았다. 전체 REVIEW 계약을 일괄 READY로 바꾸지 않았다.
