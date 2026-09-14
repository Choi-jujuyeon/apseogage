# Internal — AI Service

> 제공: AI Service (최태선·고대영) · 소비: Simulation·Financial·Notification
>
> 호출 규약은 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest)을 따른다.

| ID | 용도 | 소비자 | 상태 |
|---|---|---|---|
| [`AI-I01`](#ai-i01-tool-선택-제안) | Tool 선택 제안 | Simulation (`AI-11`) | `REVIEW` |
| [`AI-I02`](#ai-i02-문장-생성) | 문장 생성 | Simulation·Financial (`AI-11`·`AI-15`·`AI-06`·`AI-07`·`FIN-I10`) | `REVIEW` |
| [`AI-I03`](#ai-i03-구조화-변환) | 자연어 → 구조화 | Simulation (`AI-08` 탐색 전략) | `REVIEW` |

---

## AI Service의 위치 — `OQ-015` `RESOLVED`

> [!IMPORTANT]
> **AI Service는 무상태 조언자다. 루프는 항상 소유 서비스가 돌린다.**

```
소유 서비스 → AI Service ①   "이 질문에 어떤 Tool 이 필요해?"   → Tool 제안 (AI-I01)
소유 서비스   Tool Gateway 로 검증·거절·실행                    → Tool 결과
소유 서비스 → AI Service ②   "이 결과로 답 만들어"              → 문장 초안 (AI-I02)
소유 서비스   교차검증 → 불일치면 폐기
```

챗봇은 N=2회, AI CFO 탐색(`AI-08`)은 상한까지 N회. **호출 횟수만 다르고 구조는 같다.**

### 왜 이 구조인가

| 이유 | 근거 |
|---|---|
| **AI Service가 루프를 소유하면 턴 간 상태를 들어야 한다.** 스키마도 DB 계정도 없고, 인메모리에 두면 Simulation A/B 수평 확장에서 깨진다 | CLAUDE.md §5·§6 |
| **탐색 상한은 숫자 판정이다.** 후보 100/하드 1,000을 AI가 정하면 안 된다 | 제1원칙, `NFR-013` |
| **LLM은 Tool을 선택할 수 있으나 실행 권한을 갖지 않는다.** AI Service가 Tool Gateway를 부르면 그 요청에 `businessId`가 실려야 하고, AI Service가 주장하는 값을 신뢰할 수 없다 | CLAUDE.md §7 |
| **생성자와 검증자가 분리된다.** 숫자 교차검증을 소유 서비스가 하므로 AI가 자기 응답을 검증하는 구조가 되지 않는다 | `FR-AI-010` |
| `AI-08`은 이미 `202` + Job이다. Job 워커가 루프의 자연스러운 주인이다 | `AI-08`, `JOB-01~04` |

### LangGraph를 쓸 수 있는 범위

**단일 호출 안에서만** 쓴다 — 프롬프트 체이닝, 구조화 출력 재시도, 조건부 분기, 상한 있는 재생성 루프. `FR-AI-009`의 "불일치 응답 폐기·재생성"이 그 지점이다.

**Tool 실행은 절대 하지 않는다.** LangGraph 노드에서 HTTP로 Tool Gateway나 DB를 부르지 않는다.

### Grant 토큰은 만들지 않는다

LangGraph가 Tool을 직접 부르는 구조라면 불투명 Grant 토큰이 필요했다. **이 결정으로 필요가 사라졌다** — AI Service는 범위를 알 필요가 없다.

---

## [AI-I01] Tool 선택 제안

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 소비 | Simulation (`AI-11` 챗봇 1단계) |
| 타임아웃 | 8초 (`AI-11` 40초 예산 안) |
| 근거 | `FR-AI-016`, `FR-AI-017`, CLAUDE.md §7 |

### 1. Request

```
POST /internal/ai/tool-plans
```

| 필드 | 필수 | 설명 |
|---|---|---|
| question | O | 사용자 질문 원문 |
| asOf | O | 요청 기준일 (`YYYY-MM-DD`, KST). **상대 기간을 이 날짜로 환산한다** |
| history | | 화면 세션의 이전 대화. 최대 10턴·4,000자. **서버에 저장하지 않는다** (`FR-AI-021`) |
| availableTools | O | 호출 가능한 Tool 목록. Backend가 정한 Allowlist다 |
| availableTools[].code | O | Tool 코드 |
| availableTools[].parameters | O | 이름·타입·필수 여부 |
| availableTools[].description | O | 무엇을 조회하는지 |

> [!IMPORTANT]
> **`asOf`가 없으면 모델이 연도를 찍는다.** LLM 은 오늘이 언제인지 모르므로 "지난 3개월"을 학습 시점 기준으로 환산한다 — 실제로 2026년 질문에 `2023-07-01 ~ 2023-09-30`을 제안했다. 그러면 조회는 성공하고 데이터만 비어, **답할 수 있는 질문에 "데이터가 없다"고 답한다.** 검증으로는 잡히지 않는 종류의 오류다.

> [!IMPORTANT]
> **`availableTools`는 요청마다 Backend가 넣는다.** AI Service가 Tool 목록을 갖지 않는다 — 갖고 있으면 Allowlist가 두 곳에 생기고 어긋난다. Allowlist 정본은 Backend의 `ToolCode` enum이다.

### 2. Response — 200 OK

| 필드 | 설명 |
|---|---|
| toolCalls | 제안. 최대 3개 |
| toolCalls[].code | Tool 코드 |
| toolCalls[].parameters | 파라미터. **`[{name, value}]` 배열이다** (아래 참조) |
| toolCalls[].reason | 왜 필요한지 (감사 로그용) |
| answerableWithoutTools | Tool 없이 답할 수 있는지 |
| outOfScope | 서비스 범위를 벗어난 질문인지 |

```json
{
  "toolCalls": [
    {
      "code": "STORE_FINANCIAL_READ",
      "parameters": [
        { "name": "from", "value": "2026-06-01" },
        { "name": "to", "value": "2026-08-31" }
      ],
      "reason": "최근 3개월 재료비 추이 비교"
    }
  ],
  "answerableWithoutTools": false,
  "outOfScope": false
}
```

> [!NOTE]
> **`parameters`가 객체가 아니라 배열인 이유.** 구조화 출력의 `strict` 모드는 자유 형태 객체를 표현할 수 없다 — 모든 객체에 `additionalProperties: false`와 명시된 `properties`가 강제된다. 키를 미리 알 수 없는 map 은 스키마로 쓸 수 없으므로 이름·값 배열로 받는다. 소비자가 `Map`으로 되돌린다.

> [!WARNING]
> **이 응답은 제안일 뿐이다.** Backend의 Tool Gateway가 Registry → OwnershipGuard → Validator → BasisGuard → CapabilityGate를 거쳐 검증·거절한다. AI가 없는 Tool 이름이나 범위 파라미터(`businessId`·`storeId`·`userId`·`scenarioId`·`twinVersion`·`scenarioVersion`)를 넣으면 **버려진다** — 오류로 만들지 않는다.

### 3. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 요청 형식 오류 (필수 필드 누락·모르는 필드·타입 불일치·비 JSON) |
| `422` | `AI_SCHEMA_ERROR` | 구조화 출력 실패 · 모델 응답이 계약과 다른 모양 |
| `429` | `AI_RATE_LIMITED` | LLM 제공자 제한 |
| `503` | `AI_UNAVAILABLE` | LLM 장애 |

---

## [AI-I02] 문장 생성

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 소비 | Simulation (`AI-11`·`AI-06`·`AI-07`) · Financial (`AI-15`·`FIN-I10`) |
| 타임아웃 | 20초 |
| 근거 | `FR-AI-010`, `FR-AI-022`, `NFR-034` |

**`S15P21A308-409`의 `SummaryGenerator`가 부를 계약이다.**

### 1. Request

```
POST /internal/ai/narratives
```

| 필드 | 필수 | 설명 |
|---|---|---|
| purpose | O | `DIAGNOSTICS_SUMMARY` / `CHAT_ANSWER` / `RESULT_EXPLANATION` / `ANOMALY_EXPLANATION` / `SETTLEMENT_ASSUMPTION_REVIEW` |
| question | | 챗봇일 때 사용자 질문 |
| metrics | O | **인용 가능한 확정 수치.** 이 밖의 숫자를 쓰면 폐기된다 |
| metrics[].code / label | O | 지표 코드와 표시 이름 |
| metrics[].value / unit | O | 값과 `KRW` / `PERCENT` / `COUNT` / `DAYS` |
| metrics[].period | | 기준 기간 |
| coverage | | 다루지 못한 범위 (미분류·미대사 건수) |
| sources | | 근거 출처 (`PLAN` / `STORE` / `EXTERNAL`) |
| settlementReview | 정산 설명에서만 필수 | `estimateStatus=ESTIMATED`, `decisionStatus=NONE/CONFIRMED/MODIFIED/DEFERRED`, `dayBasis=CALENDAR_DAYS`, `isMock` |

> **2026-09-14 S15P21A308-239 / BE-008 후속 승인:** `SETTLEMENT_ASSUMPTION_REVIEW`는 Financial이 계산한 현재의 **미확정 추정값**을 설명한다. 다른 purpose의 확정 수치/Twin 규칙은 유지한다. 새 purpose와 settlementReview는 반드시 함께 오며 다른 용도의 문맥 혼입은 400이다. 숫자는 새로 만들지 않고 계약 수수료·확정 입금일·승인 완료로 단정하지 않는다. 기존 사용자 결정은 현재 추정과 별개다. 표본 수, 추정 공제율·범위, 달력일 지연만 집계로 전달하며 원본 거래/거래 ID/소스 ID는 보내지 않는다. 이 용도에서 PERCENT는 소수 첫째 자리로 반올림하지 않고 전달된 정밀도를 유지한다.
>
> 응답은 기존 headline/body/limitations/followUpQuestions 형태다. Financial은 질문까지 수치·날짜·안전 정책을 검증하고 숫자가 없는 확인 질문 하나를 사용한다. 실패한 AI 설명은 표시하지 않고 추정 조회·직접 수정·승인은 유지한다. 신규 모델 또는 쓰기 Tool을 추가하지 않는다. 코드 구현은 기존 REVIEW 계약의 팀 승인을 뜻하지 않는다.

정산 purpose의 숫자 인용은 지표별 문장 전체를 그대로 사용한다. headline은 첫 문장과 일치해야 하고 다른 숫자 문장은 body에 한 문장씩 둔다. `v`는 해당 지표의 정확한 십진 값이며 불필요한 후행 0을 제거한다. 모델은 숫자 없는 해석 한계와 확인 질문을 덧붙인다.

| 지표 | 인용 문장 |
| --- | --- |
| EFFECTIVE_DEDUCTION_RATE | `추정 실효 공제율은 v%입니다.` |
| MIN_DEDUCTION_RATE | `관측 실효 공제율 최솟값은 v%입니다.` |
| MAX_DEDUCTION_RATE | `관측 실효 공제율 최댓값은 v%입니다.` |
| SETTLEMENT_LAG | `추정 입금 지연은 달력일 기준 v일입니다.` |
| SAMPLE_COUNT | `일대일 대응 표본 수는 v건입니다.` |

Financial은 숫자·한글 수치·날짜가 포함된 비일치 문장을 폐기한다. 따라서 최솟값을 대표 공제율로 바꿔 쓰거나 본문에 다른 날짜를 추가할 수 없다. 승인·확정·완료·반영·적용·보장 관련 안내는 고정 서버 notice가 담당하며 AI 문장에서는 부정문도 해당 어휘를 사용하지 않는다. 이는 정산 purpose에만 적용하며 기존 진단/챗봇/결과 설명 형식은 유지한다.

> [!IMPORTANT]
> **Safe Context만 보낸다** (`NFR-034`, `FR-AI-019`). 원문 거래·계좌번호·거래 상대방 실명·CI·Token을 넣지 않는다. 소비자 쪽은 담을 필드가 없는 타입(`SafeContext` record)으로 이 경계를 강제한다.

### 2. Response — 200 OK

| 필드 | 설명 |
|---|---|
| headline | 한 줄 요약 |
| body | 문단 배열 |
| limitations | 해석 한계 문구 |
| followUpQuestions | 이어 물을 만한 질문 (챗봇) 또는 정산 추정 조건 확인 질문 (`FIN-I10`) |
| sections | **이름 붙은 문단.** `purpose=RESULT_EXPLANATION` 에서만 온다 (아래) |

> [!NOTE]
> **`purpose` 에 따라 구조화 출력 스키마가 다르다** (2026-09-10, `S15P21A308-294`).
>
> | purpose | 요구하는 필드 |
> |---|---|
> | `DIAGNOSTICS_SUMMARY` · `CHAT_ANSWER` · `ANOMALY_EXPLANATION` · `SETTLEMENT_ASSUMPTION_REVIEW` | `headline` · `body` · `limitations` · `followUpQuestions` |
> | `RESULT_EXPLANATION` | **`sections`** · `limitations` |
>
> `RESULT_EXPLANATION` 의 `sections` 키는 `when` · `howMuch` · `whatIf` 다 —
> 공개 계약 `AI-06` 이 이 세 문장을 **각각 다른 자리**에 넣기 때문이다.
>
> **`body[]` 로 순서를 맞추지 않는 이유.** `body[0]`=when, `body[1]`=howMuch 로 정하면
> 모델이 문단을 두 개만 주거나 순서를 바꿨을 때 **엉뚱한 자리에 들어가는데도 교차검증은
> 통과한다** — 숫자는 맞기 때문이다. "언제"에 금액 설명이 들어가도 아무도 잡지 못한다.
> 조용히 틀리는 종류라 이름을 붙였다.
>
> 두 스키마를 하나로 합치지 않은 이유: 모든 purpose 에 `sections` 를 요구하면 쓰지도
> 않는 문단을 모델이 매번 만들고, 그 문장까지 교차검증 대상이 되어 폐기 확률만 오른다.
>
> `sections` 의 세 문장도 **전부 교차검증 대상**이다. 하나라도 어긋나면 셋 다 버린다 —
> 한 결과에 대한 하나의 설명이므로 폐기 단위도 전체다.

```json
{
  "sections": {
    "when": "2026년 11월 14일에 잔액이 처음으로 마이너스가 됩니다.",
    "howMuch": "최대 부족액은 1,240,000원입니다.",
    "whatIf": ""
  },
  "limitations": []
}
```

`whatIf` 를 빈 문자열로 두는 것은 정상이다. 개선안은 **다시 계산해야 알 수 있는 값**이라
Engine 근거가 없으면 만들 수 없다 (아래 §3 "예측값을 만들지 않는다").

```json
{
  "headline": "8월은 순현금흐름이 1,240,000원 늘었지만 재료비 비중이 올랐습니다.",
  "body": [
    "매출은 32,400,000원입니다.",
    "재료비 비중은 25.5%입니다."
  ],
  "limitations": ["미분류 거래 3건은 반영되지 않았습니다."],
  "followUpQuestions": ["재료비가 오른 항목을 볼까요?"]
}
```

### 3. 구현이 지켜야 할 것

| 규칙 | 이유 |
|---|---|
| **`metrics`의 값을 그대로 쓴다. 어림하지 않는다** | `약 124만원`처럼 쓰면 교차검증에서 폐기된다. **오탐을 만드는 주된 원인이다** |
| **`metrics`에 없는 숫자를 만들지 않는다** | 소비자가 문장의 모든 숫자를 `metrics`와 대조한다. 하나라도 없으면 **요약 전체가 버려진다** |
| **예측값을 만들지 않는다** | 향후 전망은 `TWIN-05`·`SIM-*` 영역이다 (`FR-AI-010`) |
| **숫자가 최소 하나는 들어가야 한다** | 근거 수치가 없는 문장은 소비자가 폐기한다 |
| **`followUpQuestions`에는 숫자를 넣지 않는다** | 이 값은 교차검증 대상이 아니다 — 진단 요약은 표시하지 않으므로 검증에 넣으면 오탐이 된다. 그래서 소비자는 **숫자가 든 후속 질문을 버린다** |
| **프롬프트와 응답 본문을 로그에 남기지 않는다** | `NFR-034` |

### 4. 소비자의 교차검증 (참고)

AI Service가 알아야 할 것은 아니지만, **왜 위 규칙이 강제인지**를 이해하는 데 필요하다.

소비자는 문장에서 금액·비율·건수·일수를 추출해 `metrics`와 대조한다. 표기 변형(`1,240,000원` = `124만원` = `1억 2000만원`)은 정규화하지만 **값은 관용하지 않는다** — 1원 차이도 폐기다. 불일치가 하나라도 있으면 **문장 전체를 버리고 수치만 표시**한다. 부분 수정하지 않는다 (`FR-AI-010`).

구현: `financial-service`의 `SummaryVerifier` (`S15P21A308-409`).

### 5. 오류

| HTTP | code | 조건 |
|---|---|---|
| `400` | `VALIDATION_ERROR` | 요청 형식 오류 (`metrics` 누락 포함) |
| `422` | `AI_SCHEMA_ERROR` | 구조화 출력 실패 · 모델 응답이 계약과 다른 모양 |
| `429` | `AI_RATE_LIMITED` | LLM 제공자 제한 |
| `503` | `AI_UNAVAILABLE` | LLM 장애·타임아웃 |

**빈 문장을 `200`으로 돌려주지 않는다.** 실패는 실패로 알린다 — 소비자가 빈 문장을 정상으로 오인하면 빈 요약이 사용자에게 나간다.

### 6. 소비자 처리 — `OQ-016` `RESOLVED`

| AI Service 응답 | 사용자 응답 |
|---|---|
| `200` + 검증 통과 | `200` + `VERIFIED` |
| `200` + 검증 실패 | `200` + `DISCARDED` + 수치만 |
| `4xx`·`5xx`·타임아웃 | **`200` + `UNAVAILABLE` + 수치만** |

**AI 실패를 사용자에게 오류로 전달하지 않는다** (`FR-AI-013`). 수치·차트·탭 이동은 계속 동작한다. `503`은 서버가 응답 예산 안에 응답 자체를 만들 수 없을 때만이다.

---

## [AI-I03] 구조화 변환

| 항목 | 내용 |
|---|---|
| 상태 | `REVIEW` |
| 소비 | Simulation (`AI-08` 탐색 전략) |
| 타임아웃 | 10초 |
| 근거 | `FR-AI-004`~`FR-AI-006`, `NFR-013` |

자연어를 Decision Card·제약조건·SearchPolicy로 구조화한다. **`AI-08` 탐색 루프의 매 턴에서 "다음에 무엇을 바꿔볼지"를 받는 데 쓴다.**

### 1. Request

```
POST /internal/ai/structures
```

| 필드 | 필수 | 설명 |
|---|---|---|
| target | O | `SEARCH_POLICY` / `CONSTRAINT` / `NEXT_MOVE` |
| text | | 자연어 입력 (사용자 계획 등) |
| currentState | | 현재 카드·제약·직전 Simulation 결과 요약 |
| bounds | O | **허용 범위.** Backend가 정한다 |

> [!IMPORTANT]
> **`bounds`를 AI가 정하지 않는다.** 탐색 후보 상한(기본 100 / 하드 1,000, `NFR-013`), 변경 가능 변수, 잠긴 카드는 Backend 판정이다 (제1원칙). AI는 그 범위 안에서 무엇을 시도할지만 고른다.

### 2. Response — 200 OK

| 필드 | 설명 |
|---|---|
| structured | 구조화 결과. `target`에 따라 형태가 다르다 |
| exhausted | 더 시도할 것이 없다고 판단했는지 |
| confidence | 확신도 |

**`exhausted=true`여도 루프를 끝내는 것은 Backend다.** AI의 판단은 힌트이고, 상한·중단 조건은 Job 워커가 관리한다.

### 3. 오류

`AI-I01`과 같다.

---

## 공통 — 오류 봉투와 경계 (`S15P21A308-341`)

세 엔드포인트가 같은 규칙을 쓴다.

### 응답 형태

```json
{ "code": "VALIDATION_ERROR", "message": "요청 형식이 올바르지 않습니다." }
```

**`code`와 `message`만 담는다.** `detail` 배열·`input`·`loc`·예외 문자열을 넣지 않는다.

> [!IMPORTANT]
> **거절하는 것만으로 부족하다.** FastAPI 기본 검증 핸들러는 거절하면서 **입력값을 응답에 되비친다** — `{"type":"extra_forbidden","loc":["body","rawAccount"],"input":"<원문 그대로>"}`. 모르는 필드에 계좌번호가 실려 오면 그 값이 오류 본문으로 돌아와 호출자의 로그에 남는다 (`NFR-034`·`NFR-006`·`FR-AI-019`).
>
> 그래서 기본 핸들러를 쓰지 않고 `app/main.py`에서 갈아끼운다. 어느 필드가 틀렸는지는 **로그에만, 값은 빼고** 남긴다.

### 입력 오류와 출력 오류를 나눈다

| 무엇이 잘못됐나 | HTTP | code |
|---|---|---|
| 요청 형식 — 필수 필드 누락·모르는 필드·타입 불일치·비 JSON | `400` | `VALIDATION_ERROR` |
| **모델 출력** — 계약과 다른 모양·타입, 응답 모델 검증 실패 | `422` | `AI_SCHEMA_ERROR` |
| 제공자 사용량 제한 | `429` | `AI_RATE_LIMITED` |
| 제공자 장애·타임아웃·키 미설정 | `503` | `AI_UNAVAILABLE` |

**둘을 같은 코드로 두지 않는 이유**: 소비자가 "내가 잘못 보냈다"와 "모델이 이상하게 답했다"를 구분해야 한다. 전자는 재시도해도 소용없고, 후자는 재생성 대상이다. 이전에는 모델이 `{"headline": []}`처럼 잘못된 타입을 주면 **미처리 `500`**이 나갔고, 소비자가 그것을 제공자 장애로 읽어 `AI_UNAVAILABLE` 경로를 탔다.

**모든 예외를 잡는 핸들러는 만들지 않는다.** 그러면 진짜 버그가 `422`로 위장돼 조용히 넘어간다. Pydantic 검증 오류만 잡는다.

### 자유 텍스트 처리 (`S15P21A308-341` 2차)

`question` 과 `history[].content` 는 **선언된 자유 문자열**이다. 계약에 계좌번호 필드가 없다는 사실이 사용자가 질문에 계좌번호를 쓰지 않는다는 뜻은 아니다 — `extra="forbid"` 는 *모르는 필드*만 막는다.

**외부 제공자로 나가기 전에 지운다** (`app/llm/redaction.py`). 프롬프트를 조립하는 지점 한 곳에서 적용하므로 세 엔드포인트 모두에 걸린다.

| 지우는 것 | 방식 |
|---|---|
| 이메일 · 휴대전화(국내·`+82`) · 주민등록번호 | 형태로 탐지 |
| JWT(`eyJ…`) · `Bearer …` · `Authorization: …` · `sk-…`/`api_key-…` · 문장 속 비밀번호 | 형태로 탐지 |
| 계좌번호 | **문맥어(계좌·입금·출금·이체·송금)가 가까이 있을 때만.** 번호만 가리고 문맥어는 남긴다 |

| 보존하는 것 | 왜 |
|---|---|
| 금액 `1,240,000원` · `-800000` | **교차검증(`FR-AI-010`)의 기준값**이다. 훼손하면 모델이 맞게 말한 문장이 폐기된다 |
| 기간 `2026-09-10` · `2026-09` | 같은 이유. `asOf` 가 지워지면 모델이 연도를 찍는다 |
| 비율 `25.5%` · 건수 `3건` · metric code `SALES_2026_08` | 같은 이유 |

> [!WARNING]
> **부분 방어다. 정규식이 모든 개인정보를 검출한다고 주장하지 않는다.**
>
> - 이름·주소처럼 **형태가 없는 것**은 잡지 못한다.
> - 문맥어 없는 계좌번호(`매출이 1102345678 원이야`)는 **일부러 건드리지 않는다.** 숫자열만으로는 금액과 구분되지 않아, 잡으려 들면 금액을 지운다 — 오탐을 줄이는 대신 미탐을 받아들인 선택이다.
>
> 근본 방어는 **Safe Context 설계**다 — 구조화된 수치만 보내고 자유 텍스트를 최소화하는 것. 이 규칙은 자유 텍스트 경로의 보조 장치다.

**Java 쪽에서 막지 않는 이유**: 모든 외부 호출이 AI Service 를 지나므로 여기가 단일 관문이다. 소비자는 클라이언트가 3종(`AiServiceAnswerPlanner`·`AiServiceAnswerNarrator`·`AiServiceSummaryGenerator`)이고 두 서비스에 복제돼 있어 동기화 지점이 늘어난다. 그리고 실제 위험 경계는 외부 제공자다 — AI Service 는 private 네트워크 안이고 공개 포트가 없다. **그 전제가 깨지면**(AI Service 가 공개 포트를 갖거나 다른 호스트로 분리되면) 송신 측에도 같은 규칙을 넣는다.

---

## 공통 — 이 서비스가 절대 하지 않는 것

- **금융 숫자를 계산하거나 수정하지 않는다** (CLAUDE.md §7)
- **DB에 직접 접근하지 않는다.** 스키마도 DB 계정도 없다 (`03-roles.sh`의 계정 4개)
- **Tool Gateway를 호출하지 않는다**
- **대화 내역을 저장하지 않는다** (`FR-AI-021`, `OQ-011`)
- **Kafka Producer·Consumer를 갖지 않는다**
