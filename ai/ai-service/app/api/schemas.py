"""`AI-I01`~`AI-I03` 요청·응답 모델 (`docs/api-spec/internal/ai.md`).

**`SafeContext` 밖의 것을 받을 필드를 두지 않는다** (`NFR-034`, `FR-AI-019`).
원문 거래·계좌번호·거래 상대방 실명을 담을 자리가 없으면 실수로 받을 수도 없다.
"""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field

MetricUnit = Literal["KRW", "PERCENT", "COUNT", "DAYS"]

Purpose = Literal[
    "DIAGNOSTICS_SUMMARY",
    "CHAT_ANSWER",
    "RESULT_EXPLANATION",
    "ANOMALY_EXPLANATION",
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


class NarrativeRequest(Strict):
    purpose: Purpose
    question: str | None = None
    metrics: list[Metric] = Field(min_length=1)
    coverage: Coverage | None = None
    sources: list[Literal["PLAN", "STORE", "EXTERNAL"]] = Field(default_factory=list)


class NarrativeResponse(Strict):
    headline: str
    body: list[str] = Field(default_factory=list)
    limitations: list[str] = Field(default_factory=list)
    followUpQuestions: list[str] = Field(default_factory=list)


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
