# REC 공개 Gateway 라우팅

작성일: 2026-09-15

- Jira: S15P21A308-438
- 근거 Requirement: FR-NORM-005, FR-NORM-006, FR-NORM-007, FR-NORM-008, FR-NORM-009, FR-NORM-011, FR-NORM-013, BR-004, BR-029, BR-033
- 관련 API: REC-01, REC-02, REC-03 / FIN-I05, FIN-I06, FIN-I07
- API/Event/DB 계약 변경: 없음

## 목표

Gateway가 공개 REC-01~03을 받아 사업장·매장 ownership을 검증한 뒤 Financial의 FIN-I05~07에 연결한다. 외부 클라이언트는 `/internal/**` 또는 Financial을 직접 호출하지 않는다.

## 설계

| 공개 경로 | Internal Financial 경로 |
| --- | --- |
| GET `/api/v1/businesses/{businessId}/stores/{storeId}/recurring-candidates` | GET `/internal/stores/{storeId}/recurring-candidates` |
| PATCH `.../recurring-candidates/{candidateId}` | PATCH `.../recurring-candidates/{candidateId}` |
| POST `.../recurring-candidates/bulk-confirm` | POST `.../recurring-candidates/bulk-confirm` |

Gateway는 `GatewayUserContext`가 확인한 내부 사용자·사업장·매장 ID만 `X-User-Id`, `X-Business-Id`, `X-Store-Id`, `X-Request-Id`, `X-Internal-Caller: gateway-api` 헤더로 전달한다. 외부 요청의 동명 헤더는 사용하지 않는다. 권한 확인 실패와 타 사업장 매장은 404이고 Financial 호출을 하지 않는다.

응답 JSON은 의미 변환 없이 전달한다. `twinRebuildRequired`는 Twin 반영 완료가 아니라 재생성 필요 신호다. REC-03의 `Idempotency-Key`는 UUID 형식을 확인한 원문을 전달하며 Gateway가 키를 생성하거나 재시도하지 않는다. Financial이 주는 `CANDIDATE_NOT_FOUND`, `CANDIDATE_ALREADY_PROCESSED`, `IDEMPOTENCY_KEY_REUSED`는 같은 상태 코드로 전달한다. 알 수 없는 내부 오류와 연결 실패는 원문을 노출하지 않고 503으로 처리한다.

## 제외 범위

Financial 반복 후보 저장·탐지·확정 로직, TX-02~05 라우팅, DB migration, Kafka event, Twin 재생성 실행은 이 작업에 포함하지 않는다.

## 테스트 기준

- 소유한 매장 요청은 경로·쿼리·본문·멱등 키와 신뢰 헤더가 Financial에 전달된다.
- 위조한 내부 헤더, 타 사업장·타 매장, 미인증 요청은 Financial 호출 없이 차단된다.
- REC-02의 후보 오류와 REC-03의 부분 실패 200 body가 보존된다.
- Financial 연결 실패와 알 수 없는 오류 본문은 503이며 원문을 노출하지 않는다.
