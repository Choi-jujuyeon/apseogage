# 대시보드 API

2026-09-08 v6 반영: [카드·배치·결과 연결 규칙](../prototype-v6.md)의 OperatingPolicy·GoalEvaluation과 [CardEffect](../card-effect.md)를 따른다. API 상태는 REVIEW이며 코드/저장소 반영 완료를 뜻하지 않는다.

> ID 접두사: `DASH` · 등록 1건 · 기준 버전: v1.5

가게 현황과 적용 결과 대시보드 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `DASH-01` | 대시보드 조회 | `GET` | `/businesses/{businessId}/stores/{storeId}/dashboard` | `REVIEW` | 박재명 팀장 |

## v6 결과 확장

최종 결과 또는 현재 적용 결과 응답에 `operatingPolicy`와 `goalEvaluation`을 추가한다. [GoalEvaluation](../prototype-v6.md#3-goalevaluation)의 월별 targetBalance/shortfall·계획 매출·운영손익·목표 미달/현금 부족 상태를 같은 Result Snapshot에서 읽는다. `BASELINE`은 operatingPolicy=null이다. 기존 스칼라 reserveFloor만으로 월별 목표를 표현하지 않는다. 역사 결과의 단일 기준은 당시 정책 버전과 함께 유지한다.

## 상세 명세

## [DASH-01] 대시보드 조회

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박재명 팀장 |
| 담당 서비스 | Financial / Simulation — Scenario는 Simulation 내부 도메인 |
| 요구사항 | FR-TWIN-007, FR-TWIN-010, FR-TWIN-011, FR-TWIN-013, FR-TWIN-014, FR-TWIN-016, FR-TWIN-018, FR-TWIN-019, FR-TWIN-020, FR-TWIN-022 · FR-RES-009, FR-RES-019 · NFR-035 · BR-028, BR-036, BR-037 |
| 인증 | Bearer Access Token |

한 화면에서 현재 실제 현금 상태, 직전 12개월 실적, ACTIVE 계획 또는 기본 예상의 향후 12개월 결과와 확인할 변화를 조회한다.

### 1. Request

`GET /api/v1/businesses/{businessId}/stores/{storeId}/dashboard`

Query: `baseMonth=YYYY-MM`, `historyMonths=12`, `forecastMonths=12`.

요청 본문 없음.



### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| asOf | 데이터 기준 시각 | datetime |
| current | 현재 잔액·사용 가능 현금·이번 달 순현금 | object |
| operatingPolicy | v6 운영 목표 Snapshot. 기본 예상은 null | object/null |
| goalEvaluation | 적용 결과의 월별 목표·미달·성과·해상도. BASELINE은 null | object/null |
| appliedResult | ACTIVE_PLAN 또는 BASELINE과 결과 ID | object |
| historicalMonthly | 직전 12개월 실제 유입·유출·순현금흐름 | array |
| forecastMonthly | 적용 결과의 향후 12개월 월별 값 | array |
| forecastSummary | 최저 잔액·종료 잔액·Cash Gap·유보금 위반 | object |
| upcomingCashflows | 향후 30일 예정 유입·유출 | array |
| planSchedule | 현재 적용 결과의 12개월 카드/효과 일정. 아래 상세 정의 참고. BASELINE은 빈 배열, 조회 불가는 null | array/null |
| changes | 미확인 중요 변화 | array |
| dataQuality | 수집 범위·신뢰 수준 | object |

```json
{
  "asOf": "2026-09-02T10:00:00+09:00",
  "current": {
    "cashBalance": 12800000,
    "availableCash": 7600000,
    "currentMonthNetCashFlow": 1400000
  },
  "appliedResult": {
    "type": "ACTIVE_PLAN",
    "scenarioId": "scn_01",
    "resultId": "res_01",
    "label": "겨울 확장 계획"
  },
  "historicalMonthly": [
    {
      "month": "2025-09",
      "netCashFlow": 1100000
    }
  ],
  "forecastMonthly": [
    {
      "month": "2026-09",
      "netCashFlow": 2500000,
      "endingBalance": 8100000
    }
  ],
  "forecastSummary": {
    "minimumBalance": 4200000,
    "endingBalance": 7600000,
    "firstCashGapAt": null,
    "reserveBreachMonthCount": 1
  },
  "upcomingCashflows": [],
  "planSchedule": [
    {
      "id": "schedule_01",
      "resultId": "res_01",
      "cardId": "card_01",
      "effectId": "effect_01",
      "month": "2026-09",
      "title": "광고비 집행",
      "cashDelta": -1000000
    }
  ],
  "changes": [],
  "dataQuality": {
    "actualFrom": "2025-09-01",
    "actualTo": "2026-09-01",
    "confidence": "HIGH"
  },
  "operatingPolicy": {
    "profileType": "KEEP_RESERVE",
    "reserveRatio": 0.3,
    "basis": "BASELINE_REVENUE",
    "targetMetric": "MONTH_END_CASH_BALANCE",
    "policyVersion": "V6_20260908"
  },
  "goalEvaluation": {
    "monthly": [
      {
        "month": "2026-09",
        "baselineRevenue": 20000000,
        "storeReserveWish": 2000000,
        "targetBalance": 6000000,
        "endingBalance": 8100000,
        "shortfall": 0
      },
      {
        "month": "2027-01",
        "baselineRevenue": 20000000,
        "storeReserveWish": 2000000,
        "targetBalance": 6000000,
        "endingBalance": 4200000,
        "shortfall": 1800000
      }
    ],
    "shortfallMonthCount": 1,
    "totalShortfall": 1800000,
    "minimumGoalMargin": -1800000,
    "totalRevenue": 276000000,
    "totalOperatingResult": 24000000,
    "hardConstraintsSatisfied": true,
    "status": "TARGET_SHORTFALL",
    "riskResolution": "MONTHLY",
    "limitations": [
      "월말 자료 기반이며 월중 자금 부족을 배제할 수 없습니다."
    ]
  }
}
```

배열 예시는 SIM-02의 동일 res_01에서 일부 월만 발췌했다. 실제 forecastMonthly/goalEvaluation.monthly는 12개월이며 같은 월의 잔액이 일치해야 한다.

### 2-1. 맞춤 계획 일정 — 최종 프로토타입 정합화, REVIEW

`planSchedule`은 신규 저장 엔티티가 아니라 Simulation이 소유하는 적용 계획·카드/효과·결과를 읽어 만든 조회 모델이다. 이 문서 보완은 서버 구현이나 소비자 승인 완료를 뜻하지 않는다. 기존 `upcomingCashflows`는 Financial의 향후 30일 예정 거래이며 이 필드를 대체하지 않는다.

| 필드 | 타입 | 규칙 |
| --- | --- | --- |
| id | string | 같은 결과 내 일정 항목의 유일한 식별자 |
| resultId | string | `appliedResult.resultId`와 같아야 함. 다른 결과 일정 혼합 금지 |
| cardId | string | 적용 결과에 연결된 카드 식별자 |
| effectId | string/null | 개별 효과인 경우 해당 효과 식별자. 카드 전체 일정이면 null |
| month | YYYY-MM | `forecastMonthly`의 12개월 안에 있는 실행/효과 적용 월 |
| title | string | 표시 이름. 카드 직접 지출과 나비효과를 구분할 수 있는 이름 |
| cashDelta | integer won | 해당 일정이 그달 입출금에 미치는 부호 있는 현금 변화액. 계산 엔진이 제공하며 FE가 효과율에서 재계산하지 않음 |

- 응답은 월 오름차순이며 같은 월 안의 일정 순서는 서버가 안정적으로 유지한다. 반복 카드/다월 효과는 월별 일정으로 펼치되 같은 효과·회차를 중복 집계하지 않는다.
- 오른쪽 일정의 월말 잔액은 동일 `forecastMonthly[month].endingBalance`를 읽는다. 각 일정 금액의 합계만으로 잔액을 계산하지 않는다.
- `[]`은 일정 없음, `null` 또는 이 확장 전 응답의 필드 누락은 일정 미제공/조회 불가다. 없는 일정을 샘플로 채우지 않는다. 다른 사업장/다른 Result/기간 밖 일정은 표시하지 않는다.
- UI의 만원 표시는 원 단위 정수를 정확히 환산한 표현이다. API는 원 단위를 유지한다. `cashDelta`는 조회 증감값이며 카드 생성 요청의 절댓값 규칙을 바꾸지 않는다.

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 401 | UNAUTHORIZED | 인증 실패 또는 Access Token 만료 |
| 404 | RESOURCE_NOT_FOUND | 사업장·매장·대상 리소스가 없거나 접근할 수 없음 |
| 409 | VERSION_CONFLICT | If-Match 또는 기준 버전 충돌 |

### 4. 프런트 처리

- 현재 잔액·사용 가능 현금·순현금흐름을 서로 다른 용어로 표시한다.
- [최종 프로토타입](../../PROTOTYPE_FINAL_ALIGNMENT.md)의 99% 충실 구현 원칙에 따라 한 줄 결과 요약·왼쪽 차트·오른쪽 맞춤 계획 일정을 먼저 배치한다. KPI·데이터 기준은 접힌 상세에서 조회하며 첫 화면에 별도 KPI 줄을 강제하지 않는다.
- 비교/전망 전환은 같은 Result를 유지한다. 일정이나 월을 선택하면 해당 월의 정확한 원 단위 수치를 표시한다.
- ACTIVE가 없으면 적용 결과 라벨을 `기본 예상`으로 표시한다.

### 5. 백엔드·데이터 구현 메모

- [고정 아키텍처](../../아키텍쳐_v2.html)를 따른다. 브라우저는 같은 오리진의 `/api/v1`을 통해 Nginx → Gateway로 요청한다. Financial/Simulation의 Private 주소나 DB에 직접 접근하지 않는다.
- 현재 금융정보는 Financial, 적용 계획·Run·Result는 Simulation 책임이다. 이 문서는 별도 Scenario Service 신설을 뜻하지 않는다. 통합 응답을 조합하는 구체적 내부 구현은 서비스 간 계약과 함께 확인하며 FE가 금융 수치를 재계산하지 않는다.
- KPI와 forecastMonthly는 동일 resultId·baseMonth에서 생성한다.
- 직전 12개월 실제와 향후 12개월 예측을 연속된 하나의 시계열로 위장하지 않는다.

### 6. 검증 항목

- [ ] ACTIVE 유무에 따라 appliedResult가 정확히 전환된다.
- [ ] 월 라벨이 결과 상세와 한 칸도 어긋나지 않는다.
- [ ] 계획 일정의 결과 ID·월말 잔액이 현재 적용 Result/forecastMonthly와 일치한다.
- [ ] 일정 없음·조회 전 상태에서 임의 일정/금액을 채우지 않는다.
