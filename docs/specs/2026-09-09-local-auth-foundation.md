# 자체 계정 인증 기반

작성일: 2026-09-09

Jira: S15P21A308-331 (BE-002-1)

근거 Requirement:
- FR-AUTH-001
- FR-AUTH-002
- FR-AUTH-003
- FR-AUTH-012
- NFR-006
- NFR-008
- NFR-009
- NFR-011
- NFR-019
- NFR-020
- NFR-026

관련 API:
- AUTH-01
- AUTH-02
- AUTH-03
- AUTH-05
- AUTH-07
- AUTH-13
- AUTH-14

관련 Event:
- 없음

이전 Spec:
- 없음

요구사항과 차이:
- AUTH-01~03·05·07·13·14가 모두 `REVIEW`이므로 이번 변경은 Public HTTP 계약을 구현하지 않는다.
- Refresh Token의 영속 모델과 전달 방식은 합의 후 후속 변경으로 완성한다. ERD·Flyway V1·Redis Cache 어디에도 저장 모델이 없다.
- AUTH-03 응답 계약은 `refreshToken`을 필수로 요구하므로 위 항목이 정해질 때까지 AUTH-03은 계약대로 구현할 수 없다.
- AUTH-13·14의 오류 계약 중 `RESET_TOKEN_EXPIRED`·`RESET_TOKEN_ALREADY_USED`만 `ErrorCode`에 추가했다.
  두 코드는 `api-spec/common.md` §8.3 표에 없으므로 AUTH-13·14가 `READY`로 갈 때 표에 함께 넣어야 한다.
- `PASSWORD_POLICY_VIOLATION`은 추가하지 않았다. 같은 비밀번호 정책을 AUTH-02는 `VALIDATION_ERROR`로,
  AUTH-14는 `PASSWORD_POLICY_VIOLATION`으로 적어 두 계약이 어긋난다. 기존 §8.2에 있는 `VALIDATION_ERROR`를
  양쪽에 쓰고, 계약 전환 시 어느 쪽으로 맞출지 결정한다.
- `PublicId.Prefix`에 `prt_`를 추가했다. 규약 §5 표에는 없지만 ERD의 `password_reset_token.public_id`
  주석이 정해둔 값이며 임의로 만든 접두어가 아니다. 이 ID는 응답에 나가지 않는다.

API 변경 여부:
- 없음

Event Contract 변경 여부:
- 없음

## 목표

자체 이메일 계정의 가입·로그인과 RS256 Access Token 발급에 필요한 Auth Service 내부 기반을 만든다.
비밀번호 원문과 개인키가 저장소·응답·로그로 노출되지 않고, 로그인 실패 응답으로 계정 존재 여부를 구분할 수 없게 한다.

## 구현 범위

- `app_user`, `auth_identity`, `password_reset_token` 기존 테이블에 대응하는 JPA Entity와 Repository
- 이메일 정규화·중복 확인, 자체 회원가입, 자체 로그인 Application Service
- 8~64자 및 영문·숫자·특수문자 중 2종 이상 비밀번호 정책
- BCrypt 단방향 비밀번호 Hash
- RS256 Access Token 발급·검증과 키 설정 검증
- 비밀번호 재설정 Token 발급·확정 Application Service (일회용·30분 만료·재발급 시 이전 Token 폐기)
- 단위 테스트 및 PostgreSQL 통합 테스트

## 제외 범위

- Gateway의 `/api/v1/**` Public Controller·Request·Response DTO
- Refresh Token 발급·Rotation·암호화 영속 저장·폐기
- Redis Access Token·인가·멱등성 Cache
- 비밀번호 재설정 메일 발송과 AUTH-13·14 HTTP 처리
- 비밀번호 재설정 성공 시의 Refresh Token 폐기·Redis Cache 제거 (AUTH-14 §5)
- AUTH-13의 이메일·IP 요청 제한 (`RATE_LIMITED`)
- Toss·Kakao OAuth
- PortOne CI 본인인증과 계정 연결
- 사업장 생성·조회·선택

제외 항목은 같은 BE-002 상위 업무에 포함되지만, 각각 S15P21A308-230·332·243·333의 선행 구현 또는 `REVIEW → READY` 계약 전환이 필요하다.

## 핵심 설계

### 사용자와 로그인 수단 분리

Canonical 사용자는 `app_user` 한 행이며 자체 로그인 수단은 `auth_identity(provider=LOCAL)`로 저장한다.
외부에는 BIGINT PK가 아니라 `usr_`·`aid_` Public ID만 사용할 수 있게 Entity 경계에서 생성한다.

### 비밀번호 보호

비밀번호는 BCrypt strength 12로 Hash한 값만 `password_hash`에 저장한다.
정책 오류의 상세에는 입력 원문을 포함하지 않는다. BCrypt의 72-byte 한계도 가입 전에 검사한다.

### 계정 열거 방지

로그인 실패는 이메일 미존재·비밀번호 불일치·비활성 사용자 모두 `INVALID_CREDENTIALS` 하나로 처리한다.
이메일이 없더라도 dummy BCrypt Hash 비교를 수행해 명백한 처리 시간 차이를 줄인다.

### 비밀번호 재설정 Token

Token 원문은 32byte 난수의 Base64URL이고 DB에는 SHA-256 Hash만 저장한다.
원문이 사용자가 고른 비밀번호가 아니라 256bit 난수이므로 BCrypt의 Work Factor가 필요 없고,
결정적 Hash여야 `UNIQUE(token_hash)`로 한 번에 조회할 수 있다.

없는 Token과 만료된 Token은 모두 `RESET_TOKEN_EXPIRED` 하나로 답한다.
구분하면 유효한 Token을 찾는 수단이 되므로 로그인 실패를 하나로 합친 것과 같은 기준을 쓴다.
비활성 사용자와 사라진 LOCAL 수단도 같은 코드로 처리한다.

Token 검사를 비밀번호 정책보다 먼저 한다. 만료된 링크라면 비밀번호를 고쳐도 다시 요청해야 하므로
정책 오류를 먼저 보여주면 사용자가 두 번 헛수고하고, 인증되지 않은 요청의 비밀번호를 Hash하게 된다.

### Access Token

Auth Service만 PKCS#8 RSA 개인키로 RS256 서명한다. 공개키는 X.509 형식으로 검증에 사용한다.
JWT에는 `sub=usr_...`, `iat`, `exp`만 넣고 개인정보를 넣지 않는다. 설정된 키 쌍은 기동 시 서명·검증으로 일치 여부를 확인한다.

## API 영향

없다. 관련 Public API는 모두 `REVIEW`이며 이번 변경에서 Controller와 DTO를 추가하지 않는다.

## DB 영향

Schema 변경은 없다. 기존 Flyway V1의 `core.app_user`와 `core.auth_identity`를 사용한다.
적용된 V1 파일은 수정하지 않는다.

## Event 영향

없다. Auth Service는 Kafka Producer·Consumer를 갖지 않는다.

## 예외 상황

- 잘못된 이메일·표시명·비밀번호 정책은 원문을 노출하지 않는 검증 오류로 처리한다.
- 동시 중복 가입은 사전 조회뿐 아니라 DB Unique 제약 위반도 `EMAIL_ALREADY_EXISTS`로 변환한다.
- 이메일 미존재·비밀번호 불일치·비활성 계정은 모두 `INVALID_CREDENTIALS`로 처리한다.
- JWT 키 누락·형식 오류·키 쌍 불일치·0 이하 TTL은 애플리케이션 기동을 실패시킨다.
- 만료 시각과 현재 시각이 같으면 Access Token과 재설정 Token은 만료된 것으로 처리한다.
- 재설정 요청의 이메일 형식 오류만 거부하고, 계정 미존재·비활성은 빈 결과로 돌려 응답이 갈리지 않게 한다.
- 사용·폐기된 재설정 Token은 `RESET_TOKEN_ALREADY_USED`, 만료·미존재는 `RESET_TOKEN_EXPIRED`로 처리한다.
- 재설정 확정의 비밀번호 정책 위반은 Token을 소비하지 않아 같은 링크로 다시 시도할 수 있다.

## 테스트 기준

- 유효한 회원가입은 사용자와 LOCAL Identity를 각각 한 건 저장한다.
- 저장된 Hash와 오류 메시지에 비밀번호 원문이 없다.
- 이메일은 trim·소문자 정규화 후 중복을 판정한다.
- 존재하지 않는 이메일과 잘못된 비밀번호가 같은 오류 코드를 반환한다.
- JWT는 RS256과 필수 Claim만 사용하며 위조·다른 알고리즘·만료·잘못된 사용자를 거부한다.
- 개인키·공개키 누락 및 불일치 설정은 Bean 생성을 거부한다.
- 재설정 Token은 원문을 저장·로그하지 않고, 같은 원문이 같은 Hash가 되어 `UNIQUE(token_hash)`로 조회된다.
- 재발급하면 이전 Token 행이 폐기 상태로 남고 그 Token으로는 확정할 수 없다.
- 재설정 후 새 비밀번호로 로그인되고 이전 비밀번호와 사용한 Token은 막힌다.
- 전체 Auth 테스트와 ArchitectureRulesTest를 JDK 21에서 실행한다.

## 검증 기록

2026-09-09 `./gradlew :auth-service:test` (JDK 21, Temurin 21.0.12.1) 기준 **89개 중 76개 통과**다.

실패 13개는 전부 Testcontainers가 `postgres:17.11` 이미지를 받지 못해 ApplicationContext 로딩에서
끝난 것이다 (`DockerClientException: Could not pull image ... httpReadSeeker: ... EOF`).
단정 실패(`AssertionError`)는 한 건도 없다.

| 테스트 | 결과 |
| --- | --- |
| `JwtProviderTest` | 13개 통과 |
| `LocalAuthServiceTest` | 8개 통과 |
| `PasswordResetServiceTest` | 14개 통과 |
| `ResetTokenTest` | 7개 통과 |
| `JwtConfigurationTest` | 4개 통과 |
| `PasswordPolicyTest` | 4개 통과 |
| `CommonErrorContractTest` | 23개 통과 |
| `ArchitectureRulesTest` | 3개 통과 |
| `DataSourceConfigTest` | 5개 미실행 (Docker) |
| `FlywayMigrationTest` | 5개 미실행 (Docker) |
| `LocalAuthPersistenceTest` | 1개 미실행 (Docker) |
| `PasswordResetPersistenceTest` | 2개 미실행 (Docker) |

`DataSourceConfigTest`·`FlywayMigrationTest`는 이번 변경 이전부터 있던 테스트이므로 같은 원인임을
확인했다. 이미지를 받을 수 있는 환경에서 통합 테스트 13개를 다시 실행해야 MR 병합 조건을 채운다.
