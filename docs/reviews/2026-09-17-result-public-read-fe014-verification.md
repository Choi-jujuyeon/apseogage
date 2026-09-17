# 303 / FE-014 저장 결과 공개 조회 검증

기준 Develop `baeced702`, 작업 `feature/fe-result-api-integration-S15P21A308-303`.
코드·Spec·명세 변경은 로컬 미커밋 상태다. 커밋·푸시·MR·배포·Jira 상태 변경 없음.

## 구현

SIM-02/03 공개 Gateway → 기존 Simulation 내부 조회와 실제 resultId 결과 화면을 연결했다.
검증된 사업장·매장 매핑, requestId, 중첩 공개 필드 projection, 공개 오류 allowlist를 적용했다.
프런트는 기존 판정·잔액·비교·AI 설명·카드 영향·개선안·근거 구획과 CSS를 유지한다.
기본 예상 그래프는 기본 숨김/선택 표시이며 일별 조회는 사용자가 펼칠 때 실행한다.
저장·활성화·편집 등 mutation은 아직 연결하지 않는다.

## 직접 실행한 검증

- 새 FE 테스트 최초 실행: SIM-02 요청/수치/일별 동작이 없어 5건 실패를 확인한 뒤 구현했다.
- 새 Gateway 테스트는 최초 Windows 한글 경로 ClassNotFound 환경 오류를 분리했다.
  Controller를 제외한 상태에서 `SIM-02/03 public Gateway controller is missing`로 5건 실패를
  확인하고 구현을 연결해 5건 통과했다. 초기 환경 오류를 제품 RED로 집계하지 않는다.
- NOT_EVALUABLE 목표가 미달 0개월로 보이던 경우와 기본 예상 토글 부재를 실패 테스트로
  확인해 수정했다. 기존 AI 설명 테스트의 mock은 설명 URL에만 응답하도록 한정했다.
- Gateway 선택 회귀: **45건, 실패/skip 0**. SIM 결과, AI Gateway, 권한 문맥 위조,
  ArchitectureRules, RequestId 관련 테스트다. HTTP transport는 실제 localhost test server를 사용했다.
- 프런트 전체: **67파일·797건 통과**. 타입 검사·린트·프로덕션 빌드 통과.
- 마지막 기본 예상 선택 토글 추가 후 결과 영역 재검사: **6파일·86건 통과**, 타입 검사 통과.
- 기존 경고: SocialCallback 의존성, AlertCards effect, jsdom scrollTo, 번들 크기,
  Java deprecated/JVM class sharing. 이번 변경의 신규 lint 오류는 없다.
- `git diff --check` 통과.

Windows 검증은 JDK21과 캐시 Gradle 8.14.4를 사용했다. 컴파일은 UTF-8 init script,
Gradle daemon은 MS949로 실행해 한글 경로의 Java worker classpath 문제를 피했다.
전역 설정은 바꾸지 않았다. FE 의존성은 깨끗한 infra424 node_modules의 읽기 재사용 junction이다.

## 아직 검증하지 않은 범위

실제 DB 결과를 생성한 Simulation·인증 Gateway의 연결과 브라우저 화면 대조는 이 실행에서
하지 않았다. transport 테스트의 fixture를 실제 LLM/DB/서버 결과로 간주하지 않는다.
따라서 상태는 **구현·자동 검증 완료 / 실제 서버·브라우저 통합 검증 대기**다.

과거 실적/손익/자료 품질/현재 관측 잔액의 생산 공백과 SCN·SIM-01·JOB·RES mutation 의존은
[Spec](../specs/2026-09-17-result-public-read-fe014.md)에 남겼다. 없거나 실패한 자료를 데모로
보충하지 않는다. 이 작업만으로 303 전체 제품 인수나 REVIEW→READY 승인을 선언하지 않는다.

## 문서 정렬

변경: 현재 상태, SIM-02/03 공개 경로의 구현 설명, SIM-I01/02 소비자 및 Gateway 경계 설명,
이 Spec·검증 기록. 기존 필드 이름·상태·계산 정책은 유지한다.
미변경: 고정 아키텍처, 요구사항의 의미, ERD/schema ownership/migration/event.
읽기 전용 adapter이므로 스키마 소유·데이터·이벤트를 바꾸지 않는다. 과거 동결 Spec을 수정하지 않는다.

## 결과 저장 후속 검증

사용자 승인된 311 / FE-017 RES-01 계약에 맞춰 저장 UI를 추가했다. 원본 scenarioId 누락을
실제 PostgreSQL 결과 조회 테스트의 RED로 확인한 뒤 조인 메타데이터를 노출했다.
Simulation 결과 조회/개선안 회귀 17건 및 Gateway 결과 경계 테스트가 통과했다.
저장 UI 최초 RED 후 정확한 계산 버전·If-Match, 409 입력 보존·자동 재시도 없음,
누락/잘못된 Snapshot ID 거절을 검증했다. 최종 FE 전체 68파일·801건, 타입·린트·빌드 통과.
RES-01 제공자는 311 브랜치이며 위 테스트는 FE fetch 응답 대역이다. 통합 배포 성공으로 해석하지 않는다.
공개 API 이름 입력은 RES-01의 1~40자 제한을 따른다. 목표 활성화는 저장한 계획 화면에 남긴다.

## 격리 실제 서버·브라우저 조회 검증

전용 PostgreSQL/Redis, 실제 Auth·Gateway·Simulation bootJar를 실행했다.
합성 시나리오/결과와 월별 12행·일별 30행을 직접 저장한 후 공개 HTTP로 SIM-02/03 200,
없는 결과·다른 매장 404, 미인증 401을 확인했다. 원본 계획 버전 7, Twin 18을 반환한다.
이는 실제 저장 결과 조회 통합 검증이며 Worker가 새 계산한 결과나 운영 금융 자료는 아니다.
브라우저에서 실제 로그인/사업장 선택 후 결과의 1,000,000원 일별 최저 잔액·2,200,000원
연말 잔액·계획 버전 7을 확인했다. 일별 상세 펼치기로 실제 30행을 표시했다.
AI 설명 실패는 결과 수치를 숨기지 않았고, 미제공 관측 잔액·손익은 자료 없음으로 남았다.
저장 폼의 계산 버전 7 안내와 빈 이름 제출 차단을 확인했다. RES-01 제공자가 별도311이라
이303 단독 런타임에서 저장 성공이나 전체 연쇄 동작은 주장하지 않는다.
