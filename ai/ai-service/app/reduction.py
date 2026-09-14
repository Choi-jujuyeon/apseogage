"""`AI-I04` 탐색공간 축소의 결정론적 계산 — LLM을 부르지 않는다.

**`N` 계산·검증·종료 판정을 LLM에게 맡기지 않는다** (`FR-AI-010`, Spec
`2026-09-14-ai003-track-b-search-reduction.md` §핵심 설계 2). LLM은 어느 카드의
어느 월을 남길지만 제안하고, 그 제안이 유효한지 그리고 실제로 몇 개가 남았는지는
이 모듈의 순수 함수가 계산한다. LLM 산수 오류로 목표 미달을 "달성"으로 오판하면
소비자의 Job 예산이 전수 탐색에서 터진다.

여기 함수는 전부 결정론적이다 — 같은 입력이면 항상 같은 출력이다 (`NFR-002`).
"""

from __future__ import annotations

from typing import Any

#: 직전 라운드 대비 이 비율 미만으로 줄면 더 돌 값어치가 없다고 본다.
#: 계약(`docs/api-spec/internal/ai.md` AI-I04)에 수치가 없어 여기서 정한다.
#: 3라운드 상한에서 라운드당 10% 미만이면 최선의 경우에도 N이 30%가 채 못 줄어든다.
#: 운영 중 조정할 값이 아니므로 환경변수로 빼지 않는다 — 결정론(NFR-002)을 지킨다.
LOW_YIELD_THRESHOLD = 0.10


def months_of(card: dict[str, Any]) -> list[str]:
    """`months`가 `{month, score}` 목록이든 문자열 목록이든 월 이름만 뽑는다."""
    months = card.get("months") or []
    return [m["month"] if isinstance(m, dict) else m for m in months]


def combination_count(cards: list[dict[str, Any]]) -> int:
    """탐색공간 크기 `N = Π(잠기지 않은 카드별 허용월 수)`.

    잠긴 카드는 곱셈에 넣지 않는다 — Backend(Java)의
    `AutoPlacementSearch.searchSpaceSize`와 같은 정의다. 허용월이 하나도 없는
    잠기지 않은 카드가 있으면 조합이 존재하지 않으므로 `0`을 돌려준다.
    """
    n = 1
    for card in cards:
        if card.get("locked"):
            continue
        months = months_of(card)
        if not months:
            return 0
        n *= len(months)
    return n


def validate_round(original: list[dict[str, Any]], proposal: list[dict[str, Any]]) -> bool:
    """LLM 제안 한 라운드가 유효한지 3항목으로 검증한다.

    ① 남긴 월이 원본 허용월의 부분집합인가 ② 잠긴 카드를 건드리지 않았는가
    ③ 카드 집합이 원본과 같은가(카드를 통째로 빼거나 비우지 않았는가).

    하나라도 어기면 `False` — 호출자는 이 라운드 제안을 버리고 직전 상태를 유지한다.
    """
    original_by_id = {c["cardId"]: c for c in original}
    proposal_by_id = {c["cardId"]: c for c in proposal}

    if set(original_by_id) != set(proposal_by_id):
        return False

    for card_id, orig in original_by_id.items():
        prop = proposal_by_id[card_id]
        orig_months = set(months_of(orig))
        prop_months = set(months_of(prop))

        if orig.get("locked"):
            if prop_months != orig_months:
                return False
            continue

        if not prop_months or not prop_months.issubset(orig_months):
            return False

    return True


def apply_proposal(cards: list[dict[str, Any]], proposal: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """검증을 통과한 제안을 반영해 다음 라운드 입력을 만든다.

    원본의 `{month, score}` 쌍을 그대로 유지한다 — 제안에는 월 이름만 있으므로
    점수는 원본에서 가져와야 다음 라운드 프롬프트에도 점수를 실을 수 있다.
    """
    proposal_months = {c["cardId"]: set(months_of(c)) for c in proposal}
    result: list[dict[str, Any]] = []
    for card in cards:
        if card.get("locked"):
            result.append(card)
            continue
        allowed = proposal_months.get(card["cardId"], set())
        kept = [m for m in card.get("months", []) if m["month"] in allowed]
        result.append({**card, "months": kept})
    return result


def stop_reason(
    *,
    result_n: int,
    target_n: int,
    floor_n: int,
    round_no: int,
    max_rounds: int,
    prev_n: int,
) -> str | None:
    """종료 조건 4가지를 판정한다. 계속 돌아야 하면 `None`.

    ① `TARGET_REACHED` ② `FLOOR_REACHED`(다양성 하한) ③ `LOW_YIELD`(직전 라운드
    대비 축소율이 하한 미만) ④ `MAX_ROUNDS`. `BUDGET_EXHAUSTED`(12초 예산 소진)는
    시간을 재는 호출자(라우터)가 직접 판정한다 — 이 함수는 시간을 모른다.
    """
    if result_n <= target_n:
        return "TARGET_REACHED"
    if result_n <= floor_n:
        return "FLOOR_REACHED"
    if prev_n > 0 and (prev_n - result_n) / prev_n < LOW_YIELD_THRESHOLD:
        return "LOW_YIELD"
    if round_no >= max_rounds:
        return "MAX_ROUNDS"
    return None
