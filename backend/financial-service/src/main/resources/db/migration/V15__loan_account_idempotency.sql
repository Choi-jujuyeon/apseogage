-- ─────────────────────────────────────────────────────────────
-- 부채 계정 재수집을 DB 가 막는다 (BE-006 · FR-DATA-020)
--
-- loan_account 테이블은 V1 에 있고 컬럼도 다 있다. 없는 것은 유니크 하나다 —
-- 제약이 하나도 없어서 같은 대출을 두 번 수집하면 행이 둘 생긴다.
--
-- 부채는 특히 그렇다. 행이 둘이면 debtBalance 합계가 두 배가 되고, 그 값은 BR-031 이
-- "현금과 상계하지 말라" 고 한 바로 그 숫자로 FIN-I01 에 실린다. 조회해서 없으면
-- INSERT 하는 방식을 쓰지 않는 이유도 같다 — 두 호출이 동시에 들어오면 두 조회가
-- 모두 "없음" 을 본다.
--
-- ── 축을 (data_source_id, external_loan_id) 로 잡는다 ────────
--
-- business_id 가 아닌 이유는 같은 사업장이 같은 제공자에 소스를 둘 연결할 수 있어서다.
-- external_loan_id 만으로도 안 되는데, 그 값은 제공자가 주는 것이라 제공자가 다르면
-- 같은 문자열이 올 수 있다. data_source_id 가 제공자와 연결 단위를 함께 가둔다.
--
-- financial_account 의 (data_source_id, external_account_id) 와 같은 축이다.
--
-- ── 부분 유니크인 이유 ──────────────────────────────────────
--
-- external_loan_id 는 NULL 을 허용한다. 제공자가 식별자를 주지 않는 대출이 있을 수 있고,
-- PostgreSQL 은 NULL 을 서로 다른 값으로 보므로 일반 UNIQUE 로도 그 행들이 막히지는
-- 않는다. 그래도 WHERE 를 적는 이유는 의도를 인덱스에 남기기 위해서다 —
-- "식별자가 있는 대출만 1:1 이다" 가 읽힌다. V9 가 cash_flow_event.source_record_id 에
-- 쓴 방식과 같다.
--
-- 식별자가 없는 대출은 이 인덱스가 막지 못한다. 그때는 재수집이 행을 더 만들 수 있고,
-- 현재 두 어댑터(SSAFY·Mock)는 둘 다 값을 채우므로 실제로 비는 경우는 없다.
--
-- ── 기존 행 ─────────────────────────────────────────────────
--
-- 승급이 실패할 데이터가 없다. loan_account 에 INSERT 하는 코드가 서비스 전체에 없어
-- 이 테이블은 비어 있다. 그것이 BE-018 이 debt_balance 를 NULL 로 둔 이유다.

CREATE UNIQUE INDEX loan_account_external_uq
	ON financial.loan_account (data_source_id, external_loan_id)
	WHERE external_loan_id IS NOT NULL;

COMMENT ON INDEX financial.loan_account_external_uq IS
	'같은 소스의 같은 대출은 한 행이다 (BE-006). 식별자가 있는 대출만 대상이며 재수집 멱등을 DB 가 막는다';

COMMENT ON COLUMN financial.loan_account.outstanding_balance IS
	'부채 잔액. 원 단위 정수. 마이너스통장은 한도가 아니라 사용액이다 (field-mapping 5.2). 현금과 상계하지 않는다 (BR-031)';

COMMENT ON COLUMN financial.loan_account.store_id IS
	'논리 FK -> core.STORE. 대출의 매장 귀속을 정한 문서가 없어 BE-006 이 NULL(사업자 공용)을 임의 기본값으로 둔다. DS-02 가 LOAN 연결에서 매장을 받지 않는다';

COMMENT ON COLUMN financial.loan_account.last_synced_at IS
	'이 대출 정보를 제공자에게서 조회한 시각. 늦게 도착한 옛 조회가 최신 값을 덮지 않게 하는 단조 증가 기준이다';
