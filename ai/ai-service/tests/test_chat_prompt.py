"""챗봇 답변 프롬프트가 무엇을 싣는지 고정한다 (`S15P21A308-451`).

여기 있는 지시가 빠졌을 때 실제로 나온 답변을 각 테스트에 적어 둔다. 프롬프트는
눈으로 봐서는 무엇이 빠졌는지 알 수 없고, 빠져도 조용히 나쁜 답변이 나올 뿐이다.
"""

from app.llm.prompts import (
    EXPLANATION_SCHEMA,
    NARRATIVE_SCHEMA,
    narrative_schema,
    narrative_user_message,
)

METRICS = [
    {"code": "SALES_2026_08", "label": "2026-08 매출", "value": 34_600_000, "unit": "KRW"},
]


class TestReferenceDate:
    """'저번 달' 을 풀려면 오늘이 며칠인지 알아야 한다."""

    def test_chat_prompt_states_today(self):
        # 없을 때: "저번달 매출에 대한 정보는 없습니다. ... 2026-08 매출은
        # 34,600,000원입니다." — 없다고 해 놓고 바로 그 값을 인용했다.
        prompt = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "저번달 매출은?",
            "metrics": METRICS,
            "today": "2026-09-17",
        })
        assert "2026-09-17" in prompt
        assert "저번 달" in prompt

    def test_today_defaults_to_server_date(self):
        # 호출자가 주지 않아도 기준일이 빠지지 않는다.
        prompt = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "저번달 매출은?",
            "metrics": METRICS,
        })
        assert "오늘 날짜:" in prompt

    def test_other_purposes_do_not_get_it(self):
        # 진단 요약은 대상 월이 이미 정해져 있다. 기준일을 더하면 모델이
        # 그 날짜를 문장에 쓰고 교차검증에서 폐기된다.
        prompt = narrative_user_message({
            "purpose": "DIAGNOSTICS_SUMMARY",
            "metrics": METRICS,
        })
        assert "오늘 날짜:" not in prompt


class TestNoIrrelevantMetrics:
    """질문에 답할 수치가 없을 때 다른 지표로 문단을 채우지 않는다."""

    def test_guide_forbids_substituting_other_metrics(self):
        # 없을 때: "재작년 7월매출은?" → "현재 현금 잔액은 18,400,000원입니다."
        prompt = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "재작년 7월 매출은?",
            "metrics": METRICS,
        })
        assert "대신 채우지 마십시오" in prompt

    def test_no_data_answer_carries_no_digits(self):
        # 확정 시점이 없으면 문장의 모든 날짜가 검증 실패다. "2024년 7월 자료가
        # 없습니다" 가 통째로 폐기돼 사용자에게는 답이 사라진 것으로 보였다.
        prompt = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "재작년 7월 매출은?",
            "metrics": METRICS,
        })
        assert "숫자와 날짜를 전혀 쓰지 마십시오" in prompt

    def test_guide_forbids_denying_given_metrics(self):
        # 반대 실수: 안전마진을 다 받고서 "구체적인 수치는 제공되지 않았습니다".
        prompt = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "계획대로 가면 안전해?",
            "metrics": METRICS,
        })
        assert "'제공되지 않았다'" in prompt

    def test_headline_does_not_force_a_citation(self):
        # "최소 하나 인용한다" 였던 자리. 그 지시가 답할 수치가 없을 때도
        # 인용을 강제해 아무 지표나 끌어오게 만들었다.
        headline = NARRATIVE_SCHEMA["properties"]["headline"]["description"]
        assert "최소 하나" not in headline
        assert "다른 지표를 대신 인용하지 않는다" in headline


class TestLimitationsAreAboutData:
    """`limitations` 는 화면에 그대로 나간다. 프롬프트 규칙이 새면 사용자가 본다."""

    def test_narrative_schema_forbids_copying_rules(self):
        description = NARRATIVE_SCHEMA["properties"]["limitations"]["description"]
        assert "옮겨 적지 않는다" in description
        assert "일반론" in description

    def test_explanation_schema_forbids_copying_rules(self):
        # AI-06 에서 실제로 두 번 새어 나왔다:
        # "확정 수치·시점에 없는 숫자와 날짜를 만들지 마라."
        description = EXPLANATION_SCHEMA["properties"]["limitations"]["description"]
        assert "옮겨 적지 않는다" in description

    def test_result_explanation_uses_explanation_schema(self):
        assert narrative_schema("RESULT_EXPLANATION") is EXPLANATION_SCHEMA
