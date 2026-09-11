# card/ — Decision Card

| | |
|---|---|
| 서비스 | `simulation-service` |
| 소유 스키마 | `simulation` |
| 요구사항 | FR-SCN-010, FR-SCN-030, BR-047 |

## 이 폴더가 책임지는 것

1. 프리셋 선택과 사용자 직접 입력으로 카드·효과·실행 월을 저장한다. 자연어 카드 생성은 폐기된 흐름이며 복구하지 않는다.
2. AI는 정성적인 효과 후보·입력 설명을 보조한다. 수치·기간을 임의 확정하지 않고 금액 계산은 Simulation Engine이 수행한다.
3. 회차 길이는 `scenario_card.run_duration_months`, 효과 기준 시점은 `scenario_card_effect.period_anchor`에 저장한다. NULL을 1개월/기본 anchor로 추정하지 않는다.
4. 확정 저장 매핑과 구형 데이터 재확인은 `docs/api-spec/prototype-v6.md` §8을 따른다. V2는 DB 구조 보완이며 카드 CRUD 구현 자체가 아니다.
5. 편집은 새 버전에 값을 복사하며 논리 카드·효과 ID는 유지한다. V10의 UNIQUE는 버전/부모 카드 범위다. 카드 삭제·비활성화로 과거 Snapshot 행을 삭제하지 않는다(FR-RES-010·BR-034).
6. 저장 값과 HTTP DTO는 구분한다. 내부 DRAFT CRUD를 공개 계약·권한·멱등성 완료로 간주하지 않는다. 기간·단위·분모를 추론하지 않고 미완성 값은 INCOMPLETE로 보존한다.
7. 실행 전 입력 점검은 켜진 카드·효과만 대상으로 누락/확인, 회차 겹침과 고정 Twin 기준월 포함 12개월 범위를 검사한다. FIRST_EXECUTION은 가장 이른 회차 기준이며 입력 월·순서·잠금을 고치지 않는다(FR-SCN-004·014·023·030, S15P21A308-279 / BE-031).
8. 입력 점검 결과가 비어 있어도 Twin 분모·원가 중복·Engine 실행 가능성이 증명된 것은 아니다. 기준월과 구형 여부는 신뢰된 Snapshot 소비자가 제공하고, 실제 실행 접수 때 버전을 다시 원자적으로 확인한다. 입력 점검으로 새 버전·Job·READY를 발급하지 않는다.

## 담당 테이블

- `SCENARIO_CARD`
- `SCENARIO_CARD_EFFECT`
- `SCENARIO_CARD_EXECUTION_MONTH`
- `SCENARIO_CARD_ALLOWED_MONTH`

V1의 `AI_STRUCTURING_SESSION`은 이번 Migration에서 삭제하지 않지만 신규 카드 생성 경로에 사용하지 않는다.

> 다른 스키마의 테이블을 직접 조회하지 않는다. 필요하면 Internal REST · Kafka Event · Snapshot Contract 를 쓴다 (CLAUDE.md §6).

## 레이어

| 폴더 | 무엇을 두는가 |
|---|---|
| `domain/` | 업무 규칙과 상태. 프레임워크에 의존하지 않는 쪽을 지향한다. |
| `application/` | 유스케이스 조립 · 트랜잭션 경계. 여기서 `@Transactional` 을 건다. |
| `infrastructure/` | JDBC/JPA Repository · 외부 API · Kafka Producer 등 바깥과 닿는 코드. |
| `presentation/` | Controller · Request/Response DTO. 도메인 객체를 그대로 노출하지 않는다. |

---

이 README 에는 **클래스명·메서드 시그니처를 적지 않는다.**
코드가 바뀌면 README 가 거짓말이 되고, 거짓말하는 문서는 없는 문서보다 나쁘다.
여기에 적는 것은 *코드를 읽어도 알 수 없는 것* — 요구사항 ID, 업무 규칙, 소유 범위다.
