# Gateway JWT·Private 서비스 경계 기반

작성일: 2026-09-09

Jira: S15P21A308-228 (INF-008)

근거 Requirement:
- NFR-006
- NFR-007
- NFR-008
- NFR-009
- NFR-010
- NFR-011
- NFR-019
- NFR-026

관련 API:
- 없음

관련 Event:
- 없음

이전 Spec:
- [2026-09-07-auth-service-split.md](2026-09-07-auth-service-split.md)
- [2026-09-07-deploy-topology-v53.md](2026-09-07-deploy-topology-v53.md)

요구사항과 차이:
- 고정 아키텍처 그림에는 Gateway가 JWT·권한 판정을 Auth에 위임한다고 적혀 있으나 `CURRENT_STATE.md`와 NFR-011의 구체화는 Gateway가 RS256 공개키로 서비스 Token을 로컬 검증하도록 정한다. 이번 작업은 후자를 따른다.
- 인증이 필요 없는 `AUTH-02` 회원가입부터 Public Controller를 연결한다. 로그인 이후 경로의
  JWT 필터 allowlist는 나머지 Auth 라우팅을 추가할 때 함께 확정한다.

API 변경 여부:
- `POST /api/v1/auth/signup`을 Auth의 `POST /internal/auth/signup`으로 전달한다.
- Gateway는 UUID `Idempotency-Key`를 검증하고, `X-Request-Id`와
  `X-Internal-Caller: gateway`를 내부 호출에 추가한다.
- Auth가 반환한 최초 `201`, 동일 요청 재시도 `200`, 계약 오류 상태와 본문을 보존한다.

Event Contract 변경 여부:
- 없음

## 목표

Gateway가 Auth 개인키나 DB 연결 없이 RS256 Access Token의 서명·만료·사용자 공개 ID를 로컬 검증할 수 있게 한다.
기존 Compose·Nginx의 Public/Private 네트워크 경계를 회귀 검증할 수 있는 기반을 유지한다.

## 구현 범위

- Gateway 전용 RSA 공개키 설정
- RS256 Access Token 서명·만료·필수 Claim·`usr_` 공개 ID 검증기
- 공개키 누락·형식 오류를 기동 시 거부하는 설정 검증
- 단위·설정·아키텍처 테스트

## 제외 범위

- Access Token 발급과 개인키 처리
- Public API Controller·DTO와 인증 필터 경로 정책
- Redis 권한 Cache 조회·miss 시 Auth Internal REST
- Refresh Token 발급·저장·Rotation
- Compose·Nginx 토폴로지 재설계

## 핵심 설계

- Gateway에는 `JWT_PUBLIC_KEY_BASE64`만 주입한다. 개인키 설정과 서명 메서드는 두지 않는다.
- 공개키는 base64로 감싼 X.509 PEM을 읽고 RSA 키인지 확인한다.
- JWT는 정확히 RS256이어야 하며 `sub`, `iat`, `exp`를 필수로 검사한다.
- `sub`는 `usr_` Public ID만 허용한다. 내부 BIGINT나 개인정보 Claim을 신뢰하지 않는다.
- 만료만 `ACCESS_TOKEN_EXPIRED`, 위조·형식·Claim 오류는 `UNAUTHORIZED`로 통합한다.

## API 영향

없다. 향후 READY Public API와 Gateway Controller가 생길 때 이 검증기를 필터에서 사용한다.

## DB 영향

없다. Gateway는 DataSource·JPA·Flyway 의존성을 갖지 않는다.

## Event 영향

없다.

## 예외 상황

- 공개키가 누락되거나 base64·PEM·X.509 형식이 아니면 운영 Bean 생성을 거부한다.
- RS256 외 알고리즘, 위조 서명, 누락 Claim, 잘못된 `sub`는 인증 실패로 처리한다.
- `now >= exp`이면 만료로 처리한다.

## 테스트 기준

- Auth와 같은 RSA 키 쌍으로 만든 RS256 Token에서 동일한 `usr_` ID를 읽는다.
- 위조·다른 키·RS512·누락 Claim·잘못된 사용자 ID를 거부한다.
- 만료 직전은 통과하고 정확한 만료 시각부터 거부한다.
- 공개키 설정 누락·잘못된 PEM은 Application Context 생성을 실패시킨다.
- Gateway ArchitectureRulesTest와 전체 테스트가 통과한다.
