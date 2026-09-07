-- ─────────────────────────────────────────────────────────────
-- 외부 공개 식별자(public_id) 추가
--
-- API 공통규약 §5: 식별자는 `{접두어}_{ULID}` 문자열이다 (예: biz_01JAV8...).
-- 그런데 ERD 의 PK 는 BIGINT 다. 둘 다 만족시키려면 컬럼이 하나 더 필요하다.
--
--   business_id (BIGINT)  = 내부 PK. FK · 조인에 쓴다. 밖으로 나가지 않는다
--   public_id   (VARCHAR) = API 가 노출하는 값. 밖에서 들어오는 조회 키
--
-- PK 를 문자열로 바꾸지 않는 이유
--   FK 가 전부 연쇄로 바뀐다. 조인 성능도 나빠진다.
--   컬럼 추가는 영향 범위가 훨씬 작다.
--
-- 내부 PK 를 밖에 노출하지 않는 것은 그 자체로도 바람직하다.
--   /businesses/1 이면 /businesses/2 를 찍어보게 된다.
--   (권한은 막히지만 시도 자체를 줄이는 편이 낫다)
--
-- 길이 40 = 접두어 최대 5 + '_' + ULID 26 + 여유
-- 기존 행이 없으므로 바로 NOT NULL 로 올린다.
-- 운영 데이터가 있었다면 backfill -> NOT NULL 순서로 나눠야 한다.
-- ─────────────────────────────────────────────────────────────


-- usr_  사용자
ALTER TABLE core.app_user
    ADD COLUMN public_id VARCHAR(40);
UPDATE core.app_user SET public_id = 'usr_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE core.app_user
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE core.app_user
    ADD CONSTRAINT uq_app_user_public_id UNIQUE (public_id);
COMMENT ON COLUMN core.app_user.public_id IS
    'API 공개 식별자 (usr_ULID). 내부 PK 는 노출하지 않는다';

-- aid_  로그인 수단
ALTER TABLE core.auth_identity
    ADD COLUMN public_id VARCHAR(40);
UPDATE core.auth_identity SET public_id = 'aid_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE core.auth_identity
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE core.auth_identity
    ADD CONSTRAINT uq_auth_identity_public_id UNIQUE (public_id);
COMMENT ON COLUMN core.auth_identity.public_id IS
    'API 공개 식별자 (aid_ULID). 내부 PK 는 노출하지 않는다';

-- iv_  본인인증
ALTER TABLE core.user_identity
    ADD COLUMN public_id VARCHAR(40);
UPDATE core.user_identity SET public_id = 'iv_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE core.user_identity
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE core.user_identity
    ADD CONSTRAINT uq_user_identity_public_id UNIQUE (public_id);
COMMENT ON COLUMN core.user_identity.public_id IS
    'API 공개 식별자 (iv_ULID). 내부 PK 는 노출하지 않는다';

-- biz_  사업장
ALTER TABLE core.business
    ADD COLUMN public_id VARCHAR(40);
UPDATE core.business SET public_id = 'biz_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE core.business
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE core.business
    ADD CONSTRAINT uq_business_public_id UNIQUE (public_id);
COMMENT ON COLUMN core.business.public_id IS
    'API 공개 식별자 (biz_ULID). 내부 PK 는 노출하지 않는다';

-- str_  매장 (새 ERD 추가. 규약 접두어 표에 없어 str_ 로 제안)
ALTER TABLE core.store
    ADD COLUMN public_id VARCHAR(40);
UPDATE core.store SET public_id = 'str_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE core.store
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE core.store
    ADD CONSTRAINT uq_store_public_id UNIQUE (public_id);
COMMENT ON COLUMN core.store.public_id IS
    'API 공개 식별자 (str_ULID). 내부 PK 는 노출하지 않는다';
