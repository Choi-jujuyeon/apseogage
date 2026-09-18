# S15P21A308-234 / BE-004 — 배포 설정·데이터 소스 조회 보완

## 배포에서 확인한 사실

- Jenkins의 기존 자동 배포가 `6995fe84`에서 `c6528081`로 완료됐다. CI gate 우회나 별도 강제 배포는 하지 않았다.
- Financial API·Batch 모두 `ADAPTER_FINANCIAL=real`, healthy이며 실행 중인 API 키가 수정된 서버 설정과 일치한다. 비밀값은 출력·저장하지 않았다.
- 사용자 테스트 계정의 공개 Gateway 계좌 조회는 HTTP 200, `accounts=[]`로 응답했다. requestId: `a3eb977f-d8b7-4e67-badc-758fb08dc676`.
- 공개 데이터 소스 목록은 HTTP 503을 재현했다. requestId: `51fcd6ec-d919-41f6-bb4a-ba2dae3099f7`.
- 해당 테스트 사업장에는 `BANK_ACCOUNT / CONNECTED / is_mock=true`지만 `seed_version`이 없는 소스가 있었다. 읽기 전용 DB 확인이며 기존 소스·계좌를 변경하지 않았다.
- Financial의 기존 조립기는 이 행을 그대로 응답하고 분석 준비에 포함한다. Gateway는 DS-01 계약의 필수 MOCK Seed 버전이 없으면 응답을 거절한다. 금융망 키 오류와 별도 문제다.

## 수정

- Financial 조립 시 Seed 버전이 null·빈 문자열·공백인 MOCK은 기존 계약 밖 소스 처리와 같이 제외한다.
- DS-01은 `analysisReadiness.missing`에 `표시할 수 없는 소스 N건`을 노출한다. 제외한 계좌가 분석 준비 완료 근거가 되지 않는다. DS-03은 기존 제외 행과 같이 404다.
- 기존 DB 행·계좌·거래는 보존한다. 임의 Seed 버전 지정, REAL 전환, 새 성공 자료 생성은 하지 않는다.
- 신규 DS-02 MOCK 연결은 Seed 버전이 없으면 저장·소유 인증 소비 전에 400으로 거절한다. 기존 DTO의 `seedVersion` 조건을 API 문서에도 명시했다.
- UI·고정 아키텍처·마이그레이션 변경은 없다. 다른 작업의 테스트 계좌·카드 생성 코드는 변경하지 않았다.

## 검증

- 수정 전 신규 단위 회귀 10건 실패: 잘못된 소스의 목록 포함·준비 완료 오판·Seed 없는 신규 생성 허용.
- 수정 후 동일 단위 회귀 10건 통과.
- 초기 DB 연계 테스트는 Docker 엔진 미기동으로 실패했다. Docker 로그에서 오래된 `sailor-ingest.sock` 접근 오류를 확인하고 임시 런타임 폴더를 백업 이름으로 보존한 뒤 재시작했다. Docker 29.8.0 응답을 확인했다. 이미지·볼륨·WSL 디스크는 삭제하지 않았다.
- Docker 복구 후 관련 81건 통과(실패·오류·건너뜀 0): 신규 단위 10건, 조회 24건, 연결 롤백 8건, 재연결·해제 17건, Controller 22건. 기존 불완전 소스와 계좌 행의 보존 및 타 사업장 격리도 확인했다.
- 실행: `:financial-service:test --tests '*DataSourceSeedReadinessTest' --tests '*DataSourceQueryServiceTest' --tests '*DataSourceControllerTest' --tests '*DataSourceConnectRollbackTest' --tests '*DataSourceReconnectAndDisconnectTest'`. Windows 한글 경로용 기존 UTF-8 컴파일 init script와 MS949 JVM 설정을 사용했다.
- `git diff --check` 통과. 전체 서비스 테스트·수정 코드의 배포 HTTP 검증은 실행하지 않았다.
- 발행 전 최신 origin/Develop `c6528081`과 동일 기준임을 확인했다. `:financial-service:bootJar` 성공, 관련 테스트 태스크는 코드 변경 없이 `UP-TO-DATE`였다(81건을 새로 실행한 것으로 집계하지 않음).

## 남은 인수

- 사용자 요청으로 `fix/be-data-source-readiness-S15P21A308-234`에서 코드·검증 문서를 함께 발행한다. 이번 수정은 아직 배포하지 않았으며 배포의 데이터 소스 503 해결로 보고하지 않는다.
- 다른 작업에서 테스트 계좌를 준비하면 공개 계좌 조회 → 1원 인증 → 연결 → 수집을 검증한다. 현재 200 빈 목록은 1원 인증·수집 성공을 뜻하지 않는다.
- BE-004 전체 Done 및 새 카드 수집 완료 판정은 하지 않는다.
