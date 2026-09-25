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


class TestDemoUpgradeGuides:
    """Spec 2026-09-26 C1·C2·C4 — 계획 위험·알림·매출 구분."""

    def _prompt(self, metrics):
        return narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "계획대로 가면 안전해?",
            "metrics": metrics,
            "today": "2026-09-26",
        })

    def test_verdict_is_shown_by_label_not_by_number(self):
        # 값(순서 번호)을 보여 주면 "위험 판정 2건" 이 나온다.
        prompt = self._prompt([{
            "code": "PLAN_RISK_VERDICT", "label": "계획 위험 판정: 잔액 부족",
            "value": 2, "unit": "COUNT",
        }])
        line = next(l for l in prompt.splitlines() if "PLAN_RISK_VERDICT]" in l)
        assert "잔액 부족" in line
        assert "2건" not in line
        assert "숫자로 적지 마십시오" in line

    def test_tightest_month_guide(self):
        prompt = self._prompt([{
            "code": "PLAN_TIGHTEST_MONTH_END_BALANCE", "label": "가장 빠듯한 달(2027-03) 월말 잔액",
            "value": 21_034_500, "unit": "KRW",
        }])
        assert "가장 빠듯해요" in prompt
        assert "21,034,500원 [PLAN_TIGHTEST_MONTH_END_BALANCE]" in prompt

    def test_alert_and_sales_basis_guides(self):
        prompt = self._prompt(METRICS)
        assert "ALERT_" in prompt
        assert "원인을 단정하지 말고" in prompt
        assert "'매출(POS 기준)'" in prompt and "'입금 기준'" in prompt

    def test_tool_plan_routes_alert_questions(self):
        from app.llm.prompts import TOOL_PLAN_SYSTEM
        assert "어제 매출 왜 줄었어?" in TOOL_PLAN_SYSTEM
        assert "ALERT_READ" in TOOL_PLAN_SYSTEM


class TestLimitationsAreAboutData:
    """`limitations` 는 화면에 그대로 나간다. 프롬프트 규칙이 새면 사용자가 본다."""

    def test_narrative_schema_forbids_copying_rules(self):
        description = NARRATIVE_SCHEMA["properties"]["limitations"]["description"]
        assert "옮겨 적지 않는다" in description
        assert "일반론" in description

    def test_explanation_schema_defines_the_field_by_its_reader(self):
        """금지 목록이 아니라 "누가 읽는 문장인가" 로 정의한다 (S15P21A308-456).

        "옮겨 적지 마라" 를 넣었더니 표현만 바꿔서 왔다 — 금지형 대신 자기 행동
        보고("계산된 수치 외의 숫자를 사용하지 않았습니다") 로. 금지 목록을
        늘리는 싸움이라 정의를 바꿨다.
        """
        description = EXPLANATION_SCHEMA["properties"]["limitations"]["description"]
        assert "사장님이 읽고 판단에 쓰는 문장" in description
        assert "네 행동을 보고하는 문장" in description

    def test_result_explanation_uses_explanation_schema(self):
        assert narrative_schema("RESULT_EXPLANATION") is EXPLANATION_SCHEMA


# ── 대화 답변 (S15P21A308-453) ────────────────────────────────

from app.llm.prompts import CONVERSATIONAL_SCHEMA, narrative_schema  # noqa: E402


class TestConversationalPrompt:
    """인사·능력 안내. 수치를 싣지 않고, 무엇을 말할지는 서버가 준다."""

    PAYLOAD = {
        "purpose": "CHAT_CAPABILITY",
        "question": "뭘 도와줄 수 있어?",
        "answerable": ["내 가게의 매출·재료비"],
        "unavailable": ["동네 평균 비교 — 지금은 외부 자료를 쓸 수 없습니다"],
        "suggestedQuestions": ["최근 3개월 순현금흐름은 어때?"],
    }

    def test_lists_what_the_server_says_is_possible(self):
        prompt = narrative_user_message(self.PAYLOAD)
        assert "지금 답할 수 있는 것:" in prompt
        assert "내 가게의 매출·재료비" in prompt

    def test_explains_what_is_blocked(self):
        prompt = narrative_user_message(self.PAYLOAD)
        assert "지금 쓸 수 없는 근거" in prompt
        assert "외부 자료를 쓸 수 없습니다" in prompt

    def test_carries_suggested_questions_verbatim(self):
        prompt = narrative_user_message(self.PAYLOAD)
        assert "최근 3개월 순현금흐름은 어때?" in prompt

    def test_never_asks_for_metrics(self):
        # 수치를 실을 자리가 없다. 있으면 모델이 인용하고, 그 숫자는 조회된 적이 없다.
        prompt = narrative_user_message(self.PAYLOAD)
        assert "인용 가능한 수치" not in prompt

    def test_forbids_digits(self):
        prompt = narrative_user_message(self.PAYLOAD)
        assert "숫자와 날짜를 쓰지 마십시오" in prompt

    def test_forbids_inventing_features(self):
        # 능력 안내는 목록을 사실로 못 박는다.
        assert "적힌 것만 말하십시오" in narrative_user_message(self.PAYLOAD)
        # 인사는 목록 밖 기능을 금지한다.
        assert "지어내지 마십시오" in narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK"})

    def test_small_talk_greets_then_guides(self):
        prompt = narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK", "intent": "GREETING"})
        assert "만날 때 하는 인사" in prompt
        assert "지금 답할 수 있는 것:" in prompt

    def test_farewell_must_not_say_hello(self):
        # "ㅂㅇ" 에 "안녕하세요" 로 답하던 자리다 (S15P21A308-454).
        prompt = narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK", "intent": "FAREWELL"})
        assert "'안녕하세요' 로 답하지 마십시오" in prompt
        assert "배웅" in prompt

    def test_complaint_apologises_instead_of_cheering(self):
        prompt = narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK", "intent": "COMPLAINT"})
        assert "응원하지 마십시오" in prompt
        assert "사과" in prompt

    def test_backchannel_does_not_greet(self):
        # "오호라" 에 "안녕하세요" 가 나왔다. 이미 대화 중이다.
        prompt = narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK", "intent": "BACKCHANNEL"})
        assert "인사하지 마십시오" in prompt

    def test_tone_is_restrained(self):
        # "열심히 하시는 모습이 정말 멋집니다" 까지 나왔다. 금융 도구다.
        prompt = narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK", "intent": "GREETING"})
        assert "응원·덕담·감탄을 하지 마십시오" in prompt
        assert "한두 문장으로 끝내십시오" in prompt

    def test_unknown_intent_is_ignored_not_fatal(self):
        # 새 종류가 생겨도 프롬프트가 깨지지 않는다.
        prompt = narrative_user_message(
            {**self.PAYLOAD, "purpose": "CHAT_SMALL_TALK", "intent": "NOPE"})
        assert "지금 답할 수 있는 것:" in prompt

    def test_nothing_answerable_is_said_plainly(self):
        prompt = narrative_user_message({**self.PAYLOAD, "answerable": []})
        assert "없습니다" in prompt

    def test_uses_the_conversational_schema(self):
        assert narrative_schema("CHAT_SMALL_TALK") is CONVERSATIONAL_SCHEMA
        assert narrative_schema("CHAT_CAPABILITY") is CONVERSATIONAL_SCHEMA

    def test_schema_has_no_limitations(self):
        # 인용한 자료가 없으니 자료의 한계도 없다. 요구하면 모델이 빈칸을
        # 자기 지시문으로 채운다 (S15P21A308-451 에서 겪었다).
        assert "limitations" not in CONVERSATIONAL_SCHEMA["properties"]


class TestIntentClassification:
    """애매하면 DATA 로 기울인다 — 분류 오류의 손해가 비대칭이다."""

    def test_tool_plan_schema_offers_intent(self):
        from app.llm.prompts import TOOL_PLAN_SCHEMA

        kinds = TOOL_PLAN_SCHEMA["properties"]["intent"]["enum"]
        assert kinds[0] == "DATA", "기본값이 맨 앞이다"
        # 잡담을 종류별로 나눈다 (S15P21A308-454). 한 종류로 뭉치면 "ㅂㅇ"(작별)에
        # "안녕하세요" 로 답하고 불만과 맞장구를 구분하지 못한다.
        assert {"GREETING", "FAREWELL", "THANKS", "BACKCHANNEL",
                "COMPLAINT", "IDENTITY", "CHITCHAT"} <= set(kinds)

    def test_prompt_separates_hello_from_goodbye(self):
        from app.llm.prompts import TOOL_PLAN_SYSTEM

        assert "ㅎㅇ" in TOOL_PLAN_SYSTEM and "ㅂㅇ" in TOOL_PLAN_SYSTEM

    def test_prompt_tells_the_model_to_read_history_first(self):
        # "그게 몇월인데" 가 인사로 분류돼 대화가 끊겼다.
        from app.llm.prompts import TOOL_PLAN_SYSTEM

        assert "이전 대화를 먼저 보십시오" in TOOL_PLAN_SYSTEM
        assert "그게 몇월인데" in TOOL_PLAN_SYSTEM

    def test_tool_plan_prompt_leans_to_data(self):
        from app.llm.prompts import TOOL_PLAN_SYSTEM

        assert "애매하면 DATA를 고르십시오" in TOOL_PLAN_SYSTEM
        # 판단을 요구하는 질문은 수치가 필요하다.
        assert "이번 달 괜찮아?" in TOOL_PLAN_SYSTEM


class TestStrictSchemaInvariant:
    """strict 구조화 출력의 규칙을 테스트로 고정한다.

    `additionalProperties: false` 인 객체는 **모든 속성이 required** 여야 한다.
    하나라도 빠지면 LLM 호출이 422 로 떨어지고, 그러면 챗봇이 질문 종류와
    상관없이 전부 "지금은 답변을 만들 수 없습니다" 가 된다 — 실제로 그랬다.
    스키마를 눈으로 봐서는 알 수 없는 종류의 실수다.
    """

    def _check(self, node, path="root"):
        if not isinstance(node, dict):
            return
        if node.get("type") == "object" and node.get("additionalProperties") is False:
            properties = set(node.get("properties", {}))
            required = set(node.get("required", []))
            assert properties == required, (
                f"{path}: required 와 properties 가 다르다. "
                f"빠진 것={sorted(properties - required)}"
            )
        for key, child in (node.get("properties") or {}).items():
            self._check(child, f"{path}.{key}")
        if "items" in node:
            self._check(node["items"], f"{path}[]")

    def test_every_strict_object_requires_all_properties(self):
        from app.llm import prompts

        for name in dir(prompts):
            if not name.endswith("_SCHEMA"):
                continue
            self._check(getattr(prompts, name), name)


class TestWhatIf:
    """말로 하는 시뮬레이션 (Spec 2026-09-26-ai-chat-demo-upgrade §E)."""

    WHAT_IF_METRICS = [
        {"code": "WHAT_IF_PLAN_MIN_BALANCE", "label": "이 계획대로면 가장 낮은 월말 잔액",
         "value": 24_300_000, "unit": "KRW"},
        {"code": "WHAT_IF_ENDING_GAP", "label": "1년 뒤 지금 그대로보다 적게 남는 돈",
         "value": 9_000_000, "unit": "KRW"},
    ]

    def test_planner_picks_what_if_for_hypotheticals(self):
        from app.llm.prompts import TOOL_PLAN_SYSTEM

        assert "WHAT_IF_SIMULATE" in TOOL_PLAN_SYSTEM
        assert "~해도 괜찮을까?" in TOOL_PLAN_SYSTEM
        # 금액을 지어내지 않는다. 서버가 되묻는다.
        assert "말하지 않았으면 amount를 넣지 마십시오" in TOOL_PLAN_SYSTEM
        # 저장한 계획의 결과 질문은 가정 질문이 아니다.
        assert "저장한 계획대로 가면?" in TOOL_PLAN_SYSTEM

    def test_narrative_gets_what_if_guide_only_with_what_if_metrics(self):
        prompt = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "12월에 알바 한 명 더 뽑으면?",
            "metrics": self.WHAT_IF_METRICS,
        })
        assert "가정 계산" in prompt
        assert "2~3문장" in prompt
        assert "직접 계산하지 마십시오" in prompt
        assert "저장했다" in prompt
        assert "24,300,000원" in prompt

        plain = narrative_user_message({
            "purpose": "CHAT_ANSWER",
            "question": "8월 매출은?",
            "metrics": METRICS,
        })
        assert "가정 계산" not in plain
