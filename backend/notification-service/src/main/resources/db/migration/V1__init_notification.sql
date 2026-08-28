-- notification 스키마 초기 DDL
-- infra/erd/convert_erd.py 가 생성한다. 직접 수정하지 말고 스크립트를 고칠 것.
--
-- 규칙
--   TIMESTAMPTZ  전 구간 Asia/Seoul (docs 3-1). TIMESTAMP 는 타임존을 버린다
--   금액          BIGINT (원 단위 정수, FR-NORM-003). FLOAT/DOUBLE 금지
--   FK            같은 스키마 안에서만. business_id 등은 값 복사

CREATE TABLE notification.alert (
    alert_id              BIGINT         NOT NULL,
    business_id           BIGINT         NOT NULL,
    scenario_id           BIGINT         NULL,
    alert_type            VARCHAR(50)    NOT NULL,
    severity              VARCHAR(20)    NOT NULL,
    title                 VARCHAR(200)   NOT NULL,
    message               VARCHAR(1000)  NOT NULL,
    source_event_id       VARCHAR(100)   NULL,
    is_read               BOOLEAN        NOT NULL,
    read_at               TIMESTAMPTZ    NULL,
    created_at            TIMESTAMPTZ    NOT NULL,
    previous_value        JSONB          NULL,
    current_value         JSONB          NULL,
    dedup_key             VARCHAR(255)   NOT NULL,
    target_type           VARCHAR(50)    NULL,
    target_id             VARCHAR(100)   NULL,
    anomaly_detection_id  BIGINT         NULL,
    ai_explanation        VARCHAR(1000)  NULL,
    store_id              BIGINT         NULL,
    CONSTRAINT pk_alert PRIMARY KEY (alert_id)
);

COMMENT ON COLUMN notification.alert.alert_type IS 'SALES_DROP / MATERIAL_COST_RATIO_SPIKE / SETTLEMENT_AMOUNT_MISMATCH / SETTLEMENT_DELAY / RECURRING_COST_CHANGED / SCENARIO_SAFETY_MARGIN_DROPPED / SCENARIO_NEW_CASH_GAP / UNKNOWN_TRANSACTION - 기획서 §51 알림 후보 + §74';
COMMENT ON COLUMN notification.alert.severity IS 'INFO / WARNING / CRITICAL - 요구사항 §9.1';
COMMENT ON COLUMN notification.alert.source_event_id IS 'OUTBOX_EVENT.event_id 를 trace id 로만 사용. 물리 FK 없음';
COMMENT ON COLUMN notification.alert.previous_value IS 'FR-ALERT-002 변화 전 값';
COMMENT ON COLUMN notification.alert.current_value IS 'FR-ALERT-002 변화 후 값';
COMMENT ON COLUMN notification.alert.dedup_key IS 'UNIQUE(business_id, dedup_key) - FR-ALERT-005 / BR-019 중복 알림 억제. 예 business:10:twin:18:SALES_DROP';
COMMENT ON COLUMN notification.alert.target_type IS 'FR-ALERT-006 연결 대상 종류. 다형 참조이므로 물리 FK 없음';
COMMENT ON COLUMN notification.alert.target_id IS 'FR-ALERT-006 연결 대상 ID';
COMMENT ON COLUMN notification.alert.ai_explanation IS '프로토타입 ''AI 도우미의 설명''. 숫자 판정(ANOMALY_DETECTION)과 분리해 보관';
COMMENT ON COLUMN notification.alert.store_id IS '기획서 §77 Store - Anomaly / Notification';

CREATE TABLE notification.alert_impact (
    alert_impact_id    BIGINT         NOT NULL,
    impact_type        VARCHAR(30)    NOT NULL,
    previous_verdict   VARCHAR(20)    NULL,
    current_verdict    VARCHAR(20)    NULL,
    previous_value     BIGINT         NULL,
    current_value      BIGINT         NULL,
    created_at         TIMESTAMPTZ    NOT NULL,
    alert_id           BIGINT         NOT NULL,
    scenario_id        BIGINT         NULL,
    simulation_run_id  BIGINT         NULL,
    CONSTRAINT pk_alert_impact PRIMARY KEY (alert_impact_id)
);

COMMENT ON COLUMN notification.alert_impact.impact_type IS 'NEW_CASH_GAP / SAFETY_MARGIN_DROP / RESERVE_BREACH / VERDICT_CHANGED';
COMMENT ON COLUMN notification.alert_impact.previous_verdict IS 'SAFE / WARNING / RISK';
COMMENT ON COLUMN notification.alert_impact.current_verdict IS '기획서 §74 SAFE -> WARNING / RISK';
COMMENT ON COLUMN notification.alert_impact.previous_value IS '예 기존 안전마진 +500만원';
COMMENT ON COLUMN notification.alert_impact.current_value IS '예 새 안전마진 -300만원';

CREATE TABLE notification.notification_preference (
    notification_preference_id   BIGINT         NOT NULL,
    user_id                      BIGINT         NOT NULL,
    auto_reevaluation_enabled    BOOLEAN        NOT NULL,
    in_app_notification_enabled  BOOLEAN        NOT NULL,
    created_at                   TIMESTAMPTZ    NOT NULL,
    updated_at                   TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_notification_preference PRIMARY KEY (notification_preference_id)
);

COMMENT ON COLUMN notification.notification_preference.auto_reevaluation_enabled IS 'FR-ALERT-007 철회 후 새 알림을 생성하지 않는다';

-- ─────────────────────────────────────────────────────────
-- PROCESSED_EVENT — Notification Consumer 멱등성
-- ─────────────────────────────────────────────────────────
CREATE TABLE notification.processed_event (
    event_id          UUID        NOT NULL,
    processor         VARCHAR(50) NOT NULL,
    processor_version VARCHAR(20) NOT NULL,
    event_type        VARCHAR(50) NOT NULL,
    processing_mode   VARCHAR(20) NOT NULL DEFAULT 'LIVE',
    processed_at      TIMESTAMPTZ NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_notification_processed_event
        PRIMARY KEY (event_id, processor, processor_version),
    CONSTRAINT ck_notification_processing_mode
        CHECK (processing_mode IN ('LIVE', 'REPLAY'))
);

-- ─────────────────────────────────────────────────────────
-- FK — 같은 스키마 안에서만 건다.
-- 스키마를 넘는 참조(business_id, twin_version_id 등)는 값 복사로 둔다.
-- ─────────────────────────────────────────────────────────
ALTER TABLE notification.alert_impact
    ADD CONSTRAINT fk_alert_impact_alert FOREIGN KEY (alert_id)
    REFERENCES notification.alert (alert_id);

-- ─────────────────────────────────────────────────────────
-- 멱등성 UNIQUE (NFR-003)
-- 애플리케이션 코드만으로는 동시 요청에서 샌다. DB 가 최종 방어선이다.
-- ─────────────────────────────────────────────────────────
-- FR-ALERT-005 같은 원인·데이터 버전의 중복 알림을 억제한다
ALTER TABLE notification.alert
    ADD CONSTRAINT uq_alert_dedup UNIQUE (business_id, dedup_key);
