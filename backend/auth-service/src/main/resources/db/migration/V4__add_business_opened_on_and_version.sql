-- 사업장 조회·선택·인가 (BIZ-01~04 · S15P21A308-333)
--
-- V1 의 core.business 에는 공개 계약이 요구하는 두 값이 없다.
-- 둘 다 NULL 허용 또는 기본값이 있는 추가라 기존 행을 백필하지 않아도 된다.

-- BIZ-01 요청·BIZ-02 응답의 openedOn.
-- store.opened_at 과 다른 값이다 — 저쪽은 매장 오픈, 이쪽은 사업 개시일이다.
-- 시각이 아니라 날짜다. 개업일에 시·분을 붙이면 타임존 경계에서 하루가 밀린다.
ALTER TABLE core.business ADD COLUMN opened_on DATE NULL;

-- BIZ-03 의 If-Match / ETag 낙관적 락 (공통규약 §8.2 VERSION_CONFLICT).
-- JPA @Version 이 쓴다. 기존 행은 0 에서 시작한다.
ALTER TABLE core.business ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN core.business.opened_on IS '사업 개시일 (BIZ-01). 매장 오픈일(store.opened_at)과 다르다';
COMMENT ON COLUMN core.business.version IS 'BIZ-03 If-Match/ETag 낙관적 락. JPA @Version';

-- BIZ-01 사업장 생성 중복 실행 방지.
--
-- Redis 가 아니라 DB 다. 멱등성 키는 Redis 허용 용도(NFR-019)이지만, 그것이 날아가면
-- 여기서는 사업장이 하나 더 만들어진다 — 영속 업무 데이터의 중복이다 (BR-022).
-- 회원가입(core.signup_idempotency, V3)과 같은 이유로 같은 방식을 쓴다.
CREATE TABLE core.business_idempotency (
  idempotency_key UUID NOT NULL,
  request_hash VARCHAR(64) NOT NULL,
  business_id BIGINT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL,
  CONSTRAINT business_idempotency_pk PRIMARY KEY (idempotency_key),
  CONSTRAINT business_idempotency_business_id_fk
    FOREIGN KEY (business_id) REFERENCES core.business (business_id)
);

CREATE INDEX fk_lookup_business_idempotency_business
	ON core.business_idempotency (business_id);

COMMENT ON TABLE core.business_idempotency IS 'BIZ-01 사업장 생성 중복 실행 방지';
COMMENT ON COLUMN core.business_idempotency.request_hash IS '같은 키를 다른 생성 본문에 재사용하는 것을 탐지하는 SHA-256';

-- BIZ-04 내 사업장 목록은 business_member 로 사용자의 사업장을 찾는다.
-- fk_lookup_31 (user_id 단일) 이 이미 있으나 status 로 걸러낸 뒤 정렬하므로
-- 활성 멤버십만 보는 부분 인덱스를 둔다. 탈퇴·해제된 행이 쌓여도 목록이 느려지지 않는다.
CREATE INDEX business_member_active_lookup
	ON core.business_member (user_id, business_id)
	WHERE status = 'ACTIVE';
