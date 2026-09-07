# ERD 변경 가이드 v1.5

갱신일: 2026-09-07. 상태: REVIEW. [docs/ERD.sql](ERD.sql)은 사용자 첨부본을 기준으로 PostgreSQL 문법과 현재 계약 차이를 보완한 검토용 DDL이다. 기존의 SCENARIO_ACTION 기반 변경 제안은 [이전 가이드 원문](reviews/input/ERD_CHANGE_GUIDE_v1.5-before-2026-09-07.txt)으로 보존했다.

## 현재 반영 상태

| 영역 | 검토 DDL의 구조 | 적용 전 확인 |
| --- | --- | --- |
| 카드 | SCENARIO_CARD → EFFECT / EXECUTION_MONTH / ALLOWED_MONTH | API effectId·월 집합·반복·결제 조합을 [효과 계약](api-spec/card-effect.md)과 매핑 |
| 계획·결과 | SCENARIO_VERSION, SCENARIO_EVALUATION, SIMULATION_RESULT | 불변 버전과 저장 당시 결과·최신 평가 분리 |
| 계좌 인증 | 연결 전 NULL data_source_id, 사용자·계좌 HMAC·만료·used_at | DS-02/04에서 소유·만료 확인 후 조건부 일회 소비 |
| POS | 신규/재연결 모드·Adapter·대상 연결·확인 Snapshot 버전 | POS-08의 재검증·확정·연결을 같은 트랜잭션으로 처리 |
| AI 대화 | CONVERSATION → MESSAGE → ANSWER_SOURCE, ANSWER_JOB | 빈 대화·복수 메시지·동의·만료·재시도 복원 |
| Job | 범위별 멱등키+요청 해시, 재평가 ScenarioVersion·Twin·Engine 키 | [Event Contract](event-contract.md)의 durable 접수 및 원자 Outbox |
| 물리 제약 | 같은 스키마 FK, Unique/부분 Unique Index, CHECK | 다른 서비스 ID는 논리 참조와 권한 검사 |

## 적용 순서

1. [ERD 수정 결과](reviews/ERD_REMEDIATION_2026-09-07.md)와 [스키마 소유 배분](schema-ownership.md)을 검토한다.
2. 관련 API 소비자와 필드·Enum·원자성 계약을 합의해 READY로 전환한다.
3. 실제 PostgreSQL 17.11 빈 DB에서 DDL을 재검증하고 기존 DB와 차이를 분석해 별도 Migration 및 데이터 변환·롤백 계획을 작성한다. 현재 파일을 기존 DB에 직접 실행하지 않는다.
4. Backend Entity·접수·Consumer·조회·재시도 구현과 동시 요청/Redis 유실/Replay 검증을 완료한다.

이번 작업은 문서·검토용 DDL을 수정했다. 운영 Migration과 Backend 반영·실제 DB 적용은 별도 작업이다.
