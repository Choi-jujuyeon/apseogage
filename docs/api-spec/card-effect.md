# 카드 효과 공통 계약

상태: REVIEW. CARD-02·03·09와 OPT-02·03의 효과 입력·변경·복원 기준이다. FR-SCN-008의 반복주기·결제 방식과 BR-047의 실행 월 상대 적용을 보존한다.

| 필드 | 형식 | 검증·의미 |
| --- | --- | --- |
| effectId | string | 저장된 효과 수정·후보 변경에 필수. 신규 직접 입력에는 없음 |
| effectType | string | CARD의 해당 프리셋/효과 유형. 금액·비율 단위는 유형으로 고정 |
| inputMode | DIRECT / RANGE | DIRECT는 value, RANGE는 rangeMin·rangeMax 사용 |
| value / rangeMin / rangeMax | int64 또는 number | 금액은 원 정수, 비율은 소수. 최소값 ≤ 최대값 |
| recurrence | NONE / WEEKLY / MONTHLY | RECURRING_EXPENSE 등 반복 효과는 WEEKLY 또는 MONTHLY. 나머지는 NONE |
| paymentTerms.mode | LUMP_SUM / INSTALLMENT | 금액 유출의 결제 조건. 비율 효과는 paymentTerms=null |
| paymentTerms.installmentMonths | integer | 일시불은 1, 분할은 2 이상이며 계산 기간 내 지원 가능한 범위를 검증 |
| paymentTerms.upfrontRate | number | 0 이상 1 미만 선지급 비율. 일시불은 0 |
| startOffsetMonths | integer | 실행 월 기준 상대 시작. 0 이상, 기본 0 |
| durationMonths | integer 또는 null | 1 이상. null은 계산 종료까지 |

분할 결제는 일회성 금액 유출에만 적용한다. 반복 비용은 recurrence와 durationMonths로 표현하고 결제는 LUMP_SUM을 사용한다. 분할 시 원금 보존·원 단위 반올림은 Engine 계약을 따르며 나눠 떨어지지 않는 잔액은 마지막 회차에 반영한다. 이자·수수료는 입력된 별도 효과로 표시하고 임의로 생성하지 않는다.

CARD-03의 전체 효과 교체와 조회 응답은 같은 필드를 복원한다. OPT 변경은 cardId에 더해 effectId를 지정하고 field=paymentTerms.installmentMonths처럼 이 계약의 필드를 사용한다. 신규/수정 요청의 단위·반복·결제 검증 실패는 VALIDATION_ERROR다.

API의 RECURRING_EXPENSE는 ERD의 OUT+RECURRING, REVENUE_RATE_CHANGE는 IN+SALES_RATE처럼 방향과 효과 유형으로 매핑한다. API·DB Enum이 같다고 가정하지 않고 Adapter 매핑을 명시한다.
