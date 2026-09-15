"""`AI-I04` 탐색공간 축소 계약 검증 (Spec 2026-09-14-ai003-track-b-search-reduction).

**실제 LLM 을 부르지 않는다** — `test_internal_ai.py`와 같은 방식으로
`StructuredLlm` 을 의존성 오버라이드로 바꾼다.
"""

from __future__ import annotations

import pytest
from fastapi.testclient import TestClient

from app.api.routes import llm
from app.llm.client import LlmSchemaError, LlmUnavailable
from app.main import app

client = TestClient(app)


class SequencedLlm:
    """호출마다 미리 정해둔 결과나 예외를 순서대로 돌려준다.

    여러 라운드를 흉내 내려면 라운드마다 다른 응답이 필요하다 — `FakeLlm`(단일
    응답)로는 표현할 수 없다.
    """

    def __init__(self, responses: list):
        self._responses = list(responses)
        self.calls: list[dict] = []

    async def complete(self, *, system, user, schema_name, schema, temperature=None, timeout=None):
        self.calls.append(
            {"system": system, "user": user, "temperature": temperature, "timeout": timeout})
        if not self._responses:
            raise AssertionError("응답을 더 요청했지만 준비된 것이 없다")
        item = self._responses.pop(0)
        if isinstance(item, Exception):
            raise item
        return item


def use(fake: SequencedLlm):
    app.dependency_overrides[llm] = lambda: fake
    return fake


@pytest.fixture(autouse=True)
def _clear_overrides():
    yield
    app.dependency_overrides.clear()


def card(card_id: str, months: list[tuple[str, int]], locked: bool = False) -> dict:
    return {
        "cardId": card_id,
        "locked": locked,
        "months": [{"month": m, "score": s} for m, s in months],
    }


def base_request(**overrides) -> dict:
    request = {
        "currentN": 600,
        "targetN": 200,
        "floorN": 20,
        "operatingPolicy": "KEEP_RESERVE",
        "cards": [
            card("card_a", [("2026-10", 90), ("2026-11", 60), ("2026-12", 30),
                             ("2027-01", 20), ("2027-02", 10), ("2027-03", 5)]),
            card("card_b", [("2026-10", 80), ("2026-11", 40), ("2026-12", 20),
                             ("2027-01", 10), ("2027-02", 5)]),
            card("card_c", [("2026-10", 70), ("2026-11", 30)]),
        ],
        "maxRounds": 3,
    }
    request.update(overrides)
    return request


def reduce_to(card_id: str, months: list[str]) -> dict:
    return {"cardId": card_id, "months": months}


class TestSuccessFlow:
    def test_reaches_target_in_one_round(self):
        """currentN=6*5*2=60... 목표를 600 으로 낮게 잡을 필요는 없다.

        3*3*2=18 <= 200 이 되도록 한 라운드 제안을 준다.
        """
        proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        use(SequencedLlm([proposal]))
        res = client.post("/internal/ai/search-reductions", json=base_request())

        assert res.status_code == 200
        body = res.json()
        assert body["stopReason"] == "TARGET_REACHED"
        assert body["targetReached"] is True
        assert body["rounds"] == 1

    def test_result_n_matches_actual_product(self):
        """`resultN`은 서버가 곱셈으로 구한 값이다 — LLM 이 다른 수를 말해도 무시된다."""
        proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11"]),
                reduce_to("card_b", ["2026-10", "2026-11"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        use(SequencedLlm([proposal]))
        res = client.post("/internal/ai/search-reductions", json=base_request())

        assert res.status_code == 200
        body = res.json()
        assert body["resultN"] == 2 * 2 * 2
        product = 1
        for c in body["reducedCards"]:
            product *= len(c["months"])
        assert body["resultN"] == product

    def test_deterministic_with_same_stub(self):
        """같은 스텁으로 두 번 호출하면 완전히 같은 응답이 나온다 (NFR-002)."""
        proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        use(SequencedLlm([proposal]))
        first = client.post("/internal/ai/search-reductions", json=base_request())
        use(SequencedLlm([proposal]))
        second = client.post("/internal/ai/search-reductions", json=base_request())

        assert first.json() == second.json()

    def test_calls_are_temperature_zero(self):
        """재현성을 위해 이 호출은 항상 temperature=0 이다."""
        proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        fake = use(SequencedLlm([proposal]))
        client.post("/internal/ai/search-reductions", json=base_request())

        assert fake.calls[0]["temperature"] == 0.0

    def test_each_round_is_capped_by_remaining_budget(self):
        """호출마다 **남은 예산**을 상한으로 넘긴다.

        이게 없으면 설정값(`LLM_TIMEOUT_SECONDS` 기본 20초)짜리 호출 하나가 AI 예산
        20초를 통째로 넘겨, 소비자(25초)가 먼저 끊고 이미 줄여둔 결과까지 버린다.
        """
        partial = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12", "2027-01"]),
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12", "2027-01"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        second = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11"]),
                reduce_to("card_b", ["2026-10", "2026-11"]),
                reduce_to("card_c", ["2026-10"]),
            ]
        }
        fake = use(SequencedLlm([partial, second]))
        client.post("/internal/ai/search-reductions", json=base_request(targetN=5, floorN=1))

        assert len(fake.calls) >= 2
        for call in fake.calls:
            # 예산(20초) 안이어야 하고, 양수여야 한다.
            assert 0 < call["timeout"] <= 20.0
        # 뒤 라운드일수록 남은 예산이 줄어든다.
        assert fake.calls[1]["timeout"] <= fake.calls[0]["timeout"]


class TestFailureFlow:
    def test_out_of_bounds_month_reverts_round(self):
        """원본에 없는 월을 제안하면 그 라운드는 버려지고 직전 상태가 유지된다."""
        bad_proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2099-01"]),  # 원본에 없는 월
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12", "2027-01", "2027-02"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        good_proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        use(SequencedLlm([bad_proposal, good_proposal]))
        res = client.post("/internal/ai/search-reductions", json=base_request())

        assert res.status_code == 200
        body = res.json()
        # 1라운드는 버려지고 2라운드에 성공했다 — 시도 횟수(2)가 세어진다.
        assert body["rounds"] == 2
        assert body["stopReason"] == "TARGET_REACHED"

    def test_touching_locked_card_reverts_round(self):
        """잠긴 카드의 월을 바꾸면 그 라운드는 버려진다."""
        request = base_request(cards=[
            card("card_a", [("2026-10", 90), ("2026-11", 60), ("2026-12", 30)], locked=True),
            card("card_b", [("2026-10", 80), ("2026-11", 40), ("2026-12", 20),
                             ("2027-01", 10), ("2027-02", 5)]),
        ], currentN=15, targetN=5, floorN=1)

        bad_proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10"]),  # locked 인데 건드림
                reduce_to("card_b", ["2026-10", "2026-11"]),
            ]
        }
        good_proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_b", ["2026-10", "2026-11"]),
            ]
        }
        use(SequencedLlm([bad_proposal, good_proposal]))
        res = client.post("/internal/ai/search-reductions", json=request)

        assert res.status_code == 200
        body = res.json()
        assert body["rounds"] == 2
        # locked 카드는 그대로 3개월 다 남아 있어야 한다.
        locked_result = next(c for c in body["reducedCards"] if c["cardId"] == "card_a")
        assert set(locked_result["months"]) == {"2026-10", "2026-11", "2026-12"}

    def test_all_rounds_fail_returns_422(self):
        """모든 라운드가 검증에 실패하면 줄인 것이 없다 — 422 다."""
        bad_proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2099-01"]),
                reduce_to("card_b", ["2026-10"]),
                reduce_to("card_c", ["2026-10"]),
            ]
        }
        use(SequencedLlm([bad_proposal, bad_proposal, bad_proposal]))
        res = client.post("/internal/ai/search-reductions", json=base_request())

        assert res.status_code == 422
        assert res.json()["code"] == "AI_SCHEMA_ERROR"

    def test_provider_unavailable_before_any_reduction(self):
        """줄인 것이 하나도 없는 상태에서 제공자 장애 — 503 을 그대로 알린다."""
        use(SequencedLlm([LlmUnavailable("no key")]))
        res = client.post("/internal/ai/search-reductions", json=base_request())

        assert res.status_code == 503
        assert res.json()["code"] == "AI_UNAVAILABLE"

    def test_provider_unavailable_after_partial_reduction(self):
        """1라운드는 성공했는데 2라운드에서 제공자가 죽으면 — 그때까지 줄인 것을

        `200` partial 로 돌려준다. 안 줄인 것보다 낫다.
        """
        partial_proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12", "2027-01"]),
                reduce_to("card_b", ["2026-10", "2026-11", "2026-12", "2027-01"]),
                reduce_to("card_c", ["2026-10", "2026-11"]),
            ]
        }
        # 목표(200)에 못 미치는 수준으로만 줄여서 루프가 계속 돌게 한다: 4*4*2=32,
        # 이미 targetN(200) 이하다 -- 대신 targetN 을 낮게 잡아 계속 돌게 만든다.
        request = base_request(targetN=10, floorN=1)
        use(SequencedLlm([partial_proposal, LlmUnavailable("provider down")]))
        res = client.post("/internal/ai/search-reductions", json=request)

        assert res.status_code == 200
        body = res.json()
        assert body["rounds"] == 1
        assert body["targetReached"] is False
        # 예산 소진이 아니라 제공자 장애다. 둘을 한 코드로 묶으면 운영자가 원인을
        # 잘못 읽는다 (2026-09-14 결정).
        assert body["stopReason"] == "PROVIDER_ERROR"


class TestEdgeCases:
    def test_floor_reached_stops_reduction(self):
        """다양성 하한에 닿으면 그 밑으로 줄이지 않고 멈춘다."""
        request = base_request(targetN=1, floorN=6)  # 목표는 낮지만 floor 가 더 높다
        proposal = {
            "reducedCards": [
                reduce_to("card_a", ["2026-10", "2026-11", "2026-12"]),
                reduce_to("card_b", ["2026-10", "2026-11"]),
                reduce_to("card_c", ["2026-10"]),
            ]
        }
        use(SequencedLlm([proposal]))
        res = client.post("/internal/ai/search-reductions", json=request)

        assert res.status_code == 200
        body = res.json()
        assert body["resultN"] == 3 * 2 * 1  # == 6, floorN
        assert body["stopReason"] == "FLOOR_REACHED"
        assert body["targetReached"] is False

    def test_rejects_unknown_field(self):
        """규약 밖 필드는 조용히 무시되지 않는다 — 400 이고 값이 되비치지 않는다."""
        use(SequencedLlm([]))
        payload = dict(base_request(), rawAccount="110-123-456789")
        res = client.post("/internal/ai/search-reductions", json=payload)

        assert res.status_code == 400
        assert res.json()["code"] == "VALIDATION_ERROR"
        assert "110-123-456789" not in res.text
        assert "rawAccount" not in res.text
