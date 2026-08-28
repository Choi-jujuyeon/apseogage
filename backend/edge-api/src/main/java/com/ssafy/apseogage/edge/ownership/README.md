# ownership/ — Ownership 검증

| | |
|---|---|
| 서비스 | `edge-api` |
| 소유 스키마 | `core` |
| 요구사항 | NFR-007, NFR-008 |

## 이 폴더가 책임지는 것

1. 요청한 사용자가 그 `businessId` 에 접근 가능한지 **Edge 에서** 판정한다.
2. 하위 서비스는 Ownership 을 다시 검사하지 않는다 — Edge 를 통과한 요청만 받는다.
3. `/internal/**` 은 Nginx 에서 차단된다. 외부에서 직접 부를 수 없다.

## 담당 테이블

- `BUSINESS_MEMBER`
- `AUDIT_LOG`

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
