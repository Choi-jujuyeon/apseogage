# 카드·편집기 API

매출 원인·비용 연동·직접/나비효과·단위·기간·겹침은 [효과 공통 계약](../card-effect.md)과 [계산 보완안](../financial-calculation.md)을 함께 확인한다. CARD-02·03의 기존 단순 effect 예시는 보완 필드를 생략한 과거 형식이며 READY 전 요청·응답·복원 이행을 맞춰야 한다. AI 정성 추천의 전달 경로는 미정이고 CARD-09는 기존 입력 요약 계약을 유지한다.

> ID 접두사: `CARD` · 등록 9건 · 기준 버전: v1.5

의사결정 카드, 실행 월, 운영 유형, 미리보기 계약을 관리한다. 공통 인증·오류·날짜·금액 규칙은 [API 공통 규약](../common.md)을 따른다.

| ID | API 이름 | Method | Path | 상태 | 담당자 |
| --- | --- | --- | --- | --- | --- |
| `CARD-01` | 기본 카드 프리셋 조회 | `GET` | `/card-presets` | `REVIEW` | 박상은 |
| `CARD-02` | 카드 추가 | `POST` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards` | `REVIEW` | 박상은 |
| `CARD-03` | 카드 수정·비활성·잠금 | `PATCH` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards/{cardId}` | `REVIEW` | 박상은 |
| `CARD-04` | 카드 삭제 | `DELETE` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards/{cardId}` | `REVIEW` | 박상은 |
| `CARD-05` | 탐색 정책 수정 | `PUT` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/search-policy` | `REVIEW` | 박상은 |
| `CARD-06` | 운영 유형 적용·자동 배치 | `POST` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/operating-profile` | `REVIEW` | 박상은 |
| `CARD-07` | 타임라인 실행 월 편집 | `PATCH` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/timeline` | `REVIEW` | 박상은 |
| `CARD-08` | 편집기 미리보기 | `POST` | `/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/preview` | `REVIEW` | 박상은 |
| `CARD-09` | 저장 전 직접 카드 영향 요약 | `POST` | `/businesses/{businessId}/stores/{storeId}/card-impact-summary` | `REVIEW` | 박상은 |

## 상세 명세

## [CARD-01] 기본 카드 프리셋 조회

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario |
| 요구사항 | FR-SCN-007, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-021, FR-SCN-029 |
| 인증 | Bearer Access Token |

카드 선택 화면에 필요한 프리셋을 반환한다. 목록에는 아이콘·이름·카테고리를 간결하게 표시하고 선택 후 모달에서 효과·입력 Schema·실행 월 정책을 사용한다.

### 1. Request

`GET /api/v1/card-presets`

Query: `category=ALL|STAFF|FACILITY|MARKETING|FINANCE|OPERATION|EXTERNAL`, `page`, `size`.

요청 본문 없음.



### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| content | 카드 프리셋 목록 | array |
| content[].presetId | 프리셋 ID | string |
| content[].title/icon/category | 선택 카드 표시 정보 | string |
| content[].effectSchemas | 추가 가능한 긍정·부정 효과 입력 Schema | array |
| content[].scheduleSchema | 지원 실행 방식·월 범위 | object |
| content[].relatedPresetIds | 함께 쓰기 좋은 카드 | array<string> |
| content[].conflictPresetIds | 충돌 가능 카드 | array<string> |
| page | 페이지 정보 | object |

```json
{
  "content": [
    {
      "presetId": "preset_marketing",
      "title": "광고 집행",
      "icon": "megaphone",
      "category": "MARKETING",
      "effectSchemas": [
        {
          "effectType": "RECURRING_EXPENSE",
          "direction": "NEGATIVE",
          "required": true,
          "valueModes": [
            "DIRECT",
            "RANGE"
          ]
        },
        {
          "effectType": "REVENUE_RATE_CHANGE",
          "direction": "POSITIVE",
          "required": false,
          "valueModes": [
            "DIRECT",
            "RANGE"
          ]
        }
      ],
      "scheduleSchema": {
        "modes": [
          "USER_SELECTED",
          "AUTO_PLACED"
        ],
        "monthFormat": "YYYY-MM",
        "nonContiguousAllowed": true
      },
      "relatedPresetIds": [],
      "conflictPresetIds": []
    }
  ],
  "page": {
    "number": 0,
    "size": 4,
    "totalElements": 16,
    "totalPages": 4
  }
}
```

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | INVALID_CATEGORY | 지원하지 않는 카테고리 |
| 401 | UNAUTHORIZED | 인증 실패 |

### 4. 프런트 처리

- `ALL`도 다른 카테고리와 동일하게 페이지당 4개를 표시한다.
- 카드 타일에는 장황한 지출·기대효과 문구를 넣지 않고 선택 후 모달에서 보여준다.

### 5. 백엔드·데이터 구현 메모

- 프리셋은 금융 계산값이 아니라 입력 Schema와 안내만 제공한다.
- 예상 연쇄 효과는 사용자 확정 전 Simulation 입력으로 사용하지 않는다.

### 6. 검증 항목

- [ ] ALL과 각 카테고리 Pagination이 같다.
- [ ] 모든 프리셋에 scheduleSchema와 1개 이상의 effectSchema가 있다.


---

## [CARD-02] 카드 추가

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario |
| 요구사항 | FR-SCN-005, FR-SCN-007, FR-SCN-008, FR-SCN-013, FR-SCN-020, FR-SCN-030 · BR-047 |
| 인증 | Bearer Access Token |

효과의 요청·응답·편집 복원은 [효과 공통 계약](../card-effect.md)을 따른다. 프리셋 또는 직접 입력으로 복수 효과를 가진 카드를 추가한다. 카드의 실행 시점은 연속 기간이 아니라 직접 선택한 월 집합 또는 자동 배치 제약으로 저장한다.

### 1. Request

`POST /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards`



| 필드 | 설명 | 타입 | 필수 |
| --- | --- | --- | --- |
| kind | DECISION 또는 SHOCK | enum | O |
| actionType | 카드 유형 | string | O |
| presetId | 프리셋 ID | string | X |
| title | 카드 표시명 | string | O |
| effects | 사용자가 확정한 효과 목록 | array | O(1개 이상) |
| effects[].effectType | ONE_TIME_EXPENSE, RECURRING_EXPENSE, REVENUE_RATE_CHANGE 등 | enum | O |
| effects[].inputMode | DIRECT 또는 RANGE | enum | O |
| effects[].value/rangeMin/rangeMax | 금액·비율 입력값 | int64/number | 조건부 O |
| effects[].startOffsetMonths | 각 실행 월 기준 효과 시작 상대 월 | integer | X(기본 0) |
| effects[].durationMonths | 효과 지속 개월 수 | integer | X |
| effects[].recurrence | NONE, WEEKLY, MONTHLY. 반복 효과는 WEEKLY 또는 MONTHLY 필수 | enum | 조건부 O |
| effects[].paymentTerms | [효과 공통 계약](../card-effect.md)의 일시불·분할 결제 조건 | object 또는 null | 조건부 O |
| scheduleMode | USER_SELECTED 또는 AUTO_PLACED | enum | O |
| executionMonths | 직접 선택 실행 월. 비연속 허용, YYYY-MM | array<string> | USER_SELECTED일 때 O |
| allowedMonths | 자동 배치가 사용할 수 있는 월 목록, YYYY-MM | array<string> | AUTO_PLACED일 때 O |
| locked | 자동 이동 금지 여부 | boolean | X |

```json
{
  "kind": "DECISION",
  "actionType": "MARKETING_CAMPAIGN",
  "presetId": "preset_marketing",
  "title": "겨울 광고 집행",
  "effects": [
    {
      "effectType": "RECURRING_EXPENSE",
      "inputMode": "DIRECT",
      "value": 700000,
      "recurrence": "MONTHLY",
      "paymentTerms": {"mode":"LUMP_SUM","installmentMonths":1,"upfrontRate":0},
      "startOffsetMonths": 0,
      "durationMonths": 1
    },
    {
      "effectType": "REVENUE_RATE_CHANGE",
      "inputMode": "RANGE",
      "rangeMin": 0.03,
      "rangeMax": 0.08,
      "startOffsetMonths": 0,
      "durationMonths": 2
    }
  ],
  "scheduleMode": "USER_SELECTED",
  "executionMonths": [
    "2026-10",
    "2026-12",
    "2027-02"
  ],
  "allowedMonths": [],
  "locked": false
}
```

### 2. Response — 201 Created

#### Header

| Header | 설명 |
| --- | --- |
| `Location` | `/api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards/{cardId}` |
| `X-Request-Id` | 요청 추적 ID |

#### Body

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| cardId | 생성된 카드 ID | string |
| status | INCOMPLETE, READY, INACTIVE | enum |
| effects | 정규화된 효과 배열 | array |
| scheduleMode | 실행 방식 | enum |
| executionMonths | 확정 실행 월 | array<string> |
| allowedMonths | 자동 배치 허용 월 | array<string> |
| missingFields | 누락 필드 | array<string> |
| scenarioVersion | 증가한 버전 | integer |

```json
{
  "cardId": "card_01JH1",
  "status": "READY",
  "effects": [
    {
      "effectId": "eff_01",
      "effectType": "RECURRING_EXPENSE",
      "value": 700000
    },
    {
      "effectId": "eff_02",
      "effectType": "REVENUE_RATE_CHANGE",
      "rangeMin": 0.03,
      "rangeMax": 0.08
    }
  ],
  "scheduleMode": "USER_SELECTED",
  "executionMonths": [
    "2026-10",
    "2026-12",
    "2027-02"
  ],
  "allowedMonths": [],
  "missingFields": [],
  "scenarioVersion": 2
}
```

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | 형식·필수값·허용 범위 위반 |
| 401 | UNAUTHORIZED | 인증 실패 또는 Access Token 만료 |
| 404 | RESOURCE_NOT_FOUND | 사업장·매장·대상 리소스가 없거나 접근할 수 없음 |
| 409 | VERSION_CONFLICT | If-Match 또는 기준 버전 충돌 |
| 422 | CARD_LIMIT_EXCEEDED | 시나리오당 카드 제한 초과 |
| 422 | INVALID_EXECUTION_MONTHS | 실행 월 없음·중복·허용 범위 위반 |

### 4. 프런트 처리

- 카드 모달에서 실행 월을 다중 선택하며 비연속 선택을 유지한다.
- `AUTO_PLACED` 선택 시 직접 실행 월 대신 허용 월을 입력받는다.
- INCOMPLETE이면 누락 필드를 강조하고 Simulation 실행을 막는다.

### 5. 백엔드·데이터 구현 메모

- `executionMonths`는 중복 제거 후 정렬하되 사용자가 고르지 않은 중간 월을 채우지 않는다.
- 효과는 각 실행 월을 기준으로 상대 시작·지속 기간을 확장한다.
- 같은 대상·기간의 효과는 확인 없이 합산·복리 적용하지 않는다. 반복 집행과 지속형 원가 변경을 구분하며 겹침 처리 규칙이 없는 활성 입력은 INCOMPLETE로 유지한다.
- Idempotency-Key와 If-Match를 검증하고 카드·효과·실행 월을 한 트랜잭션으로 저장한다.

### 6. 검증 항목

- [ ] 10월·12월·2월 선택 시 11월·1월이 생성되지 않는다.
- [ ] AUTO_PLACED인데 allowedMonths가 없으면 400이다.
- [ ] 동일 Idempotency-Key 재요청에서 카드가 하나만 생성된다.


---

## [CARD-03] 카드 수정·비활성·잠금

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario |
| 요구사항 | FR-SCN-006, FR-SCN-009, FR-SCN-017, FR-SCN-019, FR-SCN-030 · BR-047 |
| 인증 | Bearer Access Token |

카드 효과, 상태, 잠금과 실행 월 정책을 부분 수정한다. 전달하지 않은 필드는 유지한다. effects 전체 교체는 [효과 공통 계약](../card-effect.md)의 recurrence·paymentTerms를 포함하며, 각 기존 효과의 effectId를 유지한다.

### 1. Request

`PATCH /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards/{cardId}`



| 필드 | 설명 | 타입 | 필수 |
| --- | --- | --- | --- |
| title | 표시명 | string | X |
| effects | 전체 교체할 효과 배열 | array | X |
| status | READY 또는 INACTIVE | enum | X |
| locked | 자동 이동 금지 | boolean | X |
| scheduleMode | USER_SELECTED 또는 AUTO_PLACED | enum | X |
| executionMonths | 직접 선택한 비연속 실행 월 | array<string> | 조건부 |
| allowedMonths | 자동 배치 허용 월 | array<string> | 조건부 |

```json
{
  "scheduleMode": "USER_SELECTED",
  "executionMonths": [
    "2026-11",
    "2027-01"
  ],
  "locked": true
}
```

### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| cardId | 카드 ID | string |
| status | 카드 상태 | enum |
| locked | 잠금 여부 | boolean |
| effects | 확정 효과 | array |
| scheduleMode | 실행 방식 | enum |
| executionMonths | 확정 실행 월 | array<string> |
| scenarioVersion | 수정 후 버전 | integer |

```json
{
  "cardId": "card_01JH1",
  "status": "READY",
  "locked": true,
  "effects": [],
  "scheduleMode": "USER_SELECTED",
  "executionMonths": [
    "2026-11",
    "2027-01"
  ],
  "scenarioVersion": 3
}
```

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | 형식·필수값·허용 범위 위반 |
| 401 | UNAUTHORIZED | 인증 실패 또는 Access Token 만료 |
| 404 | RESOURCE_NOT_FOUND | 사업장·매장·대상 리소스가 없거나 접근할 수 없음 |
| 409 | VERSION_CONFLICT | If-Match 또는 기준 버전 충돌 |
| 422 | INVALID_EXECUTION_MONTHS | 실행 월 규칙 위반 |
| 422 | LOCKED_CARD_MOVE_NOT_ALLOWED | 잠긴 카드를 자동 이동하려 함 |

### 4. 프런트 처리

- 응답 ETag과 scenarioVersion을 갱신한다.
- 비연속 실행 월을 그대로 렌더링하고 저장 실패 시 이전 선택을 보존한다.

### 5. 백엔드·데이터 구현 메모

- PATCH 필드만 반영하되 scheduleMode가 바뀌면 반대 방식 필드를 비운다.
- 잠금·효과·실행 월 변경을 하나의 ScenarioVersion으로 저장한다.

### 6. 검증 항목

- [ ] USER_SELECTED와 AUTO_PLACED 전환 시 상충 필드가 남지 않는다.
- [ ] If-Match 불일치가 409를 반환한다.


---

> 상태: `REVIEW` · 담당자: 박상은 · Notion 상세 계약 이관본

## [CARD-04] 카드 삭제

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Scenario |
| 소유 스키마 | `simulation` |
| 요구사항 | FR-SCN-009 |
| 관련 이벤트 | 없음 |

카드를 삭제합니다. 계산에서 일시 제외만 원하면 CARD-03의 `active: false`를 사용합니다.

---

### 1. Request

```
DELETE /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/cards/{cardId}
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `scenarioId` | 시나리오 ID | String | O | `scn_01JG2M7XKPZ9WY2RTBCDEF` |
| `cardId` | 카드 ID | String | O | `card_01JH1M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `If-Match` | 낙관적 락. 조회 응답의 `ETag` 값 | String | O | `"7"` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

---

### 2. Response — 204 No Content

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

본문 없음 (`204 No Content`)

---

### 3. Status

| status | response content |
| --- | --- |
| 204 | 삭제 성공 |
| 404 | `CARD_NOT_FOUND` |
| 409 | `VERSION_CONFLICT` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 404,
  "code": "CARD_NOT_FOUND",
  "message": "카드를 찾을 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
DELETE /stores/{storeId}/scenarios/{scenarioId}/cards/{cardId}
→ 204
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| 타 사업장 자원은 `403`이 아니라 `404`로 처리한다 | [API 공통 규약](../common.md#2-인증--권한) |
| `If-Match` 불일치는 `409 VERSION_CONFLICT`. 조용히 덮어쓰지 않는다 | [API 공통 규약](../common.md#3-공통-요청-헤더) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  삭제 성공 → `204`
- [ ]  카드를 찾을 수 없습니다. → `404` `CARD_NOT_FOUND`
- [ ]  오류 조건 → `409` `VERSION_CONFLICT`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가

---

## [CARD-05] 탐색 정책 수정

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario/Optimization |
| 요구사항 | FR-SCN-003, FR-SCN-017, FR-SCN-023, FR-SCN-030 · FR-OPT-001, FR-OPT-005, FR-OPT-007 |
| 인증 | Bearer Access Token |

자동 배치와 개선안 탐색이 변경할 수 있는 카드·실행 월·금액 범위, 고정 조건과 선호를 명시한다.

### 1. Request

`PUT /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/search-policy`



| 필드 | 설명 | 타입 | 필수 |
| --- | --- | --- | --- |
| fixedCardIds | 변경 금지 카드 | array<string> | O |
| searchableSchedules | 자동 배치 대상과 허용 월 | array | O |
| searchableSchedules[].cardId | 카드 ID | string | O |
| searchableSchedules[].allowedMonths | 비연속 허용 실행 월 | array<string> | O |
| searchableVariables | 금액·분할 개월 등 탐색 변수 | array | X |
| preferences | 안전마진·비용·지연 선호 | object | X |
| excludedOptions | 대출 등 제외 조건 | array | X |
| reservePolicy | 운영 유형과 최소 유지 잔액 | object | O |

```json
{
  "fixedCardIds": [
    "card_locked"
  ],
  "searchableSchedules": [
    {
      "cardId": "card_auto",
      "allowedMonths": [
        "2026-10",
        "2026-12",
        "2027-02"
      ]
    }
  ],
  "searchableVariables": [
    {
      "cardId": "card_auto",
      "field": "effects.0.value",
      "min": 500000,
      "max": 900000,
      "step": 100000
    }
  ],
  "preferences": {
    "prioritizeSafety": true
  },
  "excludedOptions": [
    "NEW_LOAN"
  ],
  "reservePolicy": {
    "profileType": "BALANCED",
    "reserveFloor": 5000000
  }
}
```

### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| searchPolicyId | 정책 ID | string |
| fixedCardIds | 고정 카드 | array<string> |
| searchableSchedules | 허용 실행 월 | array |
| searchableVariables | 탐색 변수 | array |
| reservePolicy | 유효 유보금 정책 | object |
| scenarioVersion | 수정 후 버전 | integer |

```json
{
  "searchPolicyId": "policy_01",
  "fixedCardIds": [
    "card_locked"
  ],
  "searchableSchedules": [
    {
      "cardId": "card_auto",
      "allowedMonths": [
        "2026-10",
        "2026-12",
        "2027-02"
      ]
    }
  ],
  "searchableVariables": [],
  "reservePolicy": {
    "profileType": "BALANCED",
    "reserveFloor": 5000000
  },
  "scenarioVersion": 4
}
```

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | 형식·필수값·허용 범위 위반 |
| 401 | UNAUTHORIZED | 인증 실패 또는 Access Token 만료 |
| 404 | RESOURCE_NOT_FOUND | 사업장·매장·대상 리소스가 없거나 접근할 수 없음 |
| 409 | VERSION_CONFLICT | If-Match 또는 기준 버전 충돌 |
| 422 | SEARCH_SPACE_TOO_LARGE | 조합 상한 초과 |
| 422 | LOCKED_CARD_SEARCHABLE | 잠긴 카드를 탐색 대상으로 지정 |

### 4. 프런트 처리

- 사용자가 맡긴 항목과 고정한 항목을 화면에서 구분한다.
- 허용 월은 연속 범위로 자동 확대하지 않는다.

### 5. 백엔드·데이터 구현 메모

- USER_SELECTED 또는 locked 카드는 searchableSchedules에 넣지 않는다.
- 탐색 조합 수를 저장 전 계산하고 상한 초과 시 422를 반환한다.

### 6. 검증 항목

- [ ] 잠긴 카드가 탐색에서 바뀌지 않는다.
- [ ] 비연속 allowedMonths가 그대로 보존된다.


---

## [CARD-06] 운영 유형 적용·자동 배치

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario/Simulation |
| 요구사항 | FR-SCN-018, FR-SCN-023, FR-SCN-027, FR-SCN-028, FR-SCN-030 · FR-OPT-004, FR-OPT-005 |
| 인증 | Bearer Access Token |

안정형·균형형·성장형 최소 유지 잔액 정책과 AUTO_PLACED 카드의 실행 월 후보를 계산한다. 이 호출은 PREVIEW이며 카드·정책·ScenarioVersion을 저장하지 않는다. 사용자가 결과를 확인하고 승인하면 CARD-07로 profileType과 선택한 moves를 함께 보낸다.

### 1. Request

`POST /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/operating-profile`



| 필드 | 설명 | 타입 | 필수 |
| --- | --- | --- | --- |
| profileType | STABLE, BALANCED, GROWTH | enum | O |
| autoPlace | AUTO_PLACED 카드 배치 후보 계산 여부 | boolean | O |
| expectedScenarioVersion | 현재 시나리오 버전 | integer | O |

```json
{
  "profileType": "BALANCED",
  "autoPlace": true,
  "expectedScenarioVersion": 3
}
```

### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| resultKind | PREVIEW | enum |
| profileType | 선택 운영 유형 | enum |
| reserveFloor | 유효 최소 유지 잔액 | int64 |
| reserveBasis | 산정 근거 | object |
| placements | 자동 배치 카드와 제안 월. 아직 저장되지 않음 | array |
| previewSummary | 배치 후 미리보기 지표 | object |
| scenarioVersion | 후보를 계산한 원본 버전. 이 호출에서 증가하지 않음 | integer |

```json
{
  "profileType": "BALANCED",
  "resultKind": "PREVIEW",
  "reserveFloor": 5000000,
  "reserveBasis": {
    "source": "PROFILE_AND_USER_MAX"
  },
  "placements": [
    {
      "cardId": "card_02",
      "executionMonths": [
        "2026-11"
      ],
      "reason": "예상 최저 잔액이 가장 높음"
    }
  ],
  "previewSummary": {
    "minimumBalance": 6200000,
    "reserveBreachMonthCount": 0
  },
  "scenarioVersion": 3
}
```

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | 형식·필수값·허용 범위 위반 |
| 401 | UNAUTHORIZED | 인증 실패 또는 Access Token 만료 |
| 404 | RESOURCE_NOT_FOUND | 사업장·매장·대상 리소스가 없거나 접근할 수 없음 |
| 409 | VERSION_CONFLICT | If-Match 또는 기준 버전 충돌 |
| 422 | NO_VALID_PLACEMENT | 허용 월 안에 제약을 만족하는 배치가 없음 |

### 4. 프런트 처리

- 운영 유형을 낙관·기준·보수 예측으로 설명하지 않는다.
- 자동 배치 전후 실행 월과 추천 근거를 확인시킨다.

### 5. 백엔드·데이터 구현 메모

- 잠긴 카드와 USER_SELECTED 카드의 실행 월은 변경하지 않는다.
- 모든 후보 숫자는 Simulation Engine 결과만 사용한다.

### 6. 검증 항목

- [ ] 운영 유형만 바꿀 때 동일 입력의 현금흐름 값은 변하지 않는다.
- [ ] AUTO_PLACED 카드가 allowedMonths 밖으로 이동하지 않는다.
- [ ] 후보를 확인하고 취소하면 카드·운영 유형·ScenarioVersion이 바뀌지 않는다.
- [ ] 승인 시 CARD-07에서 최신 버전·허용 월·잠금·제약을 다시 검증한다.


---

## [CARD-07] 타임라인 실행 월 편집

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario |
| 요구사항 | FR-SCN-017, FR-SCN-019, FR-SCN-030 · BR-047 |
| 인증 | Bearer Access Token |

타임라인에서 여러 카드의 실행 월을 한 번에 변경한다. 단일 시작·종료 기간이 아닌 월 집합을 계약으로 사용한다.

### 1. Request

`PATCH /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/timeline`



| 필드 | 설명 | 타입 | 필수 |
| --- | --- | --- | --- |
| profileType | CARD-06에서 확인한 운영 유형. 승인 시 같이 반영 | enum | X |
| moves | 사용자 승인한 카드별 실행 월. 정책만 변경할 때 빈 배열 허용 | array | O |
| moves[].cardId | 카드 ID | string | O |
| moves[].scheduleMode | USER_SELECTED 또는 AUTO_PLACED | enum | O |
| moves[].executionMonths | 직접 선택 또는 확정된 실행 월 | array<string> | 조건부 |
| moves[].allowedMonths | 자동 배치 허용 월 | array<string> | 조건부 |
| expectedScenarioVersion | 현재 버전 | integer | O |

```json
{
  "moves": [
    {
      "cardId": "card_01",
      "scheduleMode": "USER_SELECTED",
      "executionMonths": [
        "2026-10",
        "2026-12"
      ]
    },
    {
      "cardId": "card_02",
      "scheduleMode": "AUTO_PLACED",
      "executionMonths": ["2026-11"],
      "allowedMonths": [
        "2026-11",
        "2027-01"
      ]
    }
  ],
  "expectedScenarioVersion": 4
}
```

### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
| --- | --- | --- |
| cards | 변경된 카드별 실행 정책 | array |
| previewStatus | STALE 또는 READY | enum |
| scenarioVersion | 수정 후 버전 | integer |

```json
{
  "cards": [
    {
      "cardId": "card_01",
      "scheduleMode": "USER_SELECTED",
      "executionMonths": [
        "2026-10",
        "2026-12"
      ]
    }
  ],
  "previewStatus": "STALE",
  "scenarioVersion": 5
}
```

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | 형식·필수값·허용 범위 위반 |
| 401 | UNAUTHORIZED | 인증 실패 또는 Access Token 만료 |
| 404 | RESOURCE_NOT_FOUND | 사업장·매장·대상 리소스가 없거나 접근할 수 없음 |
| 409 | VERSION_CONFLICT | If-Match 또는 기준 버전 충돌 |
| 422 | LOCKED_CARD_MOVE_NOT_ALLOWED | 잠긴 카드 이동 |
| 422 | INVALID_EXECUTION_MONTHS | 월 중복·형식·범위 오류 |

### 4. 프런트 처리

- 드래그뿐 아니라 키보드·체크박스 방식으로 월 추가·해제를 지원한다.
- 수정 후 이전 Preview가 오래되었음을 표시하고 다시 계산한다.

### 5. 백엔드·데이터 구현 메모

- 승인된 profileType과 moves를 최신 Twin·ScenarioVersion 및 잠금·허용 월·제약으로 다시 검증하고 한 트랜잭션에서 반영한다. AUTO_PLACED의 승인 요청에는 executionMonths와 allowedMonths가 모두 필요하다.
- 요청 전체를 원자적으로 검증·반영한다.
- 카드 실행 월과 효과 적용 시점을 혼동해 덮어쓰지 않는다.

### 6. 검증 항목

- [ ] 카드 2개 일괄 변경 중 하나가 실패하면 전체 롤백한다.
- [ ] 잠긴 카드가 포함되면 422를 반환한다.


---

> 상태: `REVIEW` · 담당자: 박상은 · Notion 상세 계약 이관본

## [CARD-08] 편집기 미리보기

매출·변동비·공헌이익과 실제 현금 영향을 분리하고 기본 예상 대비 전체 변화와 직접 효과만 대비 나비효과를 구분한다. 세부 응답 필드·위험 해상도는 [계산 보완안](../financial-calculation.md)의 REVIEW 사항이며 미완성 효과를 AI 가정으로 채워 실행하지 않는다.

| 항목 | 내용 |
| --- | --- |
| 담당 서비스 | Scenario |
| 소유 스키마 | `simulation` |
| 요구사항 | FR-SIM-016, FR-SIM-017, BR-016 |
| 관련 이벤트 | 없음 |

편집 중 즉시 확인용 계산입니다. **동기 응답**이며 결정론적 규칙을 사용해 같은 입력이면 결과가 변하지 않습니다. Preview 결과는 저장 · 비교 · 알림 판정에 사용하지 않습니다.

---

### 1. Request

```
POST /api/v1/businesses/{businessId}/stores/{storeId}/scenarios/{scenarioId}/preview
```

#### Path Parameter

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `businessId` | 사업장 ID | String | O | `biz_01JAV8Q3M7XKPZ9WY2RTBCDEF` |
| `storeId` | 매장 ID | String | O | `str_01JAV8Q3M7XKPZ9WY2RTBCDEG` |
| `scenarioId` | 시나리오 ID | String | O | `scn_01JG2M7XKPZ9WY2RTBCDEF` |

#### Header

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| `Authorization` | 액세스 토큰 | String | O | `Bearer eyJhbGciOi...` |
| `Content-Type` | 요청 본문 형식 | String | O | `application/json` |
| `X-Request-Id` | 요청 추적 ID. 없으면 서버 생성 | String | X | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| twinVersion | 기준 Twin 버전. 미지정 시 최신 | number | X | 18 |

```json
{ "twinVersion": 18 }
```

---

### 2. Response — 200 OK

#### Header

| key | 설명 | 예시 |
| --- | --- | --- |
| `X-Request-Id` | 요청 추적 ID | `9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11` |

#### Body

| key | 설명 | 타입 | 필수 | 예시 |
| --- | --- | --- | --- | --- |
| resultId | 미리보기 결과 ID | String | O | `prv_01JH9` |
| resultKind | 결과 종류. `PREVIEW` | String(ENUM) | O | `PREVIEW` |
| scenarioVersion | 계산한 시나리오 버전 | number | O | 6 |
| twinVersion | 기준 Twin 버전 | number | O | 18 |
| engineVersion | 엔진 버전 | String | O | `sim-1.2.0` |
| summary.firstCashGapAt | 잔액 0원 미만 최초일 | String | X | `2027-02-25` |
| summary.firstReserveBreachAt | 최소 유지 잔액 미달 최초일 | String | X | `2027-01-18` |
| summary.minimumBalance | 최저 예상 잔액(원) | number | O | -840000 |
| summary.safetyMargin | 안전마진(원) | number | O | -3840000 |
| summary.recoveryAt | 회복 시점 | String | X | `2027-02-28` |
| summary.endingBalance | 기간 말 예상 잔액(원) | number | O | 4120000 |
| diffFromBaseline | 기준 미래 대비 차이 | Object | O | `{}` |
| notice | 미리보기 안내 문구 | String | O | `미리보기 결과입니다.` |
| computedAt | 계산 시각 | String | O | `2026-09-05T11:20:00+09:00` |

```json
{
  "resultId": "prv_01JH9",
  "resultKind": "PREVIEW",
  "scenarioVersion": 6,
  "twinVersion": 18,
  "engineVersion": "sim-1.2.0",
  "summary": {
    "firstCashGapAt": "2027-02-25",
    "firstReserveBreachAt": "2027-01-18",
    "minimumBalance": -840000,
    "minimumBalanceAt": "2027-02-25",
    "maximumShortfall": 840000,
    "safetyMargin": -3840000,
    "recoveryAt": "2027-02-28",
    "endingBalance": 4120000
  },
  "diffFromBaseline": { "minimumBalance": -3250000, "endingBalance": -4000000 },
  "notice": "미리보기 결과입니다. 저장·비교·알림 판정에는 사용되지 않습니다.",
  "computedAt": "2026-09-05T11:20:00+09:00"
}
```

---

### 3. Status

| status | response content |
| --- | --- |
| 200 | 계산 성공 |
| 409 | `TWIN_NOT_READY` |
| 422 | `INCOMPLETE_CARD_EXISTS` · `details`에 `cardId`와 누락 필드 |
| 503 | `ENGINE_UNAVAILABLE` |

---

#### 에러 응답 예시

```json
{
  "timestamp": "2026-09-05T10:23:11+09:00",
  "status": 409,
  "code": "TWIN_NOT_READY",
  "message": "요청을 처리할 수 없습니다.",
  "details": [],
  "requestId": "9f1c3a5e-2b41-4c8a-9a77-0d2f7f5f0c11"
}
```

---

### 4. 이후 흐름

```
POST /stores/{storeId}/scenarios/{scenarioId}/preview
→ 200

POST /stores/{storeId}/scenarios/{scenarioId}/simulations
→ [SIM-01] 시뮬레이션 실행
```

---

### 5. 구현 시 지킬 것

| 항목 | 근거 |
| --- | --- |
| 금액은 원 단위 Integer. 실수형으로 내리지 않는다 | FR-NORM-003, [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 시각은 offset 포함(`+09:00`). 없으면 클라이언트가 자기 타임존으로 해석한다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| 응답에 내부 PK(BIGINT)를 노출하지 않는다. `public_id`를 쓴다 | [API 공통 규약](../common.md#5-데이터-표기-규약) |
| `businessId`는 권한 경계, `storeId`는 분석 단위다. 둘 다 검증한다 | 기획서 §77 |
| `PREVIEW` 결과는 저장·비교·알림 판정에 쓰지 않는다 | [API 공통 규약](../common.md#11-구현-시-반드시-지킬-것) |
| Cash Gap(잔액 < 0)과 Reserve Breach(최소 유지 잔액 미만)를 분리해 내린다 | [API 공통 규약](../common.md#11-구현-시-반드시-지킬-것) |
| `BusinessException`으로 던지고 `GlobalExceptionHandler`가 응답을 만든다 | [API 공통 규약](../common.md#8-에러) |

---

### 6. 검증 항목

- [ ]  계산 성공 → `200`
- [ ]  오류 조건 → `409` `TWIN_NOT_READY`
- [ ]  `details`에 `cardId`와 누락 필드 → `422` `INCOMPLETE_CARD_EXISTS`
- [ ]  계산 서버에 연결하지 못했습니다. → `503` `ENGINE_UNAVAILABLE`
- [ ]  다른 사업장의 `storeId` → `404` (`403` 아님)
- [ ]  응답에 내부 PK(BIGINT)가 없는가
- [ ]  `X-Request-Id`가 응답 헤더에 있는가


## [CARD-09] 저장 전 직접 카드 영향 요약

| 항목 | 내용 |
| --- | --- |
| 상태 | `REVIEW` |
| 담당자 | 박상은 |
| 담당 서비스 | Scenario Tool Gateway / AI |
| 요구사항 | FR-SCN-022, FR-AI-004, BR-035, NFR-034 |
| 인증 | Bearer Access Token. 사업장·매장 권한 검증 |

### 1. Request

`POST /api/v1/businesses/{businessId}/stores/{storeId}/card-impact-summary`

Content-Type: application/json. X-Request-Id는 공통 규약을 따른다. 저장·Job 접수가 없는 동기 설명 요청이다.

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| title | string | O | 직접 작성한 카드명 1~100자 |
| effects | array | O | 1개 이상. [효과 공통 계약](../card-effect.md)의 직접 입력값 |
| scheduleMode | enum | O | USER_SELECTED 또는 AUTO_PLACED |
| executionMonths / allowedMonths | array<string> | 조건부 | 공통 실행 월 계약 |

```json
{"title":"직원 채용","effects":[{"effectType":"RECURRING_EXPENSE","inputMode":"DIRECT","value":2800000,"recurrence":"MONTHLY","paymentTerms":{"mode":"LUMP_SUM","installmentMonths":1,"upfrontRate":0},"startOffsetMonths":0,"durationMonths":3}],"scheduleMode":"USER_SELECTED","executionMonths":["2026-10"],"allowedMonths":[]}
```

### 2. Response — 200 OK

```json
{"status":"AVAILABLE","summary":"선택한 실행 월부터 3개월간 매달 입력한 인건비가 추가되는 계획입니다. 실제 잔액과 자금 부족 여부는 시뮬레이션 결과에서 확인합니다.","limitations":["직접 입력 효과 설명이며 금융 예측 결과가 아닙니다."]}
```

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| status | enum | AVAILABLE 또는 UNAVAILABLE |
| summary | string 또는 null | 요약. 장애 또는 입력과 불일치한 출력이면 null |
| limitations | array<string> | 직접 입력·예측 미실행이라는 한계 |

### 3. 오류 계약

| HTTP | code | 조건 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | 효과·실행 월 형식 또는 범위 위반 |
| 401 | UNAUTHORIZED | 인증 실패 |
| 404 | RESOURCE_NOT_FOUND | 매장 없음·접근 불가 |
| 429 | TOO_MANY_REQUESTS | 공통 AI 요청 제한 초과 |

### 4. 처리 규칙

- 서버가 검증한 직접 입력 최소 필드만 전달한다. AI는 카드 생성·수정, 금융 숫자 계산, Tool 탐색을 실행하지 않는다.
- AI 타임아웃·장애·입력값과 불일치한 출력은 200, status=UNAVAILABLE, summary=null로 반환한다. FE는 입력 내용과 저장/Simulation 경로를 유지한다.
- 결과를 금융 입력으로 사용하지 않으며 미저장 카드·대화·Job·ScenarioVersion을 생성하지 않는다.

### 5. 검증 항목

- [ ] 아직 저장하지 않은 카드의 복수 효과를 설명할 수 있다.
- [ ] 입력에 없는 금융 숫자를 추가하거나 카드·시나리오를 변경하지 않는다.
- [ ] AI 장애 시 요약만 비가용이고 카드 저장과 Simulation은 계속 가능하다.
