-- core 스키마 초기 DDL
-- infra/erd/convert_erd.py 가 생성한다. 직접 수정하지 말고 스크립트를 고칠 것.
--
-- 규칙
--   TIMESTAMPTZ  전 구간 Asia/Seoul (docs 3-1). TIMESTAMP 는 타임존을 버린다
--   금액          BIGINT (원 단위 정수, FR-NORM-003). FLOAT/DOUBLE 금지
--   FK            같은 스키마 안에서만. business_id 등은 값 복사

CREATE TABLE core.app_user (
    user_id       BIGINT         NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL,
    updated_at    TIMESTAMPTZ    NOT NULL,
    display_name  VARCHAR(100)   NULL,
    email         VARCHAR(255)   NULL,
    CONSTRAINT pk_app_user PRIMARY KEY (user_id)
);

COMMENT ON COLUMN core.app_user.status IS 'ACTIVE / SUSPENDED / WITHDRAWN';
COMMENT ON COLUMN core.app_user.display_name IS '프로토타입 마이페이지 계정 정보';
COMMENT ON COLUMN core.app_user.email IS '소셜 제공자 또는 로컬 가입 이메일. 화면·로그 노출 시 마스킹 (NFR-006)';

CREATE TABLE core.user_identity (
    identity_id              BIGINT         NOT NULL,
    user_id                  BIGINT         NOT NULL,
    identity_type            VARCHAR(20)    NOT NULL,
    identity_hash            VARCHAR(255)   NOT NULL,
    verified_at              TIMESTAMPTZ    NULL,
    created_at               TIMESTAMPTZ    NOT NULL,
    verification_provider    VARCHAR(30)    NULL,
    verification_request_id  VARCHAR(255)   NULL,
    CONSTRAINT pk_user_identity PRIMARY KEY (identity_id)
);

COMMENT ON COLUMN core.user_identity.identity_type IS 'CI / DI';
COMMENT ON COLUMN core.user_identity.identity_hash IS 'UNIQUE(identity_type, identity_hash) 가 계정 통합 키. 원문은 저장하지 않는다 (NFR-008)';
COMMENT ON COLUMN core.user_identity.verification_provider IS 'PORTONE';
COMMENT ON COLUMN core.user_identity.verification_request_id IS '본인인증 요청 추적 ID';

CREATE TABLE core.business (
    business_id                   BIGINT         NOT NULL,
    owner_user_id                 BIGINT         NOT NULL,
    name                          VARCHAR(100)   NOT NULL,
    business_type                 VARCHAR(50)    NOT NULL,
    minimum_reserve_balance       BIGINT         NOT NULL,
    status                        VARCHAR(20)    NOT NULL,
    created_at                    TIMESTAMPTZ    NOT NULL,
    updated_at                    TIMESTAMPTZ    NOT NULL,
    business_registration_number  VARCHAR(20)    NULL,
    is_primary                    BOOLEAN        NOT NULL,
    verification_status           VARCHAR(20)    NOT NULL,
    CONSTRAINT pk_business PRIMARY KEY (business_id)
);

COMMENT ON COLUMN core.business.business_type IS 'CAFE / RESTAURANT / ETC - FR-AUTH-004 업종';
COMMENT ON COLUMN core.business.minimum_reserve_balance IS 'FR-AUTH-006 최소 유지 희망 잔액. BR-007 안전마진 = 최저 예상 잔액 - 이 값';
COMMENT ON COLUMN core.business.status IS 'ACTIVE / ARCHIVED';
COMMENT ON COLUMN core.business.business_registration_number IS '사업자등록번호. 우리 서비스가 검증한 값만 넣는다. 테스트 가맹점 단계에서는 NULL. Provider 가 준 값은 DATA_SOURCE.external_business_number 에 따로 보관한다';
COMMENT ON COLUMN core.business.is_primary IS '대표 사업자. UNIQUE(owner_user_id) WHERE is_primary. 대표 ''매장'' 은 STORE.is_primary 로 별도 관리한다';
COMMENT ON COLUMN core.business.verification_status IS 'UNVERIFIED / VERIFIED - 토스 테스트 가맹점 단계에서는 실제 사업자번호가 없어도 가맹점을 만들 수 있으므로, 토스가 준 테스트 사업자번호를 검증된 값으로 취급하지 않는다';

CREATE TABLE core.business_member (
    business_member_id  BIGINT         NOT NULL,
    role                VARCHAR(20)    NOT NULL,
    status              VARCHAR(20)    NOT NULL,
    granted_at          TIMESTAMPTZ    NOT NULL,
    created_at          TIMESTAMPTZ    NOT NULL,
    updated_at          TIMESTAMPTZ    NOT NULL,
    business_id         BIGINT         NOT NULL,
    user_id             BIGINT         NOT NULL,
    CONSTRAINT pk_business_member PRIMARY KEY (business_member_id)
);

COMMENT ON COLUMN core.business_member.role IS 'OWNER / MANAGER / MEMBER - 기획서 §61① businessId 의 Owner/Member 검증';
COMMENT ON COLUMN core.business_member.status IS 'ACTIVE / REVOKED';

CREATE TABLE core.store (
    store_id     BIGINT         NOT NULL,
    name         VARCHAR(100)   NOT NULL,
    address      VARCHAR(255)   NULL,
    status       VARCHAR(20)    NOT NULL,
    is_primary   BOOLEAN        NOT NULL,
    opened_at    TIMESTAMPTZ    NULL,
    created_at   TIMESTAMPTZ    NOT NULL,
    updated_at   TIMESTAMPTZ    NOT NULL,
    business_id  BIGINT         NOT NULL,
    CONSTRAINT pk_store PRIMARY KEY (store_id)
);

COMMENT ON COLUMN core.store.name IS '기획서 §77 강남점 / 성수점 / 잠실점';
COMMENT ON COLUMN core.store.address IS '프로토타입 ''서울특별시 강남구 테헤란로 123''. BUSINESS 에서 이 컬럼으로 이동';
COMMENT ON COLUMN core.store.status IS 'PREPARING / ACTIVE / CLOSED';
COMMENT ON COLUMN core.store.is_primary IS '기획서 §77 ''최초 회원가입 시 대표 매장 1개를 먼저 등록''. 매장 전환 UX 의 기본 선택 매장. UNIQUE(business_id) WHERE is_primary';

CREATE TABLE core.audit_log (
    audit_log_id  BIGINT         NOT NULL,
    request_id    VARCHAR(100)   NULL,
    action        VARCHAR(100)   NOT NULL,
    target_type   VARCHAR(50)    NOT NULL,
    target_id     VARCHAR(100)   NOT NULL,
    before_data   JSONB          NULL,
    after_data    JSONB          NULL,
    created_at    TIMESTAMPTZ    NOT NULL,
    business_id   BIGINT         NOT NULL,
    user_id       BIGINT         NULL,
    CONSTRAINT pk_audit_log PRIMARY KEY (audit_log_id)
);

COMMENT ON COLUMN core.audit_log.request_id IS 'NFR-024 requestId 로그 연결';
COMMENT ON COLUMN core.audit_log.action IS 'TRANSACTION_EXCLUDED / CLASSIFICATION_CORRECTED / RULE_CHANGED / PATTERN_CONFIRMED / SCENARIO_CHANGED / ACCOUNT_MERGED';
COMMENT ON COLUMN core.audit_log.target_type IS '다형 참조이므로 물리 FK 없음';

-- ─────────────────────────────────────────────────────────
-- AUTH_IDENTITY — LOCAL_CREDENTIAL + SOCIAL_ACCOUNT 통합
--
-- 요구사항 §9 는 AuthIdentity(provider: LOCAL/TOSS/KAKAO) 하나로 정의한다.
-- 나누면 UNIQUE(provider, provider_user_id) 를 한 곳에서 보장할 수 없고
-- FR-AUTH-008("어떤 방식으로 로그인해도 같은 내부 사용자 ID")을 확인하려면
-- 두 테이블을 봐야 한다.
-- ─────────────────────────────────────────────────────────
CREATE TABLE core.auth_identity (
    auth_identity_id  BIGINT       NOT NULL,
    app_user_id       BIGINT       NOT NULL,
    provider          VARCHAR(20)  NOT NULL,
    provider_user_id  VARCHAR(255) NOT NULL,
    password_hash     VARCHAR(255) NULL,
    link_status       VARCHAR(20)  NOT NULL,
    verified_at       TIMESTAMPTZ  NULL,
    linked_at         TIMESTAMPTZ  NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_auth_identity PRIMARY KEY (auth_identity_id),
    CONSTRAINT uq_auth_identity_provider UNIQUE (provider, provider_user_id),
    CONSTRAINT fk_auth_identity_user FOREIGN KEY (app_user_id)
        REFERENCES core.app_user (user_id),
    CONSTRAINT ck_auth_identity_provider
        CHECK (provider IN ('LOCAL', 'TOSS', 'KAKAO')),
    -- FR-AUTH-002 자체 로그인만 비밀번호를 가진다. 원문이 아니라 단방향 Hash 다
    CONSTRAINT ck_auth_identity_local_password CHECK (
        (provider = 'LOCAL' AND password_hash IS NOT NULL)
        OR (provider <> 'LOCAL' AND password_hash IS NULL)
    )
);

COMMENT ON TABLE  core.auth_identity IS '로그인 수단. FR-AUTH-001 3종(LOCAL/TOSS/KAKAO)';
COMMENT ON COLUMN core.auth_identity.provider_user_id IS 'LOCAL 이면 이메일, 소셜이면 제공자 사용자 ID';
COMMENT ON COLUMN core.auth_identity.password_hash IS 'FR-AUTH-002 단방향 Hash. 원문 저장 금지';

-- ─────────────────────────────────────────────────────────
-- FK — 같은 스키마 안에서만 건다.
-- 스키마를 넘는 참조(business_id, twin_version_id 등)는 값 복사로 둔다.
-- ─────────────────────────────────────────────────────────
ALTER TABLE core.user_identity
    ADD CONSTRAINT fk_user_identity_user FOREIGN KEY (user_id)
    REFERENCES core.app_user (user_id);
ALTER TABLE core.business
    ADD CONSTRAINT fk_business_owner_user FOREIGN KEY (owner_user_id)
    REFERENCES core.app_user (user_id);
ALTER TABLE core.business_member
    ADD CONSTRAINT fk_business_member_business FOREIGN KEY (business_id)
    REFERENCES core.business (business_id);
ALTER TABLE core.business_member
    ADD CONSTRAINT fk_business_member_user FOREIGN KEY (user_id)
    REFERENCES core.app_user (user_id);
ALTER TABLE core.store
    ADD CONSTRAINT fk_store_business FOREIGN KEY (business_id)
    REFERENCES core.business (business_id);
ALTER TABLE core.audit_log
    ADD CONSTRAINT fk_audit_log_business FOREIGN KEY (business_id)
    REFERENCES core.business (business_id);
ALTER TABLE core.audit_log
    ADD CONSTRAINT fk_audit_log_user FOREIGN KEY (user_id)
    REFERENCES core.app_user (user_id);

-- ─────────────────────────────────────────────────────────
-- 멱등성 UNIQUE (NFR-003)
-- 애플리케이션 코드만으로는 동시 요청에서 샌다. DB 가 최종 방어선이다.
-- ─────────────────────────────────────────────────────────
-- 같은 사용자를 같은 사업장에 두 번 넣지 않는다
ALTER TABLE core.business_member
    ADD CONSTRAINT uq_business_member UNIQUE (business_id, user_id);

-- ─────────────────────────────────────────────────────────
-- 부분 UNIQUE 인덱스
-- CONSTRAINT 로는 대표는 하나 를 표현할 수 없다.
-- UNIQUE(a, is_primary) 는 is_primary=false 인 행까지 하나로 묶는다.
-- ─────────────────────────────────────────────────────────
-- FR-AUTH-005 사용자당 대표 사업장 1개
CREATE UNIQUE INDEX uq_business_primary_per_owner
    ON core.business (owner_user_id)
    WHERE is_primary;
-- 기획서 §77 사업장당 대표 매장 1개
CREATE UNIQUE INDEX uq_store_primary_per_business
    ON core.store (business_id)
    WHERE is_primary;
