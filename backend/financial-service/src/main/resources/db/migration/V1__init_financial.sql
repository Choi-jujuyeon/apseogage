-- financial 스키마 초기 DDL
-- infra/erd/convert_erd.py 가 생성한다. 직접 수정하지 말고 스크립트를 고칠 것.
--
-- 규칙
--   TIMESTAMPTZ  전 구간 Asia/Seoul (docs 3-1). TIMESTAMP 는 타임존을 버린다
--   금액          BIGINT (원 단위 정수, FR-NORM-003). FLOAT/DOUBLE 금지
--   FK            같은 스키마 안에서만. business_id 등은 값 복사

CREATE TABLE financial.financial_account (
    financial_account_id   BIGINT         NOT NULL,
    business_id            BIGINT         NOT NULL,
    data_source_id         BIGINT         NOT NULL,
    external_account_id    VARCHAR(255)   NULL,
    bank_code              VARCHAR(50)    NULL,
    bank_name              VARCHAR(100)   NULL,
    account_number_masked  VARCHAR(100)   NULL,
    account_type           VARCHAR(30)    NULL,
    current_balance        BIGINT         NOT NULL,
    is_primary             BOOLEAN        NOT NULL,
    last_synced_at         TIMESTAMPTZ    NULL,
    created_at             TIMESTAMPTZ    NOT NULL,
    updated_at             TIMESTAMPTZ    NOT NULL,
    account_alias          VARCHAR(100)   NULL,
    store_id               BIGINT         NULL,
    CONSTRAINT pk_financial_account PRIMARY KEY (financial_account_id)
);

COMMENT ON COLUMN financial.financial_account.account_number_masked IS 'NFR-006 계좌번호는 마스킹해 저장·표시';
COMMENT ON COLUMN financial.financial_account.account_type IS 'CHECKING / SAVINGS / SETTLEMENT';
COMMENT ON COLUMN financial.financial_account.account_alias IS '프로토타입 ''사업자금 입출금 및 정산 계좌'' 사용자 별칭';
COMMENT ON COLUMN financial.financial_account.store_id IS '매장 전용 계좌면 store_id, 사업자 공용 계좌면 NULL';

CREATE TABLE financial.loan_account (
    loan_account_id      BIGINT         NOT NULL,
    external_loan_id     VARCHAR(255)   NULL,
    product_name         VARCHAR(100)   NULL,
    outstanding_balance  BIGINT         NOT NULL,
    interest_rate        DECIMAL(10,6)  NULL,
    rate_type            VARCHAR(20)    NULL,
    repayment_amount     BIGINT         NULL,
    repayment_day        INT            NULL,
    next_repayment_at    TIMESTAMPTZ    NULL,
    repayment_type       VARCHAR(30)    NULL,
    remaining_months     INT            NULL,
    prepayment_fee_rate  DECIMAL(10,6)  NULL,
    maturity_at          TIMESTAMPTZ    NULL,
    last_synced_at       TIMESTAMPTZ    NULL,
    created_at           TIMESTAMPTZ    NOT NULL,
    updated_at           TIMESTAMPTZ    NOT NULL,
    business_id          BIGINT         NOT NULL,
    data_source_id       BIGINT         NOT NULL,
    store_id             BIGINT         NULL,
    CONSTRAINT pk_loan_account PRIMARY KEY (loan_account_id)
);

COMMENT ON COLUMN financial.loan_account.external_loan_id IS 'UNIQUE(data_source_id, external_loan_id)';
COMMENT ON COLUMN financial.loan_account.outstanding_balance IS 'FR-DATA-004 대출잔액';
COMMENT ON COLUMN financial.loan_account.rate_type IS 'FIXED / VARIABLE';
COMMENT ON COLUMN financial.loan_account.repayment_amount IS 'FR-DATA-004 월 원리금';
COMMENT ON COLUMN financial.loan_account.next_repayment_at IS 'FR-DATA-004 상환일';
COMMENT ON COLUMN financial.loan_account.repayment_type IS 'EQUAL_PRINCIPAL_INTEREST / EQUAL_PRINCIPAL / INTEREST_ONLY / UNKNOWN';
COMMENT ON COLUMN financial.loan_account.prepayment_fee_rate IS '기획서 §34 조기상환 - 정보 부족 시 재계산하지 않는다';
COMMENT ON COLUMN financial.loan_account.store_id IS '대출은 보통 사업자 단위이므로 NULL 허용';

CREATE TABLE financial.data_source (
    data_source_id            BIGINT         NOT NULL,
    business_id               BIGINT         NOT NULL,
    source_type               VARCHAR(50)    NOT NULL,
    connection_status         VARCHAR(20)    NOT NULL,
    collection_start_at       TIMESTAMPTZ    NULL,
    collection_end_at         TIMESTAMPTZ    NULL,
    last_success_at           TIMESTAMPTZ    NULL,
    last_error_code           VARCHAR(100)   NULL,
    last_error_message        VARCHAR(500)   NULL,
    created_at                TIMESTAMPTZ    NOT NULL,
    updated_at                TIMESTAMPTZ    NOT NULL,
    provider                  VARCHAR(50)    NULL,
    external_merchant_id      VARCHAR(255)   NULL,
    credential_ref            VARCHAR(255)   NULL,
    token_expires_at          TIMESTAMPTZ    NULL,
    is_mock                   BOOLEAN        NOT NULL,
    external_merchant_name    VARCHAR(100)   NULL,
    external_business_number  VARCHAR(20)    NULL,
    connected_at              TIMESTAMPTZ    NULL,
    disconnected_at           TIMESTAMPTZ    NULL,
    store_id                  BIGINT         NULL,
    CONSTRAINT pk_data_source PRIMARY KEY (data_source_id)
);

COMMENT ON COLUMN financial.data_source.source_type IS 'BANK_ACCOUNT / POS / CARD_SETTLEMENT / DELIVERY_SETTLEMENT / LOAN / MANUAL';
COMMENT ON COLUMN financial.data_source.connection_status IS 'CONNECTING / CONNECTED / PARTIAL / FAILED / DISCONNECTED - 요구사항 §9.1';
COMMENT ON COLUMN financial.data_source.provider IS 'TOSS_PLACE / SSAFY_FINANCE / CARD_SETTLEMENT_FILE / DELIVERY_SETTLEMENT_FILE / MOCK';
COMMENT ON COLUMN financial.data_source.external_merchant_id IS 'Toss Place merchantId. 앱이 설치된 매장에서만 해당 앱 키로 API 접근이 가능하고 설치 Webhook 이 이 값을 내려준다. 주문·결제·상품 데이터도 이 값 기준으로 내부 store_id 를 찾는다. UNIQUE(provider, external_merchant_id)';
COMMENT ON COLUMN financial.data_source.credential_ref IS '자격증명 저장소 참조 키만 보관. 토스 Access Key/Secret Key, SSAFY 금융망 API Key 원문은 저장하지 않는다 (NFR-008)';
COMMENT ON COLUMN financial.data_source.token_expires_at IS '아키텍처 ''External Access Token Cache · 만료형 Token 사용 시''';
COMMENT ON COLUMN financial.data_source.is_mock IS 'FR-DATA-015 Mock Adapter 여부';
COMMENT ON COLUMN financial.data_source.external_merchant_name IS 'Provider 가 알려준 가맹점명. 토스 Merchant API 의 name / displayName';
COMMENT ON COLUMN financial.data_source.external_business_number IS 'Provider 가 알려준 사업자번호. BUSINESS.business_registration_number(우리가 검증한 값)와 의미가 다르다. 운영 전환 시 두 값을 비교해 매칭 검증한다';
COMMENT ON COLUMN financial.data_source.connected_at IS '연결 완료 시각';
COMMENT ON COLUMN financial.data_source.disconnected_at IS 'FR-DATA-016 연결 해제 시각';
COMMENT ON COLUMN financial.data_source.store_id IS 'POS 연결은 매장 단위. 사업용 계좌 연결은 사업자 공용이면 NULL';

CREATE TABLE financial.pos_link_session (
    pos_link_session_id    BIGINT         NOT NULL,
    provider               VARCHAR(30)    NOT NULL,
    status                 VARCHAR(20)    NOT NULL,
    link_code              VARCHAR(50)    NULL,
    matched_merchant_id    VARCHAR(100)   NULL,
    installation_event_id  VARCHAR(100)   NULL,
    failure_reason         VARCHAR(500)   NULL,
    expires_at             TIMESTAMPTZ    NULL,
    completed_at           TIMESTAMPTZ    NULL,
    created_at             TIMESTAMPTZ    NOT NULL,
    updated_at             TIMESTAMPTZ    NOT NULL,
    store_id               BIGINT         NOT NULL,
    data_source_id         BIGINT         NULL,
    requested_by_user_id   BIGINT         NULL,
    CONSTRAINT pk_pos_link_session PRIMARY KEY (pos_link_session_id)
);

COMMENT ON COLUMN financial.pos_link_session.provider IS 'TOSS_PLACE';
COMMENT ON COLUMN financial.pos_link_session.status IS 'WAITING / MATCHED / COMPLETED / EXPIRED / CANCELLED';
COMMENT ON COLUMN financial.pos_link_session.link_code IS '사장님이 POS 단말에 입력하는 서비스 코드';
COMMENT ON COLUMN financial.pos_link_session.matched_merchant_id IS '설치 Webhook 으로 받은 Toss merchantId';
COMMENT ON COLUMN financial.pos_link_session.installation_event_id IS 'app.installation.created.v1 의 eventId. 멱등 처리는 PROCESSED_EVENT 담당';
COMMENT ON COLUMN financial.pos_link_session.failure_reason IS '매칭 실패·만료 사유. 예 다른 STORE 에 이미 연결된 merchantId';

CREATE TABLE financial.sync_job (
    sync_job_id       BIGINT         NOT NULL,
    business_id       BIGINT         NOT NULL,
    data_source_id    BIGINT         NOT NULL,
    job_type          VARCHAR(30)    NOT NULL,
    trigger_type      VARCHAR(30)    NOT NULL,
    status            VARCHAR(20)    NOT NULL,
    progress_percent  INT            NOT NULL,
    range_start_at    TIMESTAMPTZ    NULL,
    range_end_at      TIMESTAMPTZ    NULL,
    processed_count   BIGINT         NOT NULL,
    created_count     BIGINT         NOT NULL,
    duplicate_count   BIGINT         NOT NULL,
    failed_count      BIGINT         NOT NULL,
    request_id        VARCHAR(100)   NULL,
    idempotency_key   VARCHAR(255)   NULL,
    retry_count       INT            NOT NULL,
    max_retries       INT            NOT NULL,
    error_code        VARCHAR(100)   NULL,
    error_message     VARCHAR(500)   NULL,
    requested_at      TIMESTAMPTZ    NOT NULL,
    started_at        TIMESTAMPTZ    NULL,
    completed_at      TIMESTAMPTZ    NULL,
    created_at        TIMESTAMPTZ    NOT NULL,
    updated_at        TIMESTAMPTZ    NOT NULL,
    store_id          BIGINT         NULL,
    CONSTRAINT pk_sync_job PRIMARY KEY (sync_job_id)
);

COMMENT ON COLUMN financial.sync_job.job_type IS 'INITIAL_SYNC / INCREMENTAL_SYNC / RECONCILIATION / IMPORT - 기획서 §19 Spring Batch Job';
COMMENT ON COLUMN financial.sync_job.trigger_type IS 'USER / SYSTEM / SCHEDULE';
COMMENT ON COLUMN financial.sync_job.status IS 'QUEUED / RUNNING / SUCCEEDED / FAILED / CANCELLED - FR-JOB-002';
COMMENT ON COLUMN financial.sync_job.range_start_at IS '기획서 §17 Watermark + Overlap Window. 마지막 성공 시각보다 앞으로 당겨 조회한다';
COMMENT ON COLUMN financial.sync_job.duplicate_count IS 'NFR-003 Overlap 구간의 중복은 멱등 적재로 제거된다';
COMMENT ON COLUMN financial.sync_job.store_id IS '사업자 공용이면 NULL. 기획서 §77 매장 단위 귀속 - business_id 는 권한 경계, store_id 는 분석 단위';

CREATE TABLE financial.source_record (
    source_record_id      BIGINT         NOT NULL,
    data_source_id        BIGINT         NOT NULL,
    business_id           BIGINT         NOT NULL,
    external_record_id    VARCHAR(255)   NULL,
    source_fingerprint    VARCHAR(255)   NULL,
    record_type           VARCHAR(50)    NOT NULL,
    occurred_at           TIMESTAMPTZ    NULL,
    received_at           TIMESTAMPTZ    NOT NULL,
    payload_location      VARCHAR(500)   NULL,
    payload_hash          VARCHAR(255)   NULL,
    record_status         VARCHAR(30)    NOT NULL,
    created_at            TIMESTAMPTZ    NOT NULL,
    updated_at            TIMESTAMPTZ    NOT NULL,
    financial_account_id  BIGINT         NULL,
    import_file_id        BIGINT         NULL,
    store_id              BIGINT         NULL,
    CONSTRAINT pk_source_record PRIMARY KEY (source_record_id)
);

COMMENT ON COLUMN financial.source_record.source_fingerprint IS '기획서 §20 외부 API 가 안정적인 거래 ID 를 주지 않을 때의 보조 멱등키 Hash';
COMMENT ON COLUMN financial.source_record.record_type IS 'BANK_TRANSACTION / POS_SALE / CARD_SETTLEMENT / DELIVERY_SETTLEMENT / LOAN / USER_INPUT';
COMMENT ON COLUMN financial.source_record.record_status IS 'RECEIVED / NORMALIZED / DUPLICATE / UPDATED / CANCELED / REVERSED / AMOUNT_MISMATCH / FAILED - 기획서 §18 Reconciliation 판정. 임의 삭제하지 않고 보정 이력을 보존한다';
COMMENT ON COLUMN financial.source_record.store_id IS '원본이 특정 매장으로 확정되지 않을 수 있어 NULL 허용';

CREATE TABLE financial.cash_flow_event (
    cash_flow_event_id            BIGINT         NOT NULL,
    business_id                   BIGINT         NOT NULL,
    source_record_id              BIGINT         NULL,
    event_type                    VARCHAR(50)    NOT NULL,
    direction                     VARCHAR(10)    NOT NULL,
    amount                        BIGINT         NOT NULL,
    flow_status                   VARCHAR(20)    NOT NULL,
    occurred_at                   TIMESTAMPTZ    NULL,
    expected_at                   TIMESTAMPTZ    NULL,
    category                      VARCHAR(50)    NULL,
    description                   VARCHAR(255)   NULL,
    source_type                   VARCHAR(50)    NOT NULL,
    affects_cash_balance          BOOLEAN        NOT NULL,
    is_excluded                   BOOLEAN        NOT NULL,
    created_at                    TIMESTAMPTZ    NOT NULL,
    updated_at                    TIMESTAMPTZ    NOT NULL,
    counterparty_name             VARCHAR(255)   NULL,
    counterparty_name_normalized  VARCHAR(255)   NULL,
    classification_source         VARCHAR(20)    NOT NULL,
    classification_confidence     DECIMAL(5,4)   NULL,
    user_confirmed                BOOLEAN        NOT NULL,
    recurrence_rule               JSONB          NULL,
    event_metadata                JSONB          NULL,
    review_status                 VARCHAR(20)    NOT NULL,
    store_id                      BIGINT         NULL,
    CONSTRAINT pk_cash_flow_event PRIMARY KEY (cash_flow_event_id)
);

COMMENT ON COLUMN financial.cash_flow_event.event_type IS 'BANK_TRANSACTION / POS_SALE / SETTLEMENT / PAYROLL / RENT / UTILITY / MATERIAL / LOAN_REPAYMENT / TAX / EQUIPMENT / INTERNAL_TRANSFER / OWNER_INJECTION / OWNER_WITHDRAWAL / USER_PLANNED';
COMMENT ON COLUMN financial.cash_flow_event.direction IS 'IN / OUT';
COMMENT ON COLUMN financial.cash_flow_event.amount IS 'NFR/FR-NORM-003 원 단위 정수';
COMMENT ON COLUMN financial.cash_flow_event.flow_status IS 'OBSERVED / EXPECTED / PLANNED / SCENARIO - FR-NORM-002. 화면·API·DB 가 같은 값을 쓴다';
COMMENT ON COLUMN financial.cash_flow_event.category IS '기획서 §21 MVP 대분류: SALES / MATERIAL_COST / PAYROLL / FIXED_OPEX / VARIABLE_OPEX / FACILITY / FINANCE_COST / TAX_ETC / INTERNAL_TRANSFER / OWNER_INJECTION / OWNER_WITHDRAWAL / UNKNOWN';
COMMENT ON COLUMN financial.cash_flow_event.source_type IS 'BANK / POS / SETTLEMENT_FILE / LOAN / USER / SCENARIO';
COMMENT ON COLUMN financial.cash_flow_event.affects_cash_balance IS 'BR-001 POS 매출은 매출 발생 정보이며 계좌 현금 유입이 아니다. BR-003 실제 입금이 잔액 기준';
COMMENT ON COLUMN financial.cash_flow_event.is_excluded IS 'FR-DATA-013 개인·분석 제외 거래. 감사 이력은 AUDIT_LOG 에 남는다';
COMMENT ON COLUMN financial.cash_flow_event.counterparty_name IS '상대방 원본 표기';
COMMENT ON COLUMN financial.cash_flow_event.counterparty_name_normalized IS 'CLASSIFICATION_RULE.merchant_name_normalized 와 매칭되는 정규화 상대방';
COMMENT ON COLUMN financial.cash_flow_event.classification_source IS 'USER / RULE / AI / UNCLASSIFIED - BR-004 사용자 확정 우선';
COMMENT ON COLUMN financial.cash_flow_event.classification_confidence IS 'AI 분류 신뢰도';
COMMENT ON COLUMN financial.cash_flow_event.user_confirmed IS 'FR-NORM-008 사용자 확정 여부';
COMMENT ON COLUMN financial.cash_flow_event.recurrence_rule IS 'FR-DATA-012 사용자 등록 예정 수입/지출의 반복 규칙';
COMMENT ON COLUMN financial.cash_flow_event.event_metadata IS 'FR-DATA-006 POS 결제수단/취소/환불/주문수 등 원본 부가정보';
COMMENT ON COLUMN financial.cash_flow_event.review_status IS 'NONE / NEEDS_REVIEW / REVIEWED - 기획서 §71 reviewStatus. FR-NORM-009 미분류 보존';
COMMENT ON COLUMN financial.cash_flow_event.store_id IS '매장 귀속 현금흐름은 store_id. 대출 원리금·세금처럼 사업자 공용 항목은 NULL';

CREATE TABLE financial.classification_rule (
    classification_rule_id    BIGINT         NOT NULL,
    business_id               BIGINT         NOT NULL,
    created_by_user_id        BIGINT         NOT NULL,
    rule_type                 VARCHAR(30)    NOT NULL,
    merchant_name_normalized  VARCHAR(255)   NULL,
    direction                 VARCHAR(10)    NULL,
    category                  VARCHAR(50)    NOT NULL,
    rule_status               VARCHAR(20)    NOT NULL,
    created_at                TIMESTAMPTZ    NOT NULL,
    updated_at                TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_classification_rule PRIMARY KEY (classification_rule_id)
);

COMMENT ON COLUMN financial.classification_rule.rule_type IS 'MERCHANT / DESCRIPTION / AMOUNT_RANGE';
COMMENT ON COLUMN financial.classification_rule.rule_status IS 'ACTIVE / REVERTED / ARCHIVED - FR-NORM-010 되돌리기. 변경 이력은 AUDIT_LOG';

CREATE TABLE financial.recurring_pattern (
    recurring_pattern_id      BIGINT         NOT NULL,
    business_id               BIGINT         NOT NULL,
    category                  VARCHAR(50)    NULL,
    direction                 VARCHAR(10)    NOT NULL,
    frequency                 VARCHAR(20)    NOT NULL,
    interval_value            INT            NOT NULL,
    average_amount            BIGINT         NOT NULL,
    expected_day              INT            NULL,
    merchant_name_normalized  VARCHAR(255)   NULL,
    pattern_status            VARCHAR(20)    NOT NULL,
    confidence                DECIMAL(5,4)   NULL,
    created_at                TIMESTAMPTZ    NOT NULL,
    updated_at                TIMESTAMPTZ    NOT NULL,
    store_id                  BIGINT         NULL,
    CONSTRAINT pk_recurring_pattern PRIMARY KEY (recurring_pattern_id)
);

COMMENT ON COLUMN financial.recurring_pattern.direction IS 'IN / OUT';
COMMENT ON COLUMN financial.recurring_pattern.frequency IS 'DAILY / WEEKLY / MONTHLY / BUSINESS_DAY';
COMMENT ON COLUMN financial.recurring_pattern.pattern_status IS 'DETECTED / CONFIRMED / MODIFIED / EXCLUDED - 요구사항 §9.1. FR-NORM-006 사용자 확인·수정·제외';
COMMENT ON COLUMN financial.recurring_pattern.store_id IS '매장별 반복 패턴. 사업자 공용 고정비는 NULL';

CREATE TABLE financial.recurring_pattern_event (
    recurring_pattern_event_id  BIGINT         NOT NULL,
    cash_flow_event_id          BIGINT         NOT NULL,
    recurring_pattern_id        BIGINT         NOT NULL,
    created_at                  TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_recurring_pattern_event PRIMARY KEY (recurring_pattern_event_id)
);


CREATE TABLE financial.pos_daily_sales (
    pos_daily_sales_id  BIGINT         NOT NULL,
    sales_date          DATE           NOT NULL,
    day_of_week         VARCHAR(10)    NOT NULL,
    is_business_day     BOOLEAN        NOT NULL,
    payment_method      VARCHAR(30)    NOT NULL,
    gross_sales_amount  BIGINT         NOT NULL,
    cancel_amount       BIGINT         NOT NULL,
    refund_amount       BIGINT         NOT NULL,
    net_sales_amount    BIGINT         NOT NULL,
    order_count         INT            NOT NULL,
    created_at          TIMESTAMPTZ    NOT NULL,
    updated_at          TIMESTAMPTZ    NOT NULL,
    business_id         BIGINT         NOT NULL,
    data_source_id      BIGINT         NOT NULL,
    source_record_id    BIGINT         NULL,
    store_id            BIGINT         NOT NULL,
    CONSTRAINT pk_pos_daily_sales PRIMARY KEY (pos_daily_sales_id)
);

COMMENT ON COLUMN financial.pos_daily_sales.sales_date IS 'UNIQUE(business_id, sales_date, payment_method)';
COMMENT ON COLUMN financial.pos_daily_sales.day_of_week IS '기획서 §31 Baseline - 최근 4~8주 동일 요일 매출 조회용';
COMMENT ON COLUMN financial.pos_daily_sales.is_business_day IS '휴무일/비정상 영업일 제외 (기획서 §24)';
COMMENT ON COLUMN financial.pos_daily_sales.payment_method IS 'CARD / CASH / EASY_PAY / DELIVERY';
COMMENT ON COLUMN financial.pos_daily_sales.cancel_amount IS 'FR-DATA-006 취소';
COMMENT ON COLUMN financial.pos_daily_sales.refund_amount IS 'FR-DATA-006 환불';
COMMENT ON COLUMN financial.pos_daily_sales.order_count IS 'FR-DATA-006 주문 수';
COMMENT ON COLUMN financial.pos_daily_sales.store_id IS '매장별 매출. UNIQUE(store_id, sales_date, payment_method)';

CREATE TABLE financial.settlement_expectation (
    settlement_expectation_id  BIGINT         NOT NULL,
    business_id                BIGINT         NOT NULL,
    source_record_id           BIGINT         NULL,
    cash_flow_event_id         BIGINT         NOT NULL,
    payment_channel            VARCHAR(50)    NOT NULL,
    sales_date                 DATE           NULL,
    sales_period_start         DATE           NULL,
    sales_period_end           DATE           NULL,
    gross_amount               BIGINT         NOT NULL,
    deduction_amount           BIGINT         NOT NULL,
    expected_net_amount        BIGINT         NOT NULL,
    expected_settlement_at     TIMESTAMPTZ    NOT NULL,
    settlement_status          VARCHAR(30)    NOT NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    updated_at                 TIMESTAMPTZ    NOT NULL,
    store_id                   BIGINT         NULL,
    CONSTRAINT pk_settlement_expectation PRIMARY KEY (settlement_expectation_id)
);

COMMENT ON COLUMN financial.settlement_expectation.payment_channel IS 'CARD / DELIVERY / EASY_PAY';
COMMENT ON COLUMN financial.settlement_expectation.settlement_status IS 'PENDING / MATCHED / PARTIAL / UNMATCHED / DELAYED / AMOUNT_MISMATCH - 기획서 §15';
COMMENT ON COLUMN financial.settlement_expectation.store_id IS '정산은 매장·채널 단위';

CREATE TABLE financial.settlement_match (
    settlement_match_id        BIGINT         NOT NULL,
    settlement_expectation_id  BIGINT         NOT NULL,
    actual_cash_flow_event_id  BIGINT         NOT NULL,
    matched_amount             BIGINT         NOT NULL,
    confidence                 DECIMAL(5,4)   NULL,
    match_method               VARCHAR(20)    NOT NULL,
    match_status               VARCHAR(20)    NOT NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    updated_at                 TIMESTAMPTZ    NOT NULL,
    business_id                BIGINT         NOT NULL,
    CONSTRAINT pk_settlement_match PRIMARY KEY (settlement_match_id)
);

COMMENT ON COLUMN financial.settlement_match.match_method IS 'AUTO / MANUAL - FR-REC-008 사용자 수동 연결';
COMMENT ON COLUMN financial.settlement_match.match_status IS 'MATCHED / PARTIAL / UNMATCHED / DELAYED / AMOUNT_MISMATCH - FR-REC-005 자동 일치 처리 금지';

CREATE TABLE financial.import_file (
    import_file_id       BIGINT         NOT NULL,
    file_type            VARCHAR(50)    NOT NULL,
    original_file_name   VARCHAR(255)   NOT NULL,
    storage_location     VARCHAR(500)   NOT NULL,
    file_hash            VARCHAR(255)   NOT NULL,
    total_row_count      INT            NOT NULL,
    valid_row_count      INT            NOT NULL,
    invalid_row_count    INT            NOT NULL,
    validation_errors    JSONB          NULL,
    status               VARCHAR(30)    NOT NULL,
    uploaded_at          TIMESTAMPTZ    NOT NULL,
    completed_at         TIMESTAMPTZ    NULL,
    created_at           TIMESTAMPTZ    NOT NULL,
    updated_at           TIMESTAMPTZ    NOT NULL,
    business_id          BIGINT         NOT NULL,
    data_source_id       BIGINT         NOT NULL,
    sync_job_id          BIGINT         NULL,
    uploaded_by_user_id  BIGINT         NULL,
    store_id             BIGINT         NULL,
    CONSTRAINT pk_import_file PRIMARY KEY (import_file_id)
);

COMMENT ON COLUMN financial.import_file.file_type IS 'CARD_SETTLEMENT / DELIVERY_SETTLEMENT / POS_SALES';
COMMENT ON COLUMN financial.import_file.storage_location IS 'S3 Private Import Bucket key';
COMMENT ON COLUMN financial.import_file.file_hash IS 'UNIQUE(business_id, data_source_id, file_hash) - FR-DATA-011 동일 파일 재업로드 차단';
COMMENT ON COLUMN financial.import_file.valid_row_count IS 'FR-DATA-010 정상 행 수';
COMMENT ON COLUMN financial.import_file.invalid_row_count IS 'FR-DATA-010 오류 행 수';
COMMENT ON COLUMN financial.import_file.validation_errors IS 'FR-DATA-010 오류 행과 오류 이유';
COMMENT ON COLUMN financial.import_file.status IS 'QUEUED / VALIDATING / VALIDATED / IMPORTING / SUCCEEDED / FAILED / REJECTED_DUPLICATE';
COMMENT ON COLUMN financial.import_file.store_id IS '사업자 공용이면 NULL. 기획서 §77 매장 단위 귀속 - business_id 는 권한 경계, store_id 는 분석 단위';

CREATE TABLE financial.financial_twin (
    financial_twin_id  BIGINT         NOT NULL,
    business_id        BIGINT         NOT NULL,
    created_at         TIMESTAMPTZ    NOT NULL,
    updated_at         TIMESTAMPTZ    NOT NULL,
    store_id           BIGINT         NOT NULL,
    CONSTRAINT pk_financial_twin PRIMARY KEY (financial_twin_id)
);

COMMENT ON COLUMN financial.financial_twin.store_id IS '기획서 §77 Store 1:1 Financial Twin. UNIQUE(store_id)';

CREATE TABLE financial.financial_twin_version (
    twin_version_id                   BIGINT         NOT NULL,
    financial_twin_id                 BIGINT         NOT NULL,
    version_no                        BIGINT         NOT NULL,
    as_of_at                          TIMESTAMPTZ    NOT NULL,
    data_start_at                     TIMESTAMPTZ    NULL,
    data_end_at                       TIMESTAMPTZ    NULL,
    current_cash_balance              BIGINT         NOT NULL,
    confidence_level                  VARCHAR(20)    NULL,
    data_coverage_days                INT            NULL,
    generation_reason                 VARCHAR(30)    NOT NULL,
    source_synced_at                  TIMESTAMPTZ    NULL,
    snapshot_hash                     VARCHAR(255)   NULL,
    created_at                        TIMESTAMPTZ    NOT NULL,
    unclassified_transaction_count    INT            NOT NULL,
    unmatched_settlement_count        INT            NOT NULL,
    material_change_triggers          JSONB          NULL,
    material_change_detector_version  VARCHAR(20)    NULL,
    CONSTRAINT pk_financial_twin_version PRIMARY KEY (twin_version_id)
);

COMMENT ON COLUMN financial.financial_twin_version.confidence_level IS 'HIGH / MEDIUM / LOW - FR-TWIN-008 3개월 미만 자료에서 확정 표현 금지';
COMMENT ON COLUMN financial.financial_twin_version.generation_reason IS 'INITIAL_SYNC / INCREMENTAL_SYNC / RECONCILIATION / USER_CORRECTION / ASSUMPTION_CHANGE - 기획서 §17 Twin Version 은 Sync Cycle 단위로 만든다';
COMMENT ON COLUMN financial.financial_twin_version.unclassified_transaction_count IS '기획서 §61③';
COMMENT ON COLUMN financial.financial_twin_version.unmatched_settlement_count IS '기획서 §61③';
COMMENT ON COLUMN financial.financial_twin_version.material_change_triggers IS '기획서 §72 판정 근거. balanceImpactRate / monthlyOutflowImpactRate / strong·weak trigger 목록. ''AI가 판단하지 않고 설명 가능한 Rule로 판정''';
COMMENT ON COLUMN financial.financial_twin_version.material_change_detector_version IS '기획서 §72 Rule 은 초기값이며 조정된다 - 판정 재현용';

CREATE TABLE financial.financial_twin_cash_flow (
    twin_cash_flow_id          BIGINT         NOT NULL,
    twin_version_id            BIGINT         NOT NULL,
    source_cash_flow_event_id  BIGINT         NOT NULL,
    event_type                 VARCHAR(50)    NOT NULL,
    direction                  VARCHAR(10)    NOT NULL,
    amount                     BIGINT         NOT NULL,
    flow_status                VARCHAR(20)    NOT NULL,
    category                   VARCHAR(50)    NULL,
    occurred_at                TIMESTAMPTZ    NULL,
    expected_at                TIMESTAMPTZ    NULL,
    affects_cash_balance       BOOLEAN        NOT NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_financial_twin_cash_flow PRIMARY KEY (twin_cash_flow_id)
);


CREATE TABLE financial.financial_twin_pattern (
    twin_pattern_id              BIGINT         NOT NULL,
    twin_version_id              BIGINT         NOT NULL,
    source_recurring_pattern_id  BIGINT         NOT NULL,
    category                     VARCHAR(50)    NULL,
    direction                    VARCHAR(10)    NOT NULL,
    frequency                    VARCHAR(20)    NOT NULL,
    interval_value               INT            NOT NULL,
    average_amount               BIGINT         NOT NULL,
    expected_day                 INT            NULL,
    merchant_name_normalized     VARCHAR(255)   NULL,
    pattern_status               VARCHAR(20)    NOT NULL,
    created_at                   TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_financial_twin_pattern PRIMARY KEY (twin_pattern_id)
);


CREATE TABLE financial.financial_twin_assumption (
    twin_assumption_id  BIGINT         NOT NULL,
    twin_version_id     BIGINT         NOT NULL,
    assumption_type     VARCHAR(50)    NOT NULL,
    value_type          VARCHAR(20)    NOT NULL,
    amount_value        BIGINT         NULL,
    rate_value          DECIMAL(10,6)  NULL,
    text_value          VARCHAR(255)   NULL,
    effective_from      TIMESTAMPTZ    NULL,
    effective_to        TIMESTAMPTZ    NULL,
    assumption_source   VARCHAR(30)    NOT NULL,
    created_at          TIMESTAMPTZ    NOT NULL,
    created_by_user_id  BIGINT         NULL,
    CONSTRAINT pk_financial_twin_assumption PRIMARY KEY (twin_assumption_id)
);

COMMENT ON COLUMN financial.financial_twin_assumption.assumption_type IS 'SALES_GROWTH / MATERIAL_COST_RATE / SETTLEMENT_LAG / SEASONALITY / MIN_RESERVE / STRESS';
COMMENT ON COLUMN financial.financial_twin_assumption.value_type IS 'AMOUNT / RATE / TEXT';
COMMENT ON COLUMN financial.financial_twin_assumption.assumption_source IS 'SYSTEM_DEFAULT / USER_APPROVED / USER_INPUT - BR-009 불확실한 매출 효과는 사용자 입력·승인 가정';

CREATE TABLE financial.anomaly_detection (
    anomaly_detection_id         BIGINT         NOT NULL,
    alert_type                   VARCHAR(50)    NOT NULL,
    severity                     VARCHAR(20)    NOT NULL,
    detector_version             VARCHAR(20)    NOT NULL,
    baseline_value               BIGINT         NULL,
    current_value                BIGINT         NULL,
    change_rate                  DECIMAL(10,6)  NULL,
    threshold_applied            DECIMAL(10,6)  NULL,
    sample_count                 INT            NULL,
    baseline_window              VARCHAR(30)    NULL,
    evidence                     JSONB          NULL,
    detected_at                  TIMESTAMPTZ    NOT NULL,
    created_at                   TIMESTAMPTZ    NOT NULL,
    business_id                  BIGINT         NOT NULL,
    anomaly_detection_policy_id  BIGINT         NULL,
    twin_version_id              BIGINT         NULL,
    store_id                     BIGINT         NULL,
    CONSTRAINT pk_anomaly_detection PRIMARY KEY (anomaly_detection_id)
);

COMMENT ON COLUMN financial.anomaly_detection.severity IS 'INFO / WARNING / CRITICAL';
COMMENT ON COLUMN financial.anomaly_detection.detector_version IS '재현성. 프로토타입 ''같은 조건이면 언제든 같은 결과가 나와요''';
COMMENT ON COLUMN financial.anomaly_detection.baseline_value IS '프로토타입 ''기준 평균 145만원''';
COMMENT ON COLUMN financial.anomaly_detection.current_value IS '프로토타입 ''이번 월요일 112만원''';
COMMENT ON COLUMN financial.anomaly_detection.change_rate IS '프로토타입 ''변화율 -22.8%''';
COMMENT ON COLUMN financial.anomaly_detection.threshold_applied IS '판정에 사용한 임계값';
COMMENT ON COLUMN financial.anomaly_detection.sample_count IS '프로토타입 ''최소 표본 3회''';
COMMENT ON COLUMN financial.anomaly_detection.baseline_window IS '프로토타입 ''기준 구간 최근 4주 동일 요일''';
COMMENT ON COLUMN financial.anomaly_detection.evidence IS '근거 거래 목록 / 제외된 영업일 등';
COMMENT ON COLUMN financial.anomaly_detection.store_id IS '기획서 §77 Store - Anomaly / Notification';

CREATE TABLE financial.anomaly_detection_policy (
    anomaly_detection_policy_id  BIGINT         NOT NULL,
    alert_type                   VARCHAR(50)    NOT NULL,
    detector_version             VARCHAR(20)    NOT NULL,
    baseline_window              VARCHAR(30)    NULL,
    minimum_samples              INT            NOT NULL,
    warning_threshold            DECIMAL(10,6)  NULL,
    high_threshold               DECIMAL(10,6)  NULL,
    threshold_unit               VARCHAR(20)    NOT NULL,
    exception_rule               JSONB          NULL,
    cooldown_hours               INT            NOT NULL,
    is_user_edited               BOOLEAN        NOT NULL,
    is_enabled                   BOOLEAN        NOT NULL,
    created_at                   TIMESTAMPTZ    NOT NULL,
    updated_at                   TIMESTAMPTZ    NOT NULL,
    business_id                  BIGINT         NOT NULL,
    store_id                     BIGINT         NULL,
    CONSTRAINT pk_anomaly_detection_policy PRIMARY KEY (anomaly_detection_policy_id)
);

COMMENT ON COLUMN financial.anomaly_detection_policy.alert_type IS 'SALES_DROP / MATERIAL_COST_RATIO_SPIKE / SETTLEMENT_AMOUNT_MISMATCH / SETTLEMENT_DELAY / RECURRING_COST_CHANGED / SCENARIO_SAFETY_MARGIN_DROPPED / SCENARIO_NEW_CASH_GAP';
COMMENT ON COLUMN financial.anomaly_detection_policy.detector_version IS '기획서 §24 detectorVersion';
COMMENT ON COLUMN financial.anomaly_detection_policy.baseline_window IS '기획서 §24 baselineWindow. 예 RECENT_4W_SAME_WEEKDAY';
COMMENT ON COLUMN financial.anomaly_detection_policy.minimum_samples IS '기획서 §24 minimumSamples';
COMMENT ON COLUMN financial.anomaly_detection_policy.warning_threshold IS '기획서 §24 warningThreshold';
COMMENT ON COLUMN financial.anomaly_detection_policy.high_threshold IS '기획서 §24 highThreshold';
COMMENT ON COLUMN financial.anomaly_detection_policy.threshold_unit IS 'PERCENT / PERCENT_POINT / DAY / AMOUNT - 지표마다 단위가 다르다';
COMMENT ON COLUMN financial.anomaly_detection_policy.exception_rule IS '기획서 §24 exceptionRule. 예 휴무일·공휴일·비정상 영업일 제외';
COMMENT ON COLUMN financial.anomaly_detection_policy.cooldown_hours IS '기획서 §51 같은 이상 반복 시 Cooldown';
COMMENT ON COLUMN financial.anomaly_detection_policy.is_user_edited IS 'FR-ALERT-008 사용자 편집 여부';
COMMENT ON COLUMN financial.anomaly_detection_policy.store_id IS 'NULL 이면 사업자 기본 정책, store_id 가 있으면 매장별 오버라이드';

-- ─────────────────────────────────────────────────────────
-- OUTBOX_EVENT — Financial 전용
--
-- 원본 ERD 는 producer_service 컬럼을 둔 공유 테이블이었다.
-- 그러면 Scenario 가 financial 스키마에 INSERT 해야 해서 Data Ownership 위반이고,
-- Transactional Outbox 는 업무 데이터 변경과 같은 트랜잭션에서 써야 하므로
-- 스키마가 다르면 성립하지 않는다. 스키마별로 분리한다.
-- ─────────────────────────────────────────────────────────
CREATE TABLE financial.outbox_event (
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
    CONSTRAINT pk_financial_outbox_event PRIMARY KEY (event_id),
    CONSTRAINT ck_financial_outbox_status
        CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED'))
);

CREATE INDEX ix_financial_outbox_pending
    ON financial.outbox_event (status, occurred_at)
    WHERE status = 'PENDING';

-- ─────────────────────────────────────────────────────────
-- FK — 같은 스키마 안에서만 건다.
-- 스키마를 넘는 참조(business_id, twin_version_id 등)는 값 복사로 둔다.
-- ─────────────────────────────────────────────────────────
ALTER TABLE financial.financial_account
    ADD CONSTRAINT fk_financial_account_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.loan_account
    ADD CONSTRAINT fk_loan_account_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.pos_link_session
    ADD CONSTRAINT fk_pos_link_session_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.sync_job
    ADD CONSTRAINT fk_sync_job_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.source_record
    ADD CONSTRAINT fk_source_record_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.source_record
    ADD CONSTRAINT fk_source_record_financial_account FOREIGN KEY (financial_account_id)
    REFERENCES financial.financial_account (financial_account_id);
ALTER TABLE financial.source_record
    ADD CONSTRAINT fk_source_record_import_file FOREIGN KEY (import_file_id)
    REFERENCES financial.import_file (import_file_id);
ALTER TABLE financial.cash_flow_event
    ADD CONSTRAINT fk_cash_flow_event_source_record FOREIGN KEY (source_record_id)
    REFERENCES financial.source_record (source_record_id);
ALTER TABLE financial.recurring_pattern_event
    ADD CONSTRAINT fk_recurring_pattern_event_cash_flow_event FOREIGN KEY (cash_flow_event_id)
    REFERENCES financial.cash_flow_event (cash_flow_event_id);
ALTER TABLE financial.recurring_pattern_event
    ADD CONSTRAINT fk_recurring_pattern_event_recurring_pattern FOREIGN KEY (recurring_pattern_id)
    REFERENCES financial.recurring_pattern (recurring_pattern_id);
ALTER TABLE financial.pos_daily_sales
    ADD CONSTRAINT fk_pos_daily_sales_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.pos_daily_sales
    ADD CONSTRAINT fk_pos_daily_sales_source_record FOREIGN KEY (source_record_id)
    REFERENCES financial.source_record (source_record_id);
ALTER TABLE financial.settlement_expectation
    ADD CONSTRAINT fk_settlement_expectation_source_record FOREIGN KEY (source_record_id)
    REFERENCES financial.source_record (source_record_id);
ALTER TABLE financial.settlement_expectation
    ADD CONSTRAINT fk_settlement_expectation_cash_flow_event FOREIGN KEY (cash_flow_event_id)
    REFERENCES financial.cash_flow_event (cash_flow_event_id);
ALTER TABLE financial.settlement_match
    ADD CONSTRAINT fk_settlement_match_settlement_expectation FOREIGN KEY (settlement_expectation_id)
    REFERENCES financial.settlement_expectation (settlement_expectation_id);
ALTER TABLE financial.settlement_match
    ADD CONSTRAINT fk_settlement_match_actual_cash_flow_event FOREIGN KEY (actual_cash_flow_event_id)
    REFERENCES financial.cash_flow_event (cash_flow_event_id);
ALTER TABLE financial.import_file
    ADD CONSTRAINT fk_import_file_data_source FOREIGN KEY (data_source_id)
    REFERENCES financial.data_source (data_source_id);
ALTER TABLE financial.import_file
    ADD CONSTRAINT fk_import_file_sync_job FOREIGN KEY (sync_job_id)
    REFERENCES financial.sync_job (sync_job_id);
ALTER TABLE financial.financial_twin_version
    ADD CONSTRAINT fk_financial_twin_version_financial_twin FOREIGN KEY (financial_twin_id)
    REFERENCES financial.financial_twin (financial_twin_id);
ALTER TABLE financial.financial_twin_cash_flow
    ADD CONSTRAINT fk_financial_twin_cash_flow_twin_version FOREIGN KEY (twin_version_id)
    REFERENCES financial.financial_twin_version (twin_version_id);
ALTER TABLE financial.financial_twin_cash_flow
    ADD CONSTRAINT fk_financial_twin_cash_flow_source_cash_flow_event FOREIGN KEY (source_cash_flow_event_id)
    REFERENCES financial.cash_flow_event (cash_flow_event_id);
ALTER TABLE financial.financial_twin_pattern
    ADD CONSTRAINT fk_financial_twin_pattern_twin_version FOREIGN KEY (twin_version_id)
    REFERENCES financial.financial_twin_version (twin_version_id);
ALTER TABLE financial.financial_twin_pattern
    ADD CONSTRAINT fk_financial_twin_pattern_source_recurring_pattern FOREIGN KEY (source_recurring_pattern_id)
    REFERENCES financial.recurring_pattern (recurring_pattern_id);
ALTER TABLE financial.financial_twin_assumption
    ADD CONSTRAINT fk_financial_twin_assumption_twin_version FOREIGN KEY (twin_version_id)
    REFERENCES financial.financial_twin_version (twin_version_id);
ALTER TABLE financial.anomaly_detection
    ADD CONSTRAINT fk_anomaly_detection_anomaly_detection_policy FOREIGN KEY (anomaly_detection_policy_id)
    REFERENCES financial.anomaly_detection_policy (anomaly_detection_policy_id);
ALTER TABLE financial.anomaly_detection
    ADD CONSTRAINT fk_anomaly_detection_twin_version FOREIGN KEY (twin_version_id)
    REFERENCES financial.financial_twin_version (twin_version_id);

-- ─────────────────────────────────────────────────────────
-- 멱등성 UNIQUE (NFR-003)
-- 애플리케이션 코드만으로는 동시 요청에서 샌다. DB 가 최종 방어선이다.
-- ─────────────────────────────────────────────────────────
-- 기획서 §77 Store 1:1 Financial Twin. 한 매장에 Twin 은 하나다
ALTER TABLE financial.financial_twin
    ADD CONSTRAINT uq_financial_twin_store UNIQUE (store_id);
-- 매장·일자·결제수단당 매출 1행. 같은 날 두 번 수집해도 중복되지 않는다
ALTER TABLE financial.pos_daily_sales
    ADD CONSTRAINT uq_pos_daily_sales_store UNIQUE (store_id, sales_date, payment_method);
-- 같은 Toss merchantId 가 두 STORE 에 연결되지 않는다
ALTER TABLE financial.data_source
    ADD CONSTRAINT uq_data_source_merchant UNIQUE (provider, external_merchant_id);
-- NFR-003 같은 소스의 같은 원본 거래는 한 번만 저장한다
ALTER TABLE financial.source_record
    ADD CONSTRAINT uq_source_record_external UNIQUE (data_source_id, external_record_id);
-- FR-DATA-011 동일 파일을 두 번 업로드해도 건수·합계가 늘지 않는다
ALTER TABLE financial.import_file
    ADD CONSTRAINT uq_import_file_hash UNIQUE (business_id, file_hash);
-- FR-JOB-006 동일 idempotency key 는 중복 실행하지 않는다
ALTER TABLE financial.sync_job
    ADD CONSTRAINT uq_sync_job_idempotency UNIQUE (idempotency_key);
-- 같은 연결에서 같은 계좌가 중복 생성되지 않는다
ALTER TABLE financial.financial_account
    ADD CONSTRAINT uq_financial_account_external UNIQUE (data_source_id, external_account_id);
-- 같은 연결에서 같은 대출이 중복 생성되지 않는다
ALTER TABLE financial.loan_account
    ADD CONSTRAINT uq_loan_account_external UNIQUE (data_source_id, external_loan_id);
