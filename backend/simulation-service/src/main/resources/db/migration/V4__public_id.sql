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


-- scn_  시나리오
ALTER TABLE simulation.scenario
    ADD COLUMN public_id VARCHAR(40);
UPDATE simulation.scenario SET public_id = 'scn_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE simulation.scenario
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE simulation.scenario
    ADD CONSTRAINT uq_scenario_public_id UNIQUE (public_id);
COMMENT ON COLUMN simulation.scenario.public_id IS
    'API 공개 식별자 (scn_ULID). 내부 PK 는 노출하지 않는다';

-- card_  의사결정·충격 카드
ALTER TABLE simulation.scenario_action
    ADD COLUMN public_id VARCHAR(40);
UPDATE simulation.scenario_action SET public_id = 'card_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE simulation.scenario_action
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE simulation.scenario_action
    ADD CONSTRAINT uq_scenario_action_public_id UNIQUE (public_id);
COMMENT ON COLUMN simulation.scenario_action.public_id IS
    'API 공개 식별자 (card_ULID). 내부 PK 는 노출하지 않는다';

-- res_  시뮬레이션 결과 (prv_ PREVIEW 도 같은 테이블. result_kind 로 구분)
ALTER TABLE simulation.simulation_result
    ADD COLUMN public_id VARCHAR(40);
UPDATE simulation.simulation_result SET public_id = 'res_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE simulation.simulation_result
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE simulation.simulation_result
    ADD CONSTRAINT uq_simulation_result_public_id UNIQUE (public_id);
COMMENT ON COLUMN simulation.simulation_result.public_id IS
    'API 공개 식별자 (res_ULID). 내부 PK 는 노출하지 않는다';

-- bsl_  실행 (기준 미래 포함)
ALTER TABLE simulation.simulation_run
    ADD COLUMN public_id VARCHAR(40);
UPDATE simulation.simulation_run SET public_id = 'bsl_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE simulation.simulation_run
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE simulation.simulation_run
    ADD CONSTRAINT uq_simulation_run_public_id UNIQUE (public_id);
COMMENT ON COLUMN simulation.simulation_run.public_id IS
    'API 공개 식별자 (bsl_ULID). 내부 PK 는 노출하지 않는다';

-- bt_  백테스트
ALTER TABLE simulation.backtest_run
    ADD COLUMN public_id VARCHAR(40);
UPDATE simulation.backtest_run SET public_id = 'bt_' || gen_random_uuid()
    WHERE public_id IS NULL;
ALTER TABLE simulation.backtest_run
    ALTER COLUMN public_id SET NOT NULL;
ALTER TABLE simulation.backtest_run
    ADD CONSTRAINT uq_backtest_run_public_id UNIQUE (public_id);
COMMENT ON COLUMN simulation.backtest_run.public_id IS
    'API 공개 식별자 (bt_ULID). 내부 PK 는 노출하지 않는다';
