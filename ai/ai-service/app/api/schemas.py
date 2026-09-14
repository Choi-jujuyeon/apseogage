"""`AI-I01`~`AI-I03` 요청·응답 모델 (`docs/api-spec/internal/ai.md`).

**`SafeContext` 밖의 것을 받을 필드를 두지 않는다** (`NFR-034`, `FR-AI-019`).
원문 거래·계좌번호·거래 상대방 실명을 담을 자리가 없으면 실수로 받을 수도 없다.
"""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, model_validator

MetricUnit = Literal["KRW", "PERCENT", "COUNT", "DAYS"]

Purpose = Literal[
    "DIAGNOSTICS_SUMMARY",
    "CHAT_ANSWER",
    "RESULT_EXPLANATION",
    "ANOMALY_EXPLANATION",
    "SETTLEMENT_ASSUMPTION_REVIEW",
]


class Strict(BaseModel):
    """모르는 필드를 거절한다.

    소비자가 규약 밖의 값을 보내면 조용히 무시되는 대신 `400` 이 난다 —
    특히 원문 거래 같은 것을 실수로 실어 보내는 것을 막는다.
    """

    model_config = ConfigDict(extra="forbid")


class Period(Strict):
    from_: str = Field(alias="from")
    to: str

    model_config = ConfigDict(extra="forbid", populate_by_name=True)


class Metric(Strict):
    """인용 가능한 확정 수치. **이 밖의 숫자를 쓰면 소비자가 폐기한다.**"""

    code: str
    label: str
    value: float
    unit: MetricUnit = "KRW"
    period: Period | None = None


class Coverage(Strict):
    unclassifiedTransactionCount: int = 0
    unmatchedSettlementCount: int = 0


# ─────────────────────────────────────────────────────────────
# AI-I02 문장 생성
# ─────────────────────────────────────────────────────────────


class SettlementReview(Strict):
    """BE-008: 계산된 추정과 사용자 승인 상태는 서로 다르다. 원본 거래는 받지 않는다."""

    estimateStatus: Literal["ESTIMATED"]
    decisionStatus: Literal["NONE", "CONFIRMED", "MODIFIED", "DEFERRED"]
    dayBasis: Literal["CALENDAR_DAYS"]
    isMock: bool


class NarrativeRequest(Strict):
    purpose: Purpose
    question: str | None = None
    metrics: list[Metric] = Field(min_length=1)
    coverage: Coverage | None = None
    sources: list[Literal["PLAN", "STORE", "EXTERNAL"]] = Field(default_factory=list)
    settlementReview: SettlementReview | None = None

    @model_validator(mode="after")
    def _settlement_context_matches_purpose(self) -> "NarrativeRequest":
        if (self.purpose == "SETTLEMENT_ASSUMPTION_REVIEW") != (self.settlementReview is not None):
            raise ValueError("정산 설명 용도와 정산 상태 문맥은 함께 지정해야 한다")
        return self


class NarrativeResponse(Strict):
    """문장 생성 결과.

    `headline` + `body` 는 **순서만 있는** 문단이다. 소비자가 통째로 표시하는
    진단 요약·챗봇에는 그것으로 충분하다.

    `sections` 는 **이름 붙은** 문단이다. `AI-06`(시뮬레이션 결과 설명)처럼 소비자가
    문단을 각각 다른 자리에 넣어야 하는 계약에서 쓴다. 순서로 맞추면 모델이 문단
    개수를 바꿨을 때 **엉뚱한 자리에 들어가는데도 교차검증은 통과한다** — 숫자는
    맞으니까. 조용히 틀리는 종류라 이름을 붙인다.

    `headline` 에 기본값을 준 이유: `RESULT_EXPLANATION` 스키마는 `sections` 만
    요구하므로 이 필드가 오지 않는다.
    """

    headline: str = ""
    body: list[str] = Field(default_factory=list)
    limitations: list[str] = Field(default_factory=list)
    followUpQuestions: list[str] = Field(default_factory=list)
    sections: dict[str, str] = Field(default_factory=dict)

    @model_validator(mode="after")
    def _requires_headline_or_sections(self) -> "NarrativeResponse":
        """둘 중 하나는 **와야** 한다.

        `headline` 에 기본값을 준 탓에 "필수 키가 통째로 빠진 응답"이 조용히
        통과할 뻔했다 — `{"body": ["x"]}` 가 그렇다. 기본값은 `sections` 만
        요구하는 `RESULT_EXPLANATION` 을 위한 것이지, 키를 빼도 된다는 뜻이 아니다.

        `model_fields_set` 으로 **주어졌는지**를 본다. 빈 문자열로 온 것과
        아예 안 온 것은 다르다 — 전자는 모델이 비운 것이고 `is_blank()` 가 잡는다.
        """
        if "headline" not in self.model_fields_set and not self.sections:
            raise ValueError("headline 또는 sections 중 하나는 있어야 한다")
        return self

    def is_blank(self) -> bool:
        """스키마는 지켰지만 내용이 없는가.

        안전 필터가 응답을 비우거나 구조화 출력이 빈 문자열로 채워지는 경우가 있다.
        통과시키면 빈 문장이 소비자에게 `VERIFIED` 로 나간다.
        """
        return not (
            self.headline.strip()
            or any(b.strip() for b in self.body)
            or any(v.strip() for v in self.sections.values())
        )


# ─────────────────────────────────────────────────────────────
# AI-I01 Tool 선택 제안
# ─────────────────────────────────────────────────────────────


class ToolParameterSpec(Strict):
    name: str
    type: str = "string"
    required: bool = False


class AvailableTool(Strict):
    code: str
    description: str = ""
    parameters: list[ToolParameterSpec] = Field(default_factory=list)


class HistoryTurn(Strict):
    role: Literal["USER", "ASSISTANT"]
    content: str


class ToolPlanRequest(Strict):
    question: str

    # 요청 기준일 (`YYYY-MM-DD`, KST). **모델은 오늘이 언제인지 모른다.**
    # 없으면 학습 시점의 연도를 찍어 엉뚱한 기간을 조회한다.
    asOf: str

    # 화면 세션의 이전 대화. **서버에 저장하지 않는다** (`FR-AI-021`, `OQ-011`).
    history: list[HistoryTurn] = Field(default_factory=list, max_length=10)

    # 요청마다 소비자가 넣는다. AI Service 는 Tool 목록을 갖지 않는다 —
    # 갖고 있으면 Allowlist 가 두 곳에 생기고 어긋난다.
    availableTools: list[AvailableTool] = Field(min_length=1)


class NameValue(Strict):
    name: str
    value: str


class ToolCallSuggestion(Strict):
    code: str
    parameters: list[NameValue] = Field(default_factory=list)
    reason: str = ""


class ToolPlanResponse(Strict):
    toolCalls: list[ToolCallSuggestion] = Field(default_factory=list)
    answerableWithoutTools: bool = False
    outOfScope: bool = False


# ─────────────────────────────────────────────────────────────
# AI-I03 구조화 변환
# ─────────────────────────────────────────────────────────────


class StructureRequest(Strict):
    target: Literal["SEARCH_POLICY", "CONSTRAINT", "NEXT_MOVE"]
    text: str | None = None
    currentState: list[NameValue] = Field(default_factory=list)

    # 허용 범위는 Backend 가 정한다 (제1원칙, `NFR-013`).
    bounds: list[NameValue] = Field(min_length=1)


class StructureResponse(Strict):
    structured: list[NameValue] = Field(default_factory=list)
    exhausted: bool = False
    confidence: float = 0.0


class ErrorResponse(Strict):
    """공개 API 와 같은 형태 (`common.md` §8·§13.4)."""

    code: str
    message: str
