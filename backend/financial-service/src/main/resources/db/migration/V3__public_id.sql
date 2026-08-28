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


-- ds_  데이터 소스
ALTER TABLE financial.data_source
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.data_source SET public_id = 'ds_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.data_source
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.data_source
    ADD CONSTRAINT uq_data_source_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.data_source.public_id IS
    'API 공개 식별자 (ds_ULID). 내부 PK 는 노출하지 않는다';

-- job_  동기화 Job
ALTER TABLE financial.sync_job
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.sync_job SET public_id = 'job_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.sync_job
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.sync_job
    ADD CONSTRAINT uq_sync_job_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.sync_job.public_id IS
    'API 공개 식별자 (job_ULID). 내부 PK 는 노출하지 않는다';

-- cfe_  현금흐름 이벤트
ALTER TABLE financial.cash_flow_event
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.cash_flow_event SET public_id = 'cfe_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.cash_flow_event
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.cash_flow_event
    ADD CONSTRAINT uq_cash_flow_event_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.cash_flow_event.public_id IS
    'API 공개 식별자 (cfe_ULID). 내부 PK 는 노출하지 않는다';

-- rp_  반복 패턴 (rc_ 반복 후보도 같은 테이블. status 로 구분)
ALTER TABLE financial.recurring_pattern
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.recurring_pattern SET public_id = 'rp_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.recurring_pattern
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.recurring_pattern
    ADD CONSTRAINT uq_recurring_pattern_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.recurring_pattern.public_id IS
    'API 공개 식별자 (rp_ULID). 내부 PK 는 노출하지 않는다';

-- sch_  예정 수입·지출
ALTER TABLE financial.settlement_expectation
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.settlement_expectation SET public_id = 'sch_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.settlement_expectation
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.settlement_expectation
    ADD CONSTRAINT uq_settlement_expectation_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.settlement_expectation.public_id IS
    'API 공개 식별자 (sch_ULID). 내부 PK 는 노출하지 않는다';

-- imp_  Import 파일
ALTER TABLE financial.import_file
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.import_file SET public_id = 'imp_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.import_file
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.import_file
    ADD CONSTRAINT uq_import_file_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.import_file.public_id IS
    'API 공개 식별자 (imp_ULID). 내부 PK 는 노출하지 않는다';

-- snp_  Twin Snapshot
ALTER TABLE financial.financial_twin_version
    ADD COLUMN public_id VARCHAR(40);
UPDATE financial.financial_twin_version SET public_id = 'snp_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE financial.financial_twin_version
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE financial.financial_twin_version
    ADD CONSTRAINT uq_financial_twin_version_public_id UNIQUE (public_id);
COMMENT ON COLUMN financial.financial_twin_version.public_id IS
    'API 공개 식별자 (snp_ULID). 내부 PK 는 노출하지 않는다';
