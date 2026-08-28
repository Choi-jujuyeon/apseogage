# twin/ — Financial Twin

| | |
|---|---|
| 서비스 | `financial-service` |
| 소유 스키마 | `financial` |
| 요구사항 | FR-TWIN-001, FR-TWIN-003, FR-TWIN-004, FR-TWIN-009 |

## 이 폴더가 책임지는 것

1. Twin 은 **버전이 있는 스냅샷**이다. 과거 버전을 덮어쓰지 않는다.
2. **매장당 Twin 은 하나다** — `UNIQUE(store_id)` (기획서 §77). 사업자 단위가 아니다.
2. `GET /internal/twins/{businessId}/versions/{twinVersion}` 로 Scenario 에 제공한다.
3. **1 SimulationRun = 1 Twin Snapshot** — 한 Run 안에서 후보마다 다시 주지 않는다 (CLAUDE.md 6).
4. Twin 이 갱신되면 `FINANCIAL_TWIN_UPDATED` 를 발행한다.

## 담당 테이블

- `FINANCIAL_TWIN`
- `FINANCIAL_TWIN_VERSION`
- `FINANCIAL_TWIN_CASH_FLOW`
- `FINANCIAL_TWIN_PATTERN`
- `FINANCIAL_TWIN_ASSUMPTION`

> 다른 스키마의 테이블을 직접 조회하지 않는다. 필요하면 Internal REST · Kafka Event · Snapshot Contract 를 쓴다 (CLAUDE.md §6).

## 레이어

| 폴더 | 무엇을 두는가 |
|---|---|
| `domain/` | 업무 규칙과 상태. 프레임워크에 의존하지 않는 쪽을 지향한다. |
| `application/` | 유스케이스 조립 · 트랜잭션 경계. 여기서 `@Transactional` 을 건다. |
| `infrastructure/` | JPA Repository · 외부 API · Kafka Producer 등 바깥과 닿는 코드. |
| `presentation/` | Controller · Request/Response DTO. 도메인 객체를 그대로 노출하지 않는다. |

---

이 README 에는 **클래스명·메서드 시그니처를 적지 않는다.**
코드가 바뀌면 README 가 거짓말이 되고, 거짓말하는 문서는 없는 문서보다 나쁘다.
여기에 적는 것은 *코드를 읽어도 알 수 없는 것* — 요구사항 ID, 업무 규칙, 소유 범위다.
