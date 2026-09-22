# 424 / NFR-026 — Financial CI 회귀 수정

## 실패 근거

GitLab Develop `7e88b778`, pipeline #214741 / backend Job #610373을 직접 조회했다.
전체 보고서는 5353건 중 실패 13건이며, Financial은 2251건 중 13건 실패했다.
이전 frontend #214639의 라우팅 문구 실패와는 다른 문제다.

## 원인과 변경

- BE-020 / FR-TWIN-008: 비용 항목이 없는데 coverage만 AVAILABLE이면 null 비용을 언박싱했다. 원격 #484의 `b6de8971` 수정과 회귀 테스트를 동일하게 재사용했다. 해당 두 파일의 원격 커밋 대비 diff는 없다. 브랜치를 병합하거나 cherry-pick하지 않았다.
- BE-020: 승인 예상의 매출−비용에 비음수 금액 검사가 적용되어 정상적인 적자도 거절했다. 안전한 정수 범위의 음수를 보존한다. 매출 30원·비용 2009원 → 순현금 -1979원 회귀 테스트를 추가했다.
- AI-007 / FR-NORM-009·011: 병합된 한국어 부분 일치 정책에 맞춰 허용 단어만 추출됨을 검증하고, 월세 환불 입금을 지출로 규칙 분류하지 않음을 확인한다.
- BE-013 / FR-NORM-001·009·011: 최초 수집 뒤 일괄 분류가 실행되므로 전부 UNCLASSIFIED라는 낡은 기대를 제거했다. 규칙 제안과 미분류 보존, 사용자 미확정·재확인 상태를 함께 검증한다.
- BE-020 / FR-TWIN-008: 승인된 부분 비용 표시 계약에 따라 실제 계산값과 INCOMPLETE를 함께 검증한다. 과거 버전 동결·사업장 격리 검증을 유지한다.

제품 UI·API 스키마·DB·Event·고정 아키텍처·CI 설정은 변경하지 않는다. 기존 계약의 계산 오류와 회귀 테스트 정합성 수정이므로 새 계약을 만들지 않는다. 기존 병합 Spec은 보존한다.

## 검증

Java 21, 기존 UTF-8 compilation init 및 Windows MS949 Gradle JVM 설정을 사용한다. Docker 29.8.0 엔진을 직접 확인했고 Testcontainers PostgreSQL·Redis와 실제 Financial HTTP 테스트를 실행했다.

- 수정 전 원격과 같은 단위 테스트 실패 10건을 로컬에서 재현했다.
- 추가한 비용 누락·적자 회귀 테스트 2건이 수정 전 각각 NPE·금액 범위 예외로 실패했다.
- 계산 수정 후 실패 클래스 6개를 실행해 89건 중 기존 기대값 3건만 실패함을 확인했다. 부분 비용 350원을 null로 기대하는 사례 등을 직접 대조했다.
- 실패 클래스 6개 전체 재검증: 89건 통과, 실패·skip 0. PostgreSQL·Redis 및 실제 HTTP 경로 포함.
- Financial 전체 테스트 2253건 통과, 실패·오류·skip 0. `--rerun-tasks`로 실제 재실행했으며 10분 41초 후 exit 0을 확인했다.
- `:financial-service:bootJar` 및 `git diff --check` 통과. 기존 deprecated/unchecked/JVM sharing 및 Windows 줄바꿈 경고는 남아 있다.

실행 명령의 공통 환경은 Java 21 `JAVA_HOME`, `-I .../be231-java21/utf8-compilation.gradle`,
`-Dorg.gradle.jvmargs=-Xmx1g -Dfile.encoding=MS949 -Duser.timezone=Asia/Seoul`이다.
대상 클래스는 `SyncJobWorkerTest`, `TwinBaselineIntegrationTest`, `TwinBuildHttpTest`,
`GeneralClassificationPolicyTest`, `ApprovedBaselineProjectorTest`, `BaselineAssemblerTest`이며,
확대 검사는 `:financial-service:test :financial-service:bootJar --rerun-tasks --max-workers=2`다.
기본 task가 제외하는 외부 금융망 쓰기·별도 E2E는 이번에 실행하지 않는다.

원격 CI 재성공·배포 완료를 뜻하지 않는다. 커밋·푸시·병합은 이번 구현 요청에 포함되지 않는다.

## 발행 사전 확인

후속 사용자 요청으로 구현·검증 문서를 함께 커밋·푸시한다. 원격 Develop 7a79909a와 작업 기준 HEAD는 동일하다. 전체 2253건은 직전 구현 검증에서 실행한 결과이며 이후 제품·테스트 코드는 변경하지 않았다. #484 후속 70e90587에도 통합 테스트 3개 수정이 추가된 것을 확인했다. 이번 변경과 같은 실패를 다루므로 두 브랜치를 독립 수정으로 중복 병합하지 말고 차이를 확인한다. MR 생성·병합·배포는 수행하지 않는다.
