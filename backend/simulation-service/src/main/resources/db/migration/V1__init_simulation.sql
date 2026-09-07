-- simulation 스키마 초기 DDL
-- infra/erd/convert_erd.py 가 생성한다. 직접 수정하지 말고 스크립트를 고칠 것.
--
-- 규칙
--   TIMESTAMPTZ  전 구간 Asia/Seoul (docs 3-1). TIMESTAMP 는 타임존을 버린다
--   금액          BIGINT (원 단위 정수, FR-NORM-003). FLOAT/DOUBLE 금지
--   FK            같은 스키마 안에서만. business_id 등은 값 복사

CREATE TABLE simulation.scenario (
    scenario_id         BIGINT         NOT NULL,
    business_id         BIGINT         NOT NULL,
    created_by_user_id  BIGINT         NOT NULL,
    name                VARCHAR(100)   NOT NULL,
    status              VARCHAR(20)    NOT NULL,
    created_at          TIMESTAMPTZ    NOT NULL,
    updated_at          TIMESTAMPTZ    NOT NULL,
    store_id            BIGINT         NOT NULL,
    CONSTRAINT pk_scenario PRIMARY KEY (scenario_id)
);

COMMENT ON COLUMN simulation.scenario.status IS 'DRAFT / SAVED / ACTIVE / ARCHIVED - FR-RES-005. BR-017 사업장당 ACTIVE 최대 1개';
COMMENT ON COLUMN simulation.scenario.store_id IS '기획서 §77 Store 1:N Scenario. 매장당 ACTIVE 1개(BR-017 재해석)';

CREATE TABLE simulation.scenario_version (
    scenario_version_id   BIGINT         NOT NULL,
    scenario_id           BIGINT         NOT NULL,
    base_twin_version_id  BIGINT         NOT NULL,
    version_no            BIGINT         NOT NULL,
    operation_mode        VARCHAR(30)    NULL,
    created_at            TIMESTAMPTZ    NOT NULL,
    created_by_user_id    BIGINT         NOT NULL,
    CONSTRAINT pk_scenario_version PRIMARY KEY (scenario_version_id)
);

COMMENT ON COLUMN simulation.scenario_version.operation_mode IS 'SAFETY / BALANCED / GROWTH / CUSTOM - FR-SCN-018 운영 유형. 프로토타입 안정형 / 균형형 / 성장형';

CREATE TABLE simulation.scenario_action (
    scenario_action_id   BIGINT         NOT NULL,
    scenario_version_id  BIGINT         NOT NULL,
    action_type          VARCHAR(50)    NOT NULL,
    effect_type          VARCHAR(50)    NOT NULL,
    amount               BIGINT         NULL,
    rate                 DECIMAL(10,6)  NULL,
    start_at             TIMESTAMPTZ    NULL,
    end_at               TIMESTAMPTZ    NULL,
    recurrence           VARCHAR(30)    NULL,
    payment_terms        VARCHAR(50)    NULL,
    action_config        JSONB          NULL,
    source               VARCHAR(30)    NOT NULL,
    user_confirmed       BOOLEAN        NOT NULL,
    locked               BOOLEAN        NOT NULL,
    enabled              BOOLEAN        NOT NULL,
    created_at           TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_scenario_action PRIMARY KEY (scenario_action_id)
);

COMMENT ON COLUMN simulation.scenario_action.action_type IS 'EMPLOYEE_HIRING / EQUIPMENT_PURCHASE / INTERIOR / ADVERTISING / OPERATING_HOURS / LOAN_DRAWDOWN / LOAN_PREPAYMENT / PRICE_CHANGE / COST_STRUCTURE_CHANGE / SALES_DROP / MATERIAL_COST_RISE / SETTLEMENT_DELAY / EMERGENCY_EXPENSE / TEMPORARY_CLOSURE - FR-SCN-011 / FR-SCN-012 프리셋';
COMMENT ON COLUMN simulation.scenario_action.effect_type IS 'ONE_TIME / RECURRING / SALES_RATE / COST_RATE / SHIFT_TIMING / SUSPEND_OPERATION - FR-SCN-010 모든 프리셋은 공통 효과로 변환된다';
COMMENT ON COLUMN simulation.scenario_action.recurrence IS 'NONE / WEEKLY / MONTHLY';
COMMENT ON COLUMN simulation.scenario_action.action_config IS '카드별 특수 입력값. 예 EMPLOYEE_HIRING headCount / EQUIPMENT_PURCHASE installmentMonths';
COMMENT ON COLUMN simulation.scenario_action.source IS 'USER_INPUT / FINANCIAL_DATA / POLICY / AI_INTERPRETED - 기획서 §33. AI 가 출처 없는 금융 숫자를 만들지 못하게 한다';
COMMENT ON COLUMN simulation.scenario_action.locked IS 'BR-010 Hard Constraint. 잠근 조건은 탐색·재탐색에서 변경하지 않는다';

CREATE TABLE simulation.search_policy (
    search_policy_id       BIGINT         NOT NULL,
    scenario_version_id    BIGINT         NOT NULL,
    fixed_conditions       JSONB          NULL,
    searchable_variables   JSONB          NULL,
    preferences            JSONB          NULL,
    excluded_options       JSONB          NULL,
    financial_constraints  JSONB          NULL,
    max_candidates         INT            NOT NULL,
    max_retries            INT            NOT NULL,
    created_at             TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_search_policy PRIMARY KEY (search_policy_id)
);

COMMENT ON COLUMN simulation.search_policy.max_candidates IS 'FR-OPT-002 / 기획서 §39 MAX_SIMULATION_CANDIDATES = 100';

CREATE TABLE simulation.simulation_job (
    simulation_job_id          BIGINT         NOT NULL,
    business_id                BIGINT         NOT NULL,
    scenario_version_id        BIGINT         NULL,
    requested_by_user_id       BIGINT         NULL,
    job_type                   VARCHAR(30)    NOT NULL,
    trigger_type               VARCHAR(30)    NOT NULL,
    status                     VARCHAR(20)    NOT NULL,
    progress_percent           INT            NOT NULL,
    request_id                 VARCHAR(100)   NULL,
    idempotency_key            VARCHAR(255)   NULL,
    retry_count                INT            NOT NULL,
    max_retries                INT            NOT NULL,
    error_code                 VARCHAR(100)   NULL,
    error_message              VARCHAR(500)   NULL,
    requested_at               TIMESTAMPTZ    NOT NULL,
    started_at                 TIMESTAMPTZ    NULL,
    completed_at               TIMESTAMPTZ    NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    updated_at                 TIMESTAMPTZ    NOT NULL,
    current_stage              VARCHAR(50)    NULL,
    generated_candidate_count  INT            NOT NULL,
    evaluated_candidate_count  INT            NOT NULL,
    valid_candidate_count      INT            NOT NULL,
    infeasible_reason          JSONB          NULL,
    store_id                   BIGINT         NOT NULL,
    CONSTRAINT pk_simulation_job PRIMARY KEY (simulation_job_id)
);

COMMENT ON COLUMN simulation.simulation_job.job_type IS 'BASELINE / SIMULATION / OPTIMIZATION / REEVALUATION / BACKTEST';
COMMENT ON COLUMN simulation.simulation_job.trigger_type IS 'USER / SYSTEM / SCHEDULE / EVENT';
COMMENT ON COLUMN simulation.simulation_job.status IS 'QUEUED / RUNNING / SUCCEEDED / FAILED / CANCELLED - FR-JOB-002';
COMMENT ON COLUMN simulation.simulation_job.idempotency_key IS 'FR-JOB-006 동일 키 요청은 중복 실행하지 않는다';
COMMENT ON COLUMN simulation.simulation_job.current_stage IS 'STRUCTURING / GENERATING_CANDIDATES / SIMULATING / VALIDATING / RANKING / COMPLETED - FR-JOB-004';
COMMENT ON COLUMN simulation.simulation_job.generated_candidate_count IS 'FR-OPT-002 생성 후보 수';
COMMENT ON COLUMN simulation.simulation_job.evaluated_candidate_count IS 'FR-OPT-002 평가 후보 수';
COMMENT ON COLUMN simulation.simulation_job.valid_candidate_count IS 'FR-OPT-005 제약 통과 후보 수';
COMMENT ON COLUMN simulation.simulation_job.infeasible_reason IS 'FR-OPT-010 충돌 조건과 최소 완화 조건. 프로토타입 후보 카드 ''불가'' 표시 근거';
COMMENT ON COLUMN simulation.simulation_job.store_id IS '기획서 §77 매장 단위 Simulation. SIMULATION_RUN 은 이 Job 을 경유해 매장이 결정된다';

CREATE TABLE simulation.simulation_run (
    simulation_run_id      BIGINT         NOT NULL,
    twin_version_id        BIGINT         NOT NULL,
    simulation_job_id      BIGINT         NOT NULL,
    scenario_version_id    BIGINT         NULL,
    run_type               VARCHAR(30)    NOT NULL,
    result_type            VARCHAR(30)    NOT NULL,
    engine_version         VARCHAR(50)    NOT NULL,
    status                 VARCHAR(20)    NOT NULL,
    input_snapshot         JSONB          NOT NULL,
    started_at             TIMESTAMPTZ    NULL,
    completed_at           TIMESTAMPTZ    NULL,
    created_at             TIMESTAMPTZ    NOT NULL,
    forecast_rule_version  VARCHAR(50)    NULL,
    candidate_no           INT            NULL,
    is_representative      BOOLEAN        NOT NULL,
    tradeoff_type          VARCHAR(30)    NULL,
    rank_no                INT            NULL,
    baseline_run_id        BIGINT         NULL,
    horizon_start_at       TIMESTAMPTZ    NULL,
    horizon_end_at         TIMESTAMPTZ    NULL,
    constraint_violations  JSONB          NULL,
    CONSTRAINT pk_simulation_run PRIMARY KEY (simulation_run_id)
);

COMMENT ON COLUMN simulation.simulation_run.twin_version_id IS 'BR-020 장기 Job 은 시작 시점 Twin 버전으로 완료한다';
COMMENT ON COLUMN simulation.simulation_run.run_type IS 'BASELINE / SCENARIO / CANDIDATE / REEVALUATION / BACKTEST';
COMMENT ON COLUMN simulation.simulation_run.result_type IS 'PREVIEW / FINAL / REEVALUATED / BACKTEST - 요구사항 §9.1. BR-016 PREVIEW 는 저장·비교·알림 판정에 사용하지 않는다';
COMMENT ON COLUMN simulation.simulation_run.engine_version IS 'FR-SIM-015 계산식 변경 전후를 구분한다';
COMMENT ON COLUMN simulation.simulation_run.status IS 'QUEUED / RUNNING / SUCCEEDED / FAILED / CANCELLED';
COMMENT ON COLUMN simulation.simulation_run.input_snapshot IS 'FR-SIM-001 / NFR-004 입력 Snapshot 을 저장해 재현한다';
COMMENT ON COLUMN simulation.simulation_run.forecast_rule_version IS '기획서 §40 결과 재현성';
COMMENT ON COLUMN simulation.simulation_run.candidate_no IS 'Optimization Job 내 후보 번호';
COMMENT ON COLUMN simulation.simulation_run.is_representative IS 'FR-OPT-008 대표 Rescue Plan (최대 3개)';
COMMENT ON COLUMN simulation.simulation_run.tradeoff_type IS 'SAFETY / BALANCED / GROWTH / CUSTOM - 프로토타입 안정형 / 균형형 / 성장형';
COMMENT ON COLUMN simulation.simulation_run.rank_no IS 'FR-OPT-007 Preference 기반 순위';
COMMENT ON COLUMN simulation.simulation_run.baseline_run_id IS '논리 FK -> SIMULATION_RUN.simulation_run_id (self). FR-RES-002 비교 기준 Baseline Run 고정. ERD Cloud self-relation 은 컬럼명이 오염되므로 물리 관계선 없이 논리 참조로 둔다';
COMMENT ON COLUMN simulation.simulation_run.horizon_start_at IS '프로토타입 ''시뮬레이션 기간''';
COMMENT ON COLUMN simulation.simulation_run.horizon_end_at IS 'FR-SIM-003 30일 + 이후 12개월';
COMMENT ON COLUMN simulation.simulation_run.constraint_violations IS 'FR-OPT-005 / FR-OPT-006 Hard Constraint 위반 사유. 프로토타입 ''가능 / 불가''';

CREATE TABLE simulation.simulation_result (
    simulation_result_id     BIGINT         NOT NULL,
    simulation_run_id        BIGINT         NOT NULL,
    first_cash_gap_at        TIMESTAMPTZ    NULL,
    first_reserve_breach_at  TIMESTAMPTZ    NULL,
    minimum_balance          BIGINT         NOT NULL,
    minimum_balance_at       TIMESTAMPTZ    NULL,
    maximum_shortfall        BIGINT         NOT NULL,
    safety_margin            BIGINT         NOT NULL,
    cash_gap_recovery_at     TIMESTAMPTZ    NULL,
    ending_balance           BIGINT         NOT NULL,
    cause_contributions      JSONB          NULL,
    assumption_snapshot      JSONB          NULL,
    created_at               TIMESTAMPTZ    NOT NULL,
    reserve_recovery_at      TIMESTAMPTZ    NULL,
    comparison_metrics       JSONB          NULL,
    source_synced_at         TIMESTAMPTZ    NULL,
    risk_verdict             VARCHAR(20)    NOT NULL,
    CONSTRAINT pk_simulation_result PRIMARY KEY (simulation_result_id)
);

COMMENT ON COLUMN simulation.simulation_result.first_cash_gap_at IS 'BR-005 예상 종료 잔액이 0원 미만인 첫 시점';
COMMENT ON COLUMN simulation.simulation_result.first_reserve_breach_at IS 'BR-006 최소 유지 잔액 위반은 Cash Gap 과 별도 상태 (FR-RES-014)';
COMMENT ON COLUMN simulation.simulation_result.minimum_balance IS 'FR-SIM-007 전체 기간 최소 종료 잔액';
COMMENT ON COLUMN simulation.simulation_result.maximum_shortfall IS 'FR-SIM-008 최저 잔액이 음수면 절댓값, 아니면 0';
COMMENT ON COLUMN simulation.simulation_result.safety_margin IS 'BR-007 최저 예상 잔액 - 최소 유지 잔액';
COMMENT ON COLUMN simulation.simulation_result.cash_gap_recovery_at IS 'FR-SIM-010 0원 이상 회복 시점';
COMMENT ON COLUMN simulation.simulation_result.cause_contributions IS 'FR-SIM-012 카드·요인별 결과 기여도 (WHY)';
COMMENT ON COLUMN simulation.simulation_result.reserve_recovery_at IS 'FR-SIM-010 최소 유지 잔액 이상 회복 시점 (cash_gap_recovery_at 과 별개, FR-RES-014)';
COMMENT ON COLUMN simulation.simulation_result.comparison_metrics IS 'FR-SIM-011 추가 금융비용 / 신규 부채 / 일정 지연 / 계획 변경량';
COMMENT ON COLUMN simulation.simulation_result.source_synced_at IS '기획서 §61② 데이터 Freshness. 프로토타입 ''사업계좌 · 14:03 기준''';
COMMENT ON COLUMN simulation.simulation_result.risk_verdict IS 'SAFE / WARNING / RISK - 기획서 §74 판정 변화가 알림 트리거. FR-RES-013';

CREATE TABLE simulation.simulation_timeline (
    simulation_timeline_id  BIGINT         NOT NULL,
    simulation_run_id       BIGINT         NOT NULL,
    granularity             VARCHAR(20)    NOT NULL,
    period_start            TIMESTAMPTZ    NOT NULL,
    period_end              TIMESTAMPTZ    NOT NULL,
    opening_balance         BIGINT         NOT NULL,
    cash_in                 BIGINT         NOT NULL,
    cash_out                BIGINT         NOT NULL,
    closing_balance         BIGINT         NOT NULL,
    created_at              TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_simulation_timeline PRIMARY KEY (simulation_timeline_id)
);

COMMENT ON COLUMN simulation.simulation_timeline.granularity IS 'DAY / MONTH - FR-SIM-003 30일 일 단위, 이후 12개월 월 단위';

CREATE TABLE simulation.backtest_run (
    backtest_run_id      BIGINT         NOT NULL,
    simulation_run_id    BIGINT         NOT NULL,
    train_start_at       TIMESTAMPTZ    NOT NULL,
    train_end_at         TIMESTAMPTZ    NOT NULL,
    validation_start_at  TIMESTAMPTZ    NOT NULL,
    validation_end_at    TIMESTAMPTZ    NOT NULL,
    sales_mae            DECIMAL(20,4)  NULL,
    sales_wape           DECIMAL(10,6)  NULL,
    expense_mae          DECIMAL(20,4)  NULL,
    expense_wape         DECIMAL(10,6)  NULL,
    net_cash_flow_mae    DECIMAL(20,4)  NULL,
    net_cash_flow_wape   DECIMAL(10,6)  NULL,
    balance_mae          DECIMAL(20,4)  NULL,
    data_version         VARCHAR(100)   NOT NULL,
    feature_version      VARCHAR(100)   NULL,
    model_version        VARCHAR(100)   NULL,
    assumption_version   VARCHAR(100)   NULL,
    status               VARCHAR(20)    NOT NULL,
    error_message        VARCHAR(500)   NULL,
    created_at           TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_backtest_run PRIMARY KEY (backtest_run_id)
);

COMMENT ON COLUMN simulation.backtest_run.train_start_at IS 'FR-BT-004 앞 9개월 학습 구간';
COMMENT ON COLUMN simulation.backtest_run.validation_start_at IS 'FR-BT-004 뒤 3개월 검증 구간';
COMMENT ON COLUMN simulation.backtest_run.data_version IS 'FR-BT-001 골든 데이터셋은 Repository Fixture 로 버전 관리하고 여기서 참조만 한다';
COMMENT ON COLUMN simulation.backtest_run.status IS 'QUEUED / RUNNING / SUCCEEDED / FAILED';

CREATE TABLE simulation.backtest_timeline (
    backtest_timeline_id       BIGINT         NOT NULL,
    backtest_run_id            BIGINT         NOT NULL,
    period_start               TIMESTAMPTZ    NOT NULL,
    period_end                 TIMESTAMPTZ    NOT NULL,
    predicted_sales            BIGINT         NOT NULL,
    actual_sales               BIGINT         NOT NULL,
    predicted_expense          BIGINT         NOT NULL,
    actual_expense             BIGINT         NOT NULL,
    predicted_net_cash_flow    BIGINT         NOT NULL,
    actual_net_cash_flow       BIGINT         NOT NULL,
    predicted_closing_balance  BIGINT         NOT NULL,
    actual_closing_balance     BIGINT         NOT NULL,
    balance_difference         BIGINT         NOT NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_backtest_timeline PRIMARY KEY (backtest_timeline_id)
);


CREATE TABLE simulation.ai_structuring_session (
    ai_structuring_session_id  BIGINT         NOT NULL,
    request_id                 VARCHAR(100)   NULL,
    raw_utterance              VARCHAR(1000)  NOT NULL,
    status                     VARCHAR(30)    NOT NULL,
    current_stage              VARCHAR(30)    NULL,
    missing_fields             JSONB          NULL,
    clarification              JSONB          NULL,
    structured_output          JSONB          NULL,
    schema_retry_count         INT            NOT NULL,
    approved_at                TIMESTAMPTZ    NULL,
    error_code                 VARCHAR(100)   NULL,
    error_message              VARCHAR(500)   NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    updated_at                 TIMESTAMPTZ    NOT NULL,
    business_id                BIGINT         NOT NULL,
    user_id                    BIGINT         NOT NULL,
    scenario_version_id        BIGINT         NULL,
    store_id                   BIGINT         NULL,
    CONSTRAINT pk_ai_structuring_session PRIMARY KEY (ai_structuring_session_id)
);

COMMENT ON COLUMN simulation.ai_structuring_session.request_id IS 'FR-AI-015 / NFR-024 requestId';
COMMENT ON COLUMN simulation.ai_structuring_session.raw_utterance IS '사용자 자연어 원문. 예 ''10월에 직원 한 명 뽑고 머신도 올해 사고 싶어''';
COMMENT ON COLUMN simulation.ai_structuring_session.status IS 'STRUCTURING / NEEDS_CLARIFICATION / AWAITING_APPROVAL / APPROVED / CANCELLED / FAILED';
COMMENT ON COLUMN simulation.ai_structuring_session.current_stage IS 'FR-AI-015 STRUCTURE / VALIDATE / TOOL_CALL / VERIFY / EXPLAIN';
COMMENT ON COLUMN simulation.ai_structuring_session.missing_fields IS 'FR-SCN-004 필수값 누락 목록. 임의 생성하지 않는다';
COMMENT ON COLUMN simulation.ai_structuring_session.clarification IS 'FR-AI-002 확인 질문과 사용자 응답. 이미 확인된 값은 다시 묻지 않는다';
COMMENT ON COLUMN simulation.ai_structuring_session.structured_output IS 'FR-AI-001 승인된 Schema 를 만족하는 Decision Card / Search Policy';
COMMENT ON COLUMN simulation.ai_structuring_session.schema_retry_count IS 'FR-AI-016 최대 2회';
COMMENT ON COLUMN simulation.ai_structuring_session.approved_at IS 'FR-AI-003 승인 전 Tool 실행 금지';
COMMENT ON COLUMN simulation.ai_structuring_session.store_id IS '어느 매장 기준으로 구조화했는지';

-- ─────────────────────────────────────────────────────────
-- OUTBOX_EVENT — Scenario 전용 (SCENARIO_RISK_CHANGED 발행)
-- ─────────────────────────────────────────────────────────
CREATE TABLE simulation.outbox_event (
    event_id        UUID         NOT NULL,
    aggregate_type  VARCHAR(50)  NOT NULL,
    aggregate_id    VARCHAR(100) NOT NULL,
    event_type      VARCHAR(50)  NOT NULL,
    schema_version  INT          NOT NULL DEFAULT 1,
    business_id     BIGINT       NOT NULL,
    payload         JSONB        NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    occurred_at     TIMESTAMPTZ  NOT NULL,
    published_at    TIMESTAMPTZ  NULL,
    retry_count     INT          NOT NULL DEFAULT 0,
    error_message   VARCHAR(500) NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_simulation_outbox_event PRIMARY KEY (event_id),
    CONSTRAINT ck_simulation_outbox_status
        CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED'))
);

CREATE INDEX ix_simulation_outbox_pending
    ON simulation.outbox_event (status, occurred_at)
    WHERE status = 'PENDING';

-- ─────────────────────────────────────────────────────────
-- PROCESSED_EVENT — Scenario Consumer 멱등성
--
-- 기획서 §49: 단순 event_id UNIQUE 는 V1 에서 처리한 Event 를
-- V2 로 Replay 할 수 없다. processor_version 을 키에 넣는다.
-- ─────────────────────────────────────────────────────────
CREATE TABLE simulation.processed_event (
    event_id          UUID        NOT NULL,
    processor         VARCHAR(50) NOT NULL,
    processor_version VARCHAR(20) NOT NULL,
    event_type        VARCHAR(50) NOT NULL,
    processing_mode   VARCHAR(20) NOT NULL DEFAULT 'LIVE',
    processed_at      TIMESTAMPTZ NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_simulation_processed_event
        PRIMARY KEY (event_id, processor, processor_version),
    CONSTRAINT ck_simulation_processing_mode
        CHECK (processing_mode IN ('LIVE', 'REPLAY'))
);

-- ─────────────────────────────────────────────────────────
-- FK — 같은 스키마 안에서만 건다.
-- 스키마를 넘는 참조(business_id, twin_version_id 등)는 값 복사로 둔다.
-- ─────────────────────────────────────────────────────────
ALTER TABLE simulation.scenario_version
    ADD CONSTRAINT fk_scenario_version_scenario FOREIGN KEY (scenario_id)
    REFERENCES simulation.scenario (scenario_id);
ALTER TABLE simulation.scenario_action
    ADD CONSTRAINT fk_scenario_action_scenario_version FOREIGN KEY (scenario_version_id)
    REFERENCES simulation.scenario_version (scenario_version_id);
ALTER TABLE simulation.search_policy
    ADD CONSTRAINT fk_search_policy_scenario_version FOREIGN KEY (scenario_version_id)
    REFERENCES simulation.scenario_version (scenario_version_id);
ALTER TABLE simulation.simulation_job
    ADD CONSTRAINT fk_simulation_job_scenario_version FOREIGN KEY (scenario_version_id)
    REFERENCES simulation.scenario_version (scenario_version_id);
ALTER TABLE simulation.simulation_run
    ADD CONSTRAINT fk_simulation_run_simulation_job FOREIGN KEY (simulation_job_id)
    REFERENCES simulation.simulation_job (simulation_job_id);
ALTER TABLE simulation.simulation_run
    ADD CONSTRAINT fk_simulation_run_scenario_version FOREIGN KEY (scenario_version_id)
    REFERENCES simulation.scenario_version (scenario_version_id);
ALTER TABLE simulation.simulation_run
    ADD CONSTRAINT fk_simulation_run_baseline_run FOREIGN KEY (baseline_run_id)
    REFERENCES simulation.simulation_run (simulation_run_id);
ALTER TABLE simulation.simulation_result
    ADD CONSTRAINT fk_simulation_result_simulation_run FOREIGN KEY (simulation_run_id)
    REFERENCES simulation.simulation_run (simulation_run_id);
ALTER TABLE simulation.simulation_timeline
    ADD CONSTRAINT fk_simulation_timeline_simulation_run FOREIGN KEY (simulation_run_id)
    REFERENCES simulation.simulation_run (simulation_run_id);
ALTER TABLE simulation.backtest_run
    ADD CONSTRAINT fk_backtest_run_simulation_run FOREIGN KEY (simulation_run_id)
    REFERENCES simulation.simulation_run (simulation_run_id);
ALTER TABLE simulation.backtest_timeline
    ADD CONSTRAINT fk_backtest_timeline_backtest_run FOREIGN KEY (backtest_run_id)
    REFERENCES simulation.backtest_run (backtest_run_id);
ALTER TABLE simulation.ai_structuring_session
    ADD CONSTRAINT fk_ai_structuring_session_scenario_version FOREIGN KEY (scenario_version_id)
    REFERENCES simulation.scenario_version (scenario_version_id);

-- ─────────────────────────────────────────────────────────
-- 멱등성 UNIQUE (NFR-003)
-- 애플리케이션 코드만으로는 동시 요청에서 샌다. DB 가 최종 방어선이다.
-- ─────────────────────────────────────────────────────────
-- FR-JOB-006 재요청 시 기존 Job 을 반환한다
ALTER TABLE simulation.simulation_job
    ADD CONSTRAINT uq_simulation_job_idempotency UNIQUE (idempotency_key);
