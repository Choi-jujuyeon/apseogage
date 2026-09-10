# Internal — Financial Service

> 제공: Financial Service (김민서) · 소비: Simulation Service (최태선·고대영)
>
> 호출 규약은 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest)을 따른다.

`financial` 스키마는 Financial Service가 소유한다. 다른 서비스는 **여기 있는 계약으로만** 그 데이터를 받는다 (CLAUDE.md §6).

| ID | 용도 | 소비자 | 상태 |
|---|---|---|---|
| [`FIN-I01`](#fin-i01-확정-twin-snapshot-조회) | 확정 Twin Snapshot | Simulation (Job 시작 시) | `REVIEW` |
| [`FIN-I02`](#fin-i02-챗봇용-금융-safe-context) | 챗봇용 금융 Safe Context | Simulation (`AI-11`) | `REVIEW` |
| [`FIN-I03`](#fin-i03-내-가게-진단-요약) | 내 가게 진단 요약 | Gateway (`AI-15`) | **구현됨** |
| [`FIN-I04`](#fin-i04-반복-후보-목록) | 반복 후보 목록 | Gateway (`REC-01`) | **구현됨** |
| [`FIN-I05`](#fin-i05-반복-후보-확인수정제외) | 반복 후보 확인·수정·제외 | Gateway (`REC-02`) | **구현됨** |
| [`FIN-I06`](#fin-i06-반복-후보-일괄-확정) | 반복 후보 일괄 확정 | Gateway (`REC-03`) | **구현됨** |

---

## [FIN-I01] 확정 Twin Snapshot 조회

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 제공 | Financial Service |
| 소비 | Simulation Service — Simulation/Optimization Job 시작 시 1회 |
| 타임아웃 | 3초 (호출자가 정한다) |
| 근거 | `CLAUDE.md §6`, `BR-020`, `TWIN-03` |

**`1 SimulationRun = 1 Financial Twin Snapshot`.** 한 Run에서 후보마다 다시 가져오지 않는다 (CLAUDE.md §6). Job이 시작할 때 한 번 받아 고정한다 — 계산 중 Twin이 바뀌어도 그 Run의 기준은 변하지 않는다 (`BR-020`).

### 1. Request

```
GET /internal/twins/{businessId}/versions/{twinVersion}
```

| 항목 | 내용 |
|---|---|
| `businessId` | 사업장 ID |
| `twinVersion` | **버전 번호** (`version_no`). 내부 PK가 아니다 — 아래 참조 |

`latest`를 값으로 허용한다. 최신 확정 버전을 뜻한다.

헤더: `X-User-Id`·`X-Business-Id`·`X-Request-Id`·`X-Internal-Caller` (§13.2)

### 2. Response — 200 OK

> [!IMPORTANT]
> **`twinVersionId`와 `versionNo`를 함께 반환한다** — `OQ-014` `RESOLVED`의 핵심이다.
>
> `simulation.simulation_run`은 `twin_version_id`(내부 PK)를 저장하는데, 계약(`TWIN-03`·`AI-11`·`AI-15`)의 `twinVersion`은 **번호**를 뜻한다. Simulation은 `financial` 스키마를 읽을 수 없어 번호↔id 변환 수단이 없다.
>
> **두 값을 함께 넘겨 Simulation이 둘 다 저장하게 한다.** `V1__init_simulation.sql`의 "스키마를 넘는 참조는 값 복사로 둔다"는 기존 관례와 같다. 조회 시점에 변환 호출을 추가하지 않으므로 `AI-11`의 40초 예산에 부담이 없다.

| 필드 | 설명 | 타입 |
|---|---|---|
| twinVersionId | Financial 내부 PK. **Simulation이 그대로 저장한다** | number |
| versionNo | 버전 번호. **계약의 `twinVersion`이 이 값이다** | number |
| businessId / storeId | 범위 | number |
| asOf | 데이터 기준 시각 | datetime |
| sourceSyncedAt | 원자료 마지막 동기화 시각 | datetime |
| confidenceLevel | Twin 신뢰 수준 | enum |
| dataCoverageDays | 데이터 보유 일수 | number |
| currentCashBalance | 기준 시점 현금 잔액 (원 단위 정수) | number |
| recurringFlows | 반복 현금흐름 (`CONFIRMED`·`MODIFIED`만) | array&lt;object&gt; |
| recurringFlows[].direction | `IN` / `OUT` | enum |
| recurringFlows[].category | 분류 | string |
| recurringFlows[].amount | 금액 (원 단위 정수) | number |
| recurringFlows[].dayOfMonth | 발생일 | number |
| expectedFlows | 확정 예정 흐름 (`EXPECTED`) | array&lt;object&gt; |
| unclassifiedTransactionCount | 미분류 거래 수 | number |
| unmatchedSettlementCount | 미대사 정산 수 | number |

```json
{
  "twinVersionId": 4417,
  "versionNo": 18,
  "businessId": 1024,
  "storeId": 2048,
  "asOf": "2026-09-01T09:00:00+09:00",
  "sourceSyncedAt": "2026-09-01T08:55:00+09:00",
  "confidenceLevel": "HIGH",
  "dataCoverageDays": 45,
  "currentCashBalance": 8700000,
  "recurringFlows": [
    { "direction": "OUT", "category": "RENT", "amount": 2200000, "dayOfMonth": 25 },
    { "direction": "OUT", "category": "LABOR_COST", "amount": 5400000, "dayOfMonth": 10 }
  ],
  "expectedFlows": [
    { "direction": "IN", "category": "SETTLEMENT", "amount": 3120000, "expectedAt": "2026-09-03T09:00:00+09:00" }
  ],
  "unclassifiedTransactionCount": 3,
  "unmatchedSettlementCount": 0
}
```

**원문 거래를 담지 않는다.** 계좌번호·거래 상대방 실명·카드번호를 넣지 않는다 (`NFR-032`, `FR-AI-019`). Simulation은 계산에 필요한 집계만 받는다.

### 3. 오류

| HTTP | code | 조건 |
|---|---|---|
| `401` | `UNAUTHORIZED` | 필수 헤더 누락 (fail-closed) |
| `404` | `RESOURCE_NOT_FOUND` | 사업장이 없거나 그 버전이 없음 |
| `409` | `TWIN_NOT_READY` | 확정 Twin이 아직 없음 |

### 4. 검증 항목

- [ ] `twinVersionId`와 `versionNo`가 **둘 다** 반환된다
- [ ] `latest`로 요청하면 최신 확정 버전이 온다
- [ ] `X-Business-Id`와 경로의 `businessId`가 다르면 `404`다 (`403`이 아니다)
- [ ] 필수 헤더가 없으면 `401`이다
- [ ] 응답에 계좌번호·거래 상대방 실명이 없다
- [ ] 금액이 원 단위 정수고 시각에 `+09:00` offset이 있다
- [ ] 확정 Twin이 없으면 `409`다 (빈 Snapshot을 만들지 않는다)

---

## [FIN-I02] 챗봇용 금융 Safe Context

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 제공 | Financial Service |
| 소비 | Simulation Service — `AI-11` 챗봇의 `STORE_FINANCIAL_READ` Tool |
| 타임아웃 | 3초 |
| 근거 | `FR-AI-016`, `FR-AI-019`, `NFR-034`, `NFR-007` |

**`S15P21A308-340`의 `StoreFinancialReadTool`이 부를 계약이다.** 그 Tool이 인터페이스 + `CAPABILITY_NOT_INTEGRATED`로 멈춰 있던 이유가 이 계약의 부재였다 (`OQ-012`).

`FIN-I01`과 나눠 두는 이유: Twin Snapshot은 **계산 입력**이고 이건 **설명 근거**다. 필요한 필드가 다르고, 이쪽은 사용자가 물어본 기간만 잘라 준다.

### 1. Request

```
GET /internal/stores/{storeId}/financial-context?from={ISO_DATE}&to={ISO_DATE}
```

| 항목 | 필수 | 내용 |
|---|---|---|
| `storeId` | O | 매장 ID |
| `from` / `to` | O | 조회 기간. `to` 포함. **최대 12개월** |

**기간 상한을 계약에 둔다.** LLM이 Tool 파라미터를 고르므로, 상한이 없으면 전체 이력을 요청할 수 있다.

헤더: `X-User-Id`·`X-Business-Id`·`X-Store-Id`·`X-Request-Id`·`X-Internal-Caller`

> [!IMPORTANT]
> **범위는 헤더가 정한다.** 요청에 `businessId`를 파라미터로 받지 않는다 — LLM이 그 값을 고를 수 있으면 사업장 격리가 무너진다 (`FR-AI-016`, `NFR-007`). 경로의 `storeId`는 `X-Store-Id`와 일치해야 하고, 다르면 `404`다.

### 2. Response — 200 OK

| 필드 | 설명 | 타입 |
|---|---|---|
| period | 실제 집계 기간 | object |
| basis.twinVersionId / versionNo | 근거 Twin | number |
| basis.asOf / sourceSyncedAt | 기준 시각 | datetime |
| monthly | 월별 집계 | array&lt;object&gt; |
| monthly[].month | `YYYY-MM` | string |
| monthly[].cashIn / cashOut / netCashFlow | 확정 실적 (`OBSERVED`만) | number |
| monthly[].sales / materialCost / laborCost / rent | 주요 항목 | number |
| monthly[].materialCostRatio | 재료비 비중. 매출 0이면 `null` | number |
| currentCashBalance | 현재 현금 잔액 | number |
| coverage.unclassifiedTransactionCount | 미분류 거래 수 | number |
| coverage.unmatchedSettlementCount | 미대사 정산 수 | number |

```json
{
  "period": { "from": "2026-06-01", "to": "2026-08-31" },
  "basis": {
    "twinVersionId": 4417,
    "versionNo": 18,
    "asOf": "2026-09-01T09:00:00+09:00",
    "sourceSyncedAt": "2026-09-01T08:55:00+09:00"
  },
  "monthly": [
    {
      "month": "2026-08",
      "cashIn": 40000000, "cashOut": 38760000, "netCashFlow": 1240000,
      "sales": 32400000, "materialCost": 8262000, "laborCost": 5400000, "rent": 2200000,
      "materialCostRatio": 25.5
    }
  ],
  "currentCashBalance": 8700000,
  "coverage": { "unclassifiedTransactionCount": 3, "unmatchedSettlementCount": 0 }
}
```

**`OBSERVED`만 집계한다.** 예정·계획을 섞으면 사용자가 실적으로 읽는다 (`FR-NORM-002`). 계좌 간 이동(`INTERNAL_TRANSFER`)은 매출도 비용도 아니므로 제외한다 (기획서 §21).

**월 경계는 KST 반열린 구간이다.** UTC로 자르면 1일 09:00 이전 거래가 앞 달로 밀린다.

`coverage`는 0이어도 반환한다. **감추면 답변이 거짓이 된다** — 미분류 거래 40건이 있는데 "8월 순현금흐름 +124만원"만 말하면 사용자는 완전한 수치로 믿는다.

### 3. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 기간 형식 오류, 12개월 초과, `from > to` |
| `401` | `UNAUTHORIZED` | 필수 헤더 누락 |
| `404` | `RESOURCE_NOT_FOUND` | 매장이 없거나 `X-Store-Id`와 불일치 |
| `409` | `TWIN_NOT_READY` | 확정 Twin 없음 |

### 4. 소비자 처리 (Simulation)

`409`·타임아웃은 오류로 전달하지 않는다. 해당 조회 기능만 `UNAVAILABLE` + 사유로 바꾸고 **나머지 답변은 계속 만든다** (`FR-AI-020`, §13.5).

| 응답 | Tool 결과 |
|---|---|
| `200` | 정상. payload를 교차검증 기준으로 쓴다 |
| `409 TWIN_NOT_READY` | `UNAVAILABLE` + `NO_DATA_AVAILABLE` |
| 타임아웃·`5xx` | `UNAVAILABLE` + `EXTERNAL_PROVIDER_UNAVAILABLE` |

### 5. 검증 항목

- [ ] `X-Store-Id`와 경로 `storeId`가 다르면 `404`다
- [ ] 요청에 `businessId`를 파라미터로 받지 않는다
- [ ] 13개월을 요청하면 `400`이다
- [ ] `OBSERVED`만 집계된다 (예정·계획이 섞이지 않는다)
- [ ] `INTERNAL_TRANSFER`가 매출·비용에서 제외된다
- [ ] 월 경계가 KST다 (1일 00:00 KST 거래가 그 달에 든다)
- [ ] 매출 0인 달의 `materialCostRatio`가 `null`이다
- [ ] `coverage`가 0이어도 반환된다
- [ ] 응답·로그에 계좌번호와 거래 상대방 실명이 없다

---

## [FIN-I03] 내 가게 진단 요약

| 항목 | 내용 |
|---|---|
| 상태 | **구현됨** (`S15P21A308-414`) |
| 제공 | Financial Service |
| 소비 | Gateway — 공개 계약 `AI-15` 를 여기로 라우팅한다 |
| 타임아웃 | 25초 (`AI-15` 응답 예산) |
| 근거 | `AI-15`, `FR-AI-022`, `FR-AI-010`, `FR-AI-013`, `FR-AI-014` |

> [!IMPORTANT]
> **저장소 최초의 도메인 서비스 엔드포인트다.** 여기서 정한 구조가 나머지 4개 서비스의 기준이 된다 — 새 내부 엔드포인트를 만들기 전에 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest) 과 Spec `2026-09-09-diagnostics-summary-controller.md` 를 읽는다.

### 1. Request

```
GET /internal/stores/{storeId}/diagnostics/summary?month={YYYY-MM}
```

| 항목 | 필수 | 내용 |
|---|---|---|
| `storeId` | O | 매장 ID. **`X-Store-Id` 와 일치해야 한다** |
| `month` | | `YYYY-MM`. 없으면 현재 월 (KST) |

헤더: `X-User-Id`·`X-Business-Id`·`X-Store-Id`·`X-Request-Id`·`X-Internal-Caller` (§13.2)

> [!IMPORTANT]
> **`businessId` 를 경로에 받지 않는다.** 공개 경로(`AI-15`)에는 있지만 여기서는 **헤더가 정본**이다 (`OQ-013`). 경로에도 두면 출처가 둘이 되고 어긋날 때 무엇을 믿을지가 또 하나의 규약이 된다.
>
> `storeId` 는 REST 자원 식별자 역할만 하고 권한 판정에는 쓰지 않는다. 헤더와 다르면 **`404`** 다.

### 2. 공개 계약과의 대응

| 계층 | 경로 |
|---|---|
| Gateway (공개, `AI-15`) | `GET /api/v1/businesses/{businessId}/stores/{storeId}/diagnostics/summary` |
| Financial (내부, `FIN-I03`) | `GET /internal/stores/{storeId}/diagnostics/summary` |

**Gateway 라우팅은 아직 없다.** 일반 라우팅 계층이 만들어지면 연결된다.

### 3. Response — 200 OK

`AI-15` 의 응답 본문과 **같다.** Gateway 는 변환하지 않고 그대로 전달한다.

`month` · `summaryStatus` · `headline` · `body` · `metrics[]` · `basis` · `coverage` · `limitations` · `notice` · `verification`

`AI-15` §2 를 정본으로 본다. 다만 `verification` 에서 **`mismatchedCodes` 는 응답에 담지 않는다** — 개수만 알린다. 코드를 노출하면 AI 가 무엇을 틀렸는지가 사용자 화면에 드러난다.

### 4. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | `month` 형식 오류 또는 미래 월 |
| `401` | `UNAUTHORIZED` | 필수 헤더 누락·형식 오류. **fail-closed** |
| `404` | `RESOURCE_NOT_FOUND` | 경로와 `X-Store-Id` 불일치, 또는 `X-Store-Id` 없음 |
| `409` | `TWIN_NOT_READY` | 확정 Twin 이 없다 |

> [!IMPORTANT]
> **AI 장애는 `200` + `summaryStatus=UNAVAILABLE` 이다** (`OQ-016`). `503` 이 아니다.
> `metrics` 와 `basis` 는 어떤 상태에서도 담긴다 (`FR-AI-013`).

형식 오류가 `400` 이 아니라 `401` 인 이유: 이 헤더는 클라이언트 입력이 아니라 **Gateway 가 붙이는 인증 결과**다. 형식이 틀렸다면 호출자가 규약을 지키지 않은 것이고 그건 인증 실패다.

### 5. 기준 버전을 서버가 고정한다

`AI-11`(챗봇)은 클라이언트가 Twin 버전을 고정하지만 **`AI-15` 는 서버가 최신 확정본으로 정한다.** "이번 달 상황"을 묻는 화면이라 최신본이 곧 답이다.

Tool 을 호출하기 전에 `version_no` 를 한 번 읽어 고정하므로, 조회 도중 새 버전이 확정돼도 응답의 숫자와 `basis.twinVersion` 이 어긋나지 않는다 (`FR-AI-014`).

### 6. 검증 항목

- [x] 필수 헤더가 없으면 `401` 이다 (fail-closed)
- [x] 숫자가 아닌·0·음수 헤더도 `401` 이다
- [x] `X-Internal-Caller` 가 없으면 `401` 이다 — 감사 로그가 쓸모없어진다
- [x] 경로와 `X-Store-Id` 가 다르면 `404` 다 (`403` 아님)
- [x] 확정 Twin 이 없으면 `409` 다. 0원 요약을 만들지 않는다
- [x] `month` 형식 오류는 `400` 이다 (`500` 아님)
- [x] AI 미연동·장애 시 `200` + `UNAVAILABLE` + `metrics`·`basis`
- [x] 기준 버전을 서버가 고정해 넘긴다
- [x] 금액이 원 단위 정수고 시각에 `+09:00` offset 이 있다
- [x] `coverage` 가 0이어도 반환된다
- [x] 어긋난 지표 코드를 응답에 노출하지 않는다
- [x] `springdoc` 이 이 경로를 공개 명세에 담지 않는다 (`contract` 잡 무차이 확인)


---

## [FIN-I04] 반복 후보 목록

| 항목 | 내용 |
|---|---|
| 상태 | **구현됨** (`S15P21A308-237`) |
| 제공 | Financial Service |
| 소비 | Gateway — 공개 계약 `REC-01` 을 여기로 라우팅한다 |
| 타임아웃 | 호출자가 정한다 (§13.5). 목록 조회라 3초 안에 답한다 |
| 근거 | `REC-01`, `FR-NORM-005`, `FR-NORM-007`, `FR-NORM-008`, `FR-NORM-009`, `FR-NORM-011`, `FR-NORM-013` |

`FIN-I03` 이 세운 구조를 그대로 따른다 — `InternalContext` 헤더가 범위의 정본이고, 경로의 `storeId` 는 자원 식별자다. Spec: `docs/specs/2026-09-10-recurring-candidate-storage-and-review-api.md` §핵심 설계 3·7.

### 1. Request

```
GET /internal/stores/{storeId}/recurring-candidates?status={PatternStatus}&page={n}&size={n}
```

| 항목 | 필수 | 내용 |
|---|---|---|
| `storeId` | O | 매장 ID. **`X-Store-Id` 와 일치해야 한다** |
| `status` | | `DETECTED` · `CONFIRMED` · `MODIFIED` · `EXCLUDED`. 없으면 전체 |
| `page` | | 0부터. 기본 0 |
| `size` | | 기본 20, **1~100 으로 잘라낸다** (규약 §4 "최대 100") |

헤더: `X-User-Id`·`X-Business-Id`·`X-Store-Id`·`X-Request-Id`·`X-Internal-Caller` (§13.2)

> [!IMPORTANT]
> **`sort` 를 받지 않는다.** `REC-01` 은 *"정렬 기준은 클라이언트가 지정하지 않는다 — 서버가 고정 순서로 내린다"* (`FR-NORM-013`). 보내도 무시된다. 규약 §4 의 `sort` 는 "리소스별" 이고 이 리소스는 고정이다.
>
> **`store_id IS NULL` 후보를 포함한다.** 사업자 공용 고정비는 매장에 매이지 않는데, 매장 목록에서 빼면 어느 화면에서도 보이지 않아 확정할 수 없다.

### 2. 공개 계약과의 대응

| 계층 | 경로 |
|---|---|
| Gateway (공개, `REC-01`) | `GET /api/v1/businesses/{businessId}/stores/{storeId}/recurring-candidates` |
| Financial (내부, `FIN-I04`) | `GET /internal/stores/{storeId}/recurring-candidates` |

**Gateway 라우팅은 아직 없다** (`FIN-I03` 과 같은 상태). 일반 라우팅 계층이 만들어지면 연결된다.

### 3. Response — 200 OK

`REC-01` 의 응답 본문과 **같다.** Gateway 는 변환하지 않고 그대로 전달한다. `content[]` 의 필드는 [`rec.md`](../endpoints/rec.md) §2 가 정본이다.

내부에서 파생하는 값 — 저장하지 않고 조회 시 만든다:

| 필드 | 어디서 |
|---|---|
| `classificationSource` | `confirmed_category` 가 있으면 `USER_INPUT`, 아니면 `category_source` |
| `suggestedCategory` | `V1` 시절 행의 `NULL` 은 `UNCLASSIFIED` 로 내린다 (`FR-NORM-009`) |
| `expectedNextAt` | 기준일(서버 시계, KST)로 계산. `ends_at` 이 지났거나 시작점이 없으면 없음 |
| `reflectedTwinVersionNo` | `financial_twin_pattern` ⋈ `financial_twin_version` 의 최대 `version_no`. 미반영이면 없음 |
| `note` | `payee_count` 가 있으면 `"급여성 반복 수취인 N명으로 추정됩니다."` |
| `counterparty` | **`PAYROLL` 이면 `김○○` 로 가린다** — 수취인은 사람이다 (CLAUDE.md §9). 나머지 분류의 상대방은 사업체라 그대로 |

정렬은 DB 가 한다 — 필터 → 5단계 `ORDER BY` → 페이지. 페이지 안에서만 정렬하면 확인할 후보가 뒤 페이지에 남는다.

### 4. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 모르는 `status` 값, 음수 `page` |
| `401` | `UNAUTHORIZED` | 필수 헤더 누락·형식 오류. **fail-closed** |
| `404` | `RESOURCE_NOT_FOUND` | 경로와 `X-Store-Id` 불일치, 또는 `X-Store-Id` 없음 |

`REC-01` 의 `404 BUSINESS_NOT_FOUND` 는 여기 없다 — 사업장 판정은 Gateway 가 하고 Financial 에는 판정된 문맥만 도착한다.

### 5. 검증 항목

- [x] `needsReview: true` 후보가 첫 페이지에 온다 — 전체 정렬 후 페이지 분할 (`RecurringCandidateQueryTest`)
- [x] 같은 요청을 두 번 보내면 순서가 같다 (`candidateId` 동점 처리)
- [x] `store_id IS NULL` 후보가 포함되고 다른 매장·사업장은 보이지 않는다
- [x] 근거 거래가 최근 것부터, 시각은 `+09:00`
- [x] `PAYROLL` 후보의 `counterparty` 가 가려진다
- [x] 필수 헤더 누락 `401` · 매장 불일치 `404` · 모르는 `status` `400` (`RecurringCandidateControllerTest`)
- [x] `sort` 쿼리가 무시된다

---

## [FIN-I05] 반복 후보 확인·수정·제외

| 항목 | 내용 |
|---|---|
| 상태 | **구현됨** (`S15P21A308-237`) |
| 제공 | Financial Service |
| 소비 | Gateway — 공개 계약 `REC-02` 를 여기로 라우팅한다 |
| 타임아웃 | 호출자가 정한다 (§13.5). 단건 갱신이라 3초 안에 답한다 |
| 근거 | `REC-02`, `FR-NORM-006`, `FR-NORM-008`, `FR-NORM-010`, `BR-004`, `BR-029` |

### 1. Request

```
PATCH /internal/stores/{storeId}/recurring-candidates/{candidateId}
Content-Type: application/json
```

| 항목 | 필수 | 내용 |
|---|---|---|
| `storeId` | O | 매장 ID. **`X-Store-Id` 와 일치해야 한다** |
| `candidateId` | O | 후보 공개 식별자 (`rp_...`) |
| `status` | O | `CONFIRMED` · `MODIFIED` · `EXCLUDED` |
| `category` | △ | `RecurringCategory`. **`MODIFIED` 면 필수** |
| `amount` | | 확정 금액. 원 단위 정수, 0 이상 |
| `endsAt` | | 반복 종료 예정일 |
| `label` | | 사용자 지정 명칭 |
| `frequency` | | **받지 않는다.** 값이 오면 `400` — 아래 |

> [!IMPORTANT]
> **`PATCH` 의미론이다.** 보내지 않은 필드는 바뀌지 않는다.
>
> **`frequency` 보정은 이번 범위가 아니다.** 저장할 컬럼이 없어 받아두면 조용히 버려지고 사용자는 반영된 줄 안다. 무시하지 않고 `400` 으로 거절한다. 필요해지면 `confirmed_frequency`·`confirmed_expected_day` 를 더한다.

### 2. 공개 계약과의 대응

| 계층 | 경로 |
|---|---|
| Gateway (공개, `REC-02`) | `PATCH /api/v1/businesses/{businessId}/stores/{storeId}/recurring-candidates/{candidateId}` |
| Financial (내부, `FIN-I05`) | `PATCH /internal/stores/{storeId}/recurring-candidates/{candidateId}` |

### 3. Response — 200 OK

`REC-02` 의 응답 본문과 **같다** — `candidateId` · `status` · `category` · `amount` · `label` · `twinRebuildRequired`.

| 필드 | 어떻게 만드는가 |
|---|---|
| `category` | `COALESCE(confirmed_category, suggested_category)`. 제외한 후보도 *"임대료로 추정했다"* 를 남긴다 |
| `amount` | `COALESCE(confirmed_amount, average_amount)` |
| `twinRebuildRequired` | **항상 `true`.** `REC-02` 성공은 Twin 의 입력이 바뀌었다는 뜻이다. Twin 이 없어도 사용자가 할 일은 같다 — `TWIN-01` 은 "생성·재생성" 이다 |

**추정값을 덮지 않는다.** `suggested_category`·`average_amount` 는 탐지값 그대로 남아 되돌리기의 원본이 된다 (`FR-NORM-010`). 확정 여부는 `confirmed_*` 가 말하고 `REC-01` 의 `classificationSource` 가 `USER_INPUT` 으로 파생된다.

### 4. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 모르는 `status`·`category`, `MODIFIED` 인데 `category` 누락, 음수 `amount`, `frequency` 전달, `status`=`DETECTED` |
| `401` | `UNAUTHORIZED` | 필수 헤더 누락·형식 오류. **fail-closed** |
| `404` | `RESOURCE_NOT_FOUND` | 경로와 `X-Store-Id` 불일치 |
| `404` | `CANDIDATE_NOT_FOUND` | 후보가 없거나 다른 사업장의 것 |
| `409` | `CANDIDATE_ALREADY_PROCESSED` | `DETECTED` 가 아닌 후보 |

> [!NOTE]
> **404 가 두 코드로 갈린다.** §13.4 는 내부 호출의 404 를 `RESOURCE_NOT_FOUND` 로 정하고 `REC-02` 계약은 `CANDIDATE_NOT_FOUND` 를 요구한다. 조건이 다르므로 둘 다 쓴다 — 전자는 *"이 경로로 볼 수 있는 매장이 아니다"*, 후자는 *"그 후보가 없다"* 다. 둘 다 `404` 라 자원 존재 여부는 새지 않는다.

### 5. 동시 요청

확정 버튼을 두 번 누르면 두 요청이 같은 행을 읽는다. 잠금이 없으면 둘 다 `DETECTED` 를 보고 `200` 이 두 번 나가 `409` 가 의미를 잃는다.

**행 잠금(`SELECT … FOR UPDATE`)으로 막는다.** `@Version` 컬럼을 더하지 않아 스키마가 그대로이고, 진 쪽은 예외를 받는 대신 기다렸다가 갱신된 상태를 보고 정상적으로 `409` 를 만든다.

### 6. 사업자 공용 후보

`store_id` 가 `NULL` 인 후보(사업자 공용 고정비)는 **그 사업장의 어느 매장 경로로도 확정할 수 있다.** `FIN-I04` 가 목록에 포함하므로, 화면에 보이는데 누를 수 없는 상태를 만들지 않는다. 확정해도 매장에 매이지 않는다.

### 7. 검증 항목

- [x] `CONFIRMED`·`MODIFIED`·`EXCLUDED` 세 전이가 저장된다
- [x] 확정값이 추정값을 덮지 않는다 (`suggested_category`·`average_amount` 유지)
- [x] 보내지 않은 필드는 바뀌지 않는다
- [x] 이미 처리한 후보 → `409` (세 상태 모두에서)
- [x] 없는 후보·다른 사업장·다른 매장 → `404 CANDIDATE_NOT_FOUND`, 남의 행은 바뀌지 않는다
- [x] `MODIFIED` 인데 `category` 누락 → `400`, 아무것도 바뀌지 않는다
- [x] `frequency` 전달 → `400`
- [x] 사업자 공용 후보를 매장 경로로 확정할 수 있다
- [x] `EXCLUDED` 후보의 응답 `category` 가 추정값으로 채워진다

---

## [FIN-I06] 반복 후보 일괄 확정

| 항목 | 내용 |
|---|---|
| 상태 | **구현됨** (`S15P21A308-237`) |
| 제공 | Financial Service |
| 소비 | Gateway — 공개 계약 `REC-03` 을 여기로 라우팅한다 |
| 타임아웃 | 호출자가 정한다 (§13.5). 후보 수에 비례하므로 10초를 권한다 |
| 근거 | `REC-03`, `SCR-04`, `FR-NORM-006`, `BR-022` |

### 1. Request

```
POST /internal/stores/{storeId}/recurring-candidates/bulk-confirm
Idempotency-Key: {UUID}
Content-Type: application/json
```

| 항목 | 필수 | 내용 |
|---|---|---|
| `storeId` | O | 매장 ID. **`X-Store-Id` 와 일치해야 한다** |
| `Idempotency-Key` | O | 중복 실행 방지. 없으면 `400` |
| `candidateIds` | O | 후보 공개 식별자 목록. 빈 배열은 `400` |
| `status` | O | `CONFIRMED` 또는 `EXCLUDED` |

> [!IMPORTANT]
> **`MODIFIED` 는 일괄로 할 수 없다.** 후보마다 분류가 달라 한 요청으로 표현되지 않는다. 수정은 `FIN-I05` 로 하나씩 한다.
>
> 목록은 **중복을 없애고 정렬해서** 처리한다. 순서만 다른 요청은 같은 요청이고, 후보 잠금 순서가 고정돼 겹치는 두 배치가 서로를 기다리는 교착이 생기지 않는다.

### 2. 공개 계약과의 대응

| 계층 | 경로 |
|---|---|
| Gateway (공개, `REC-03`) | `POST /api/v1/businesses/{businessId}/stores/{storeId}/recurring-candidates/bulk-confirm` |
| Financial (내부, `FIN-I06`) | `POST /internal/stores/{storeId}/recurring-candidates/bulk-confirm` |

### 3. Response — 200 OK

`REC-03` 의 응답 본문과 **같다** — `confirmedCount` · `failedCount` · `failures[]` · `twinRebuildRequired`.

> [!IMPORTANT]
> **부분 실패도 `200` 이다.** 후보 하나가 이미 처리됐다고 전체를 되돌리지 않는다. 실패는 예외가 아니라 `failures` 항목이고, 성공한 확정은 그대로 남는다.

| 실패 사유 | 언제 |
|---|---|
| `이미 처리된 후보입니다.` | `DETECTED` 가 아닌 후보 |
| `반복 거래 후보를 찾을 수 없습니다.` | 없는 후보, 다른 사업장·다른 매장의 후보 |

`confirmedCount` 는 계약의 이름이며 `EXCLUDED` 일괄에도 같은 필드를 쓴다 — 뜻은 "성공 건수" 다.

`twinRebuildRequired` 는 **항상 `true`** 다. 전부 실패한 경우에도 그렇다 — 그 후보들은 이미 확정돼 있고 그 확정이 아직 Twin 에 반영되지 않았을 수 있다. `false` 로 내리면 사용자가 재생성이 필요 없다고 읽는다.

### 4. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 빈 `candidateIds`, `Idempotency-Key` 누락, `CONFIRMED`·`EXCLUDED` 아닌 `status` |
| `401` | `UNAUTHORIZED` | 필수 헤더 누락·형식 오류. **fail-closed** |
| `404` | `RESOURCE_NOT_FOUND` | 경로와 `X-Store-Id` 불일치 |
| `409` | `IDEMPOTENCY_KEY_REUSED` | 같은 키에 **다른 내용** |

**개별 후보의 404 는 없다.** 없는 후보는 `failures` 로 내려간다 — 하나 때문에 전체가 실패하면 일괄의 의미가 없다.

### 5. 멱등성

키는 `(business_id, store_id, idempotency_key)` 로 범위를 묶어 durable 하게 저장한다 (`BR-022`). Redis 에만 두면 소실 시 같은 일괄 확정이 두 번 적용된다.

| 재요청 | 처리 |
|---|---|
| 같은 키 · 같은 내용 | **저장된 당시 결과**를 그대로 준다 |
| 같은 키 · 다른 내용 | `409 IDEMPOTENCY_KEY_REUSED`. 저장된 결과를 주지 않는다 |
| 다른 매장 · 같은 키 | 별개 요청이다. 남의 결과를 받지 않는다 |

**현재 상태로 재판단하지 않는다.** 이 호출로 `CONFIRMED` 가 된 후보와 이미 `CONFIRMED` 라 실패한 후보가 지금은 둘 다 `CONFIRMED` 라 구분되지 않는다. 후보별 결과를 저장해 두고 거기서 조립한다.

동시 요청에서 키 INSERT 에 진 쪽은 `UNIQUE` 위반을 받고 **새 트랜잭션에서 이긴 쪽의 결과를 읽어** 돌려준다. 여기서 `500` 을 내면 멱등성 키를 둔 이유가 없어진다.

후보 상태 변경과 결과 저장은 **한 트랜잭션**이다. 갈리면 "확정은 됐는데 재요청이 실패로 답하는" 상태가 생긴다.

### 6. 검증 항목

- [x] 여러 후보가 한 번에 확정·제외된다
- [x] 일부 실패해도 성공한 확정이 남는다 (`200` + `failures`)
- [x] 같은 키 재요청이 **당시 결과**를 준다 — 재판단하면 `confirmedCount` 가 0 이 된다
- [x] 후보 순서만 다른 재요청도 같은 요청이다
- [x] 같은 키 · 다른 내용 → `409`, 아무것도 처리되지 않는다
- [x] 다른 매장이 같은 키를 써도 남의 결과를 받지 않는다
- [x] 없는 후보의 실패도 저장돼 재요청의 `failedCount` 가 흔들리지 않는다
- [x] 빈 목록 · 키 누락 · `MODIFIED` → `400`
- [x] 중복된 `candidateId` 는 한 번만 센다
