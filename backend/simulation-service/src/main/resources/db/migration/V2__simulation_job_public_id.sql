-- ─────────────────────────────────────────────────────────────
-- SIMULATION_JOB 에 외부 공개용 Job 식별자를 추가한다.
--
-- 문제
--   FR-JOB-003 은 Edge 가 202 Accepted 와 함께 jobId 를 **즉시** 반환하도록 요구한다.
--   FR-JOB-004 는 그 jobId 로 상태를 조회하면 레코드 생성 전이라도 QUEUED 를 주도록 요구한다.
--   즉 Edge 가 레코드보다 먼저 ID 를 발급해야 한다.
--
--   그런데 ERD 의 simulation_job_id 는 BIGINT 다. Edge 가 이 값을 발급하려면
--   simulation 스키마의 시퀀스를 당겨야 하는데, 그건 Data Ownership 위반이다 (CLAUDE.md 6).
--
-- 왜 V1 을 고치지 않고 V2 인가
--   simulation_run.simulation_job_id 가 BIGINT FK 로 참조한다.
--   타입을 바꾸면 참조 테이블까지 연쇄된다. 추가 컬럼이 영향 범위가 훨씬 작다.
--
-- 결정
--   simulation_job_id (BIGINT)  = 내부 PK. FK 대상. ERD 그대로
--   public_job_id     (UUID)    = 외부에 노출하는 Job 식별자. Edge 가 발급
--
--   API 와 Kafka payload 는 public_job_id 만 쓴다.
--   내부 PK 를 밖에 노출하지 않는 것은 그 자체로도 바람직하다.
-- ─────────────────────────────────────────────────────────────

ALTER TABLE simulation.simulation_job
    ADD COLUMN public_job_id UUID;

-- 기존 행이 없으므로 바로 NOT NULL 로 올릴 수 있다.
-- 운영 데이터가 있었다면 backfill -> NOT NULL 순서로 나눠야 한다.
UPDATE simulation.simulation_job SET public_job_id = gen_random_uuid()
    WHERE public_job_id IS NULL;

ALTER TABLE simulation.simulation_job
    ALTER COLUMN public_job_id SET NOT NULL;

ALTER TABLE simulation.simulation_job
    ADD CONSTRAINT uq_simulation_job_public_id UNIQUE (public_job_id);

COMMENT ON COLUMN simulation.simulation_job.public_job_id IS
    'Edge 가 발급하는 외부 공개용 Job ID (FR-JOB-003). 내부 PK 는 simulation_job_id';
