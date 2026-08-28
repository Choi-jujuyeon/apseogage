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


-- alt_  알림
ALTER TABLE notification.alert
    ADD COLUMN public_id VARCHAR(40);
UPDATE notification.alert SET public_id = 'alt_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE notification.alert
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE notification.alert
    ADD CONSTRAINT uq_alert_public_id UNIQUE (public_id);
COMMENT ON COLUMN notification.alert.public_id IS
    'API 공개 식별자 (alt_ULID). 내부 PK 는 노출하지 않는다';
