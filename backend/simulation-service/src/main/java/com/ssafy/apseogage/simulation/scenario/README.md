# scenario/ — 시나리오 · 버전

| | |
|---|---|
| 서비스 | `simulation-service` |
| 소유 스키마 | `simulation` |
| 요구사항 | FR-RES-005, FR-RES-010 |

## 이 폴더가 책임지는 것

1. 상태는 `DRAFT`/`SAVED`/`ACTIVE`/`ARCHIVED` 만 쓴다.
2. 버전은 카드·정책·가정의 **Snapshot** 이다. 참조가 아니라 값을 복사해 고정한다.
3. v6 `operatingPolicy`는 `scenario_version.operating_policy` JSONB에 저장한다. `KEEP_RESERVE`/`MAX_REVENUE`, 비율·분모·목표 지표·정책 버전을 함께 보관한다. MAX_REVENUE 비율은 JSON null이며 0이 아니다.
4. 구형 `operation_mode`·`reserve_policy_*`는 과거 해석용으로 보존하고 v6와 이중 쓰기하거나 자동 변환하지 않는다. 상세 저장 계약은 `docs/api-spec/prototype-v6.md` §8을 따른다.
5. 카드 편집은 시나리오 행을 잠근 뒤 현재 버전을 읽고 비교한다. 잠금 대기 중 바뀐 현재 포인터를 이전 버전 JOIN으로 판정하지 않는다. 새 버전·검색 제약·카드 입력과 현재 포인터 변경은 한 트랜잭션이다.

## 담당 테이블

- `SCENARIO`
- `SCENARIO_VERSION`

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
