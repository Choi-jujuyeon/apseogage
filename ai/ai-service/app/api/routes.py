"""`AI-I01`~`AI-I03` 엔드포인트 (`docs/api-spec/internal/ai.md`).

**모두 `/internal` 아래에 둔다.** AI Service 는 외부 진입점이 아니다 —
소유 서비스(Simulation·Financial)만 부른다. Nginx 는 이 경로를 외부로
라우팅하지 않고 컨테이너는 private 네트워크에만 있다.

<b>이 서비스는 무상태다.</b> 루프는 소유 서비스가 돌린다 (`OQ-015`).
턴 간 상태를 들지 않으므로 수평 확장에서 깨지지 않는다.
"""

from __future__ import annotations

import logging
import time

from fastapi import APIRouter, Depends
from fastapi.responses import JSONResponse

from app import reduction
from app.api import schemas
from app.config import Settings, settings
from app.llm.client import (
    LlmRateLimited,
    LlmSchemaError,
    LlmUnavailable,
    StructuredLlm,
)
from app.llm import prompts

log = logging.getLogger(__name__)

router = APIRouter(prefix="/internal/ai", tags=["internal"])


def llm(config: Settings = Depends(settings)) -> StructuredLlm:
    return StructuredLlm(config)


def _error(status: int, code: str, message: str) -> JSONResponse:
    return JSONResponse(status_code=status, content={"code": code, "message": message})


async def _call(
    client: StructuredLlm,
    *,
    system: str,
    user: str,
    name: str,
    schema: dict,
    temperature: float | None = None,
    timeout: float | None = None,
) -> tuple[dict | None, JSONResponse | None]:
    """LLM 을 부르고 실패를 계약 오류로 바꾼다.

    <b>로그에 프롬프트와 응답 본문을 남기지 않는다</b> (`AI-15` 명세 §6, `NFR-034`).
    예외 종류와 목적만 남긴다.
    """
    try:
        return await client.complete(
            system=system, user=user, schema_name=name, schema=schema,
            temperature=temperature, timeout=timeout,
        ), None
    except LlmRateLimited:
        log.warning("LLM 사용량 제한. name=%s", name)
        return None, _error(
            429, "AI_RATE_LIMITED", "AI 요청이 많습니다. 잠시 후 다시 시도해 주세요."
        )
    except LlmSchemaError:
        log.warning("LLM 구조화 출력 실패. name=%s", name)
        return None, _error(
            422, "AI_SCHEMA_ERROR", "자동 정리에 실패했습니다. 직접 입력해 주세요."
        )
    except LlmUnavailable:
        log.warning("LLM 사용 불가. name=%s", name)
        return None, _error(
            503,
            "AI_UNAVAILABLE",
            "AI 기능을 일시적으로 사용할 수 없습니다. 직접 입력은 가능합니다.",
        )


@router.post(
    "/narratives",
    response_model=schemas.NarrativeResponse,
    summary="[AI-I02] 문장 생성",
)
async def narratives(
    request: schemas.NarrativeRequest, client: StructuredLlm = Depends(llm)
):
    """확정 수치로 문장을 만든다.

    **숫자를 만들지 않는다.** `metrics` 의 값을 인용만 한다 — 소비자가 문장의
    모든 금액·비율을 `metrics` 와 대조해 하나라도 다르면 요약 전체를 버린다
    (`FR-AI-010`).

    빈 문장을 `200` 으로 돌려주지 않는다. 실패는 실패로 알린다 — 소비자가
    빈 문장을 정상으로 오인하면 빈 요약이 사용자에게 나간다.
    """
    payload = request.model_dump(by_alias=True)
    data, error = await _call(
        client,
        system=prompts.narrative_boundary(request.purpose),
        user=prompts.narrative_user_message(payload),
        name="narrative",
        schema=prompts.narrative_schema(request.purpose),
    )
    if error is not None:
        return error

    result = schemas.NarrativeResponse(**data)

    if result.is_blank():
        # 스키마는 지켰지만 내용이 없다. 안전 필터가 비우는 경우가 있다.
        log.warning("LLM 이 빈 문장을 돌려줬다. purpose=%s", request.purpose)
        return _error(
            503,
            "AI_UNAVAILABLE",
            "AI 기능을 일시적으로 사용할 수 없습니다. 직접 입력은 가능합니다.",
        )

    log.debug(
        "문장 생성 완료. purpose=%s metrics=%d body=%d",
        request.purpose,
        len(request.metrics),
        len(result.body),
    )
    return result


@router.post(
    "/tool-plans",
    response_model=schemas.ToolPlanResponse,
    summary="[AI-I01] Tool 선택 제안",
)
async def tool_plans(
    request: schemas.ToolPlanRequest, client: StructuredLlm = Depends(llm)
):
    """질문에 필요한 조회를 고른다.

    **제안일 뿐이다.** Backend 의 Tool Gateway 가 Registry → OwnershipGuard →
    Validator → BasisGuard → CapabilityGate 를 거쳐 검증·거절한다.
    없는 Tool 이름이나 범위 파라미터를 넣으면 **버려진다** — 오류가 되지 않는다
    (CLAUDE.md §7 — LLM 은 Tool 을 선택할 수 있으나 실행 권한을 갖지 않는다).
    """
    payload = request.model_dump()
    data, error = await _call(
        client,
        system=prompts.TOOL_PLAN_SYSTEM,
        user=prompts.tool_plan_user_message(payload),
        name="tool_plan",
        schema=prompts.TOOL_PLAN_SCHEMA,
    )
    if error is not None:
        return error

    result = schemas.ToolPlanResponse(**data)

    # 상한을 서버가 강제한다. 프롬프트로만 두면 모델이 넘긴다.
    if len(result.toolCalls) > 3:
        log.info("Tool 제안이 상한을 넘어 잘랐다. count=%d", len(result.toolCalls))
        result.toolCalls = result.toolCalls[:3]

    log.debug(
        "Tool 제안 완료. suggested=%d outOfScope=%s",
        len(result.toolCalls),
        result.outOfScope,
    )
    return result


@router.post(
    "/structures",
    response_model=schemas.StructureResponse,
    summary="[AI-I03] 구조화 변환",
)
async def structures(
    request: schemas.StructureRequest, client: StructuredLlm = Depends(llm)
):
    """자연어를 탐색 구조로 바꾼다.

    `exhausted=true` 여도 **루프를 끝내는 것은 소비자다.** 탐색 상한
    (`NFR-013` 기본 100 / 하드 1,000)은 숫자 판정이므로 Backend 몫이다.
    """
    payload = request.model_dump()
    data, error = await _call(
        client,
        system=prompts.STRUCTURE_SYSTEM,
        user=prompts.structure_user_message(payload),
        name="structure",
        schema=prompts.STRUCTURE_SCHEMA,
    )
    if error is not None:
        return error

    log.debug("구조화 완료. target=%s", request.target)
    return schemas.StructureResponse(**data)


#: AI 예산. 이 안에서 루프가 끝나야 한다 (`AI-I04`, Spec 2026-09-14-ai003-track-b-search-reduction).
#:
#: Job 전체 예산 60초를 AI 20초 + 전수탐색 40초로 나눈 값이다(2026-09-14 사용자 결정).
#: **라운드마다 남은 예산을 LLM 호출 상한으로 넘긴다** — 그러지 않으면 설정값
#: (`LLM_TIMEOUT_SECONDS` 기본 20초)짜리 호출 하나가 이 예산을 통째로 넘길 수 있고,
#: 그때는 소비자(25초)가 먼저 끊어 이미 줄여놓은 결과까지 버려진다.
_SEARCH_REDUCTION_BUDGET_SECONDS = 20.0

#: 남은 예산이 이보다 적으면 라운드를 시작하지 않는다. 0.3초 남기고 부르면 어차피
#: 타임아웃인데 호출 비용만 나간다.
_SEARCH_REDUCTION_MIN_ROUND_SECONDS = 2.0


@router.post(
    "/search-reductions",
    response_model=schemas.SearchReductionResponse,
    summary="[AI-I04] 탐색공간 축소",
)
async def search_reductions(
    request: schemas.SearchReductionRequest, client: StructuredLlm = Depends(llm)
):
    """CARD-06 Track B 탐색공간을 줄인다 (AI-003, `OQ-045`).

    **호출은 1회다.** 이 라우터 안에서 최대 `maxRounds`(하드 상한 3)회, 20초 예산
    안에서 LLM 을 반복 호출한다 — 소비자 입장에서는 단일 HTTP 호출이다.
    **라운드마다 남은 예산을 그 호출의 상한으로 넘기므로 20초를 넘기지 않는다.**

    **`N` 계산·라운드 검증·종료 판정은 `app.reduction`(LLM 을 부르지 않는 순수
    함수)이 한다.** LLM 은 어느 월을 남길지만 제안한다 (`FR-AI-010`).

    라운드 제안이 검증(부분집합·잠금·카드 집합)을 어기면 그 라운드를 버리고
    직전 상태를 유지한 채 다음 라운드로 넘어간다. **한 라운드도 줄이지 못했으면
    `422 AI_SCHEMA_ERROR`다** — `200`으로 "줄었지만 그대로"인 것처럼 보이면
    소비자가 실패와 성공을 구분할 수 없다.
    """
    max_rounds = request.maxRounds
    deadline = time.monotonic() + _SEARCH_REDUCTION_BUDGET_SECONDS

    cards: list[dict] = [c.model_dump() for c in request.cards]
    n = reduction.combination_count(cards)
    original_n = n

    rounds = 0
    stop = None
    provider_error: JSONResponse | None = None

    while rounds < max_rounds:
        remaining = deadline - time.monotonic()
        if remaining < _SEARCH_REDUCTION_MIN_ROUND_SECONDS:
            stop = "BUDGET_EXHAUSTED"
            break

        payload = {
            "operatingPolicy": request.operatingPolicy,
            "currentN": n,
            "targetN": request.targetN,
            "floorN": request.floorN,
            "cards": cards,
        }
        started = time.monotonic()
        data, error = await _call(
            client,
            system=prompts.SEARCH_REDUCTION_SYSTEM,
            user=prompts.search_reduction_user_message(payload),
            name="search_reduction",
            schema=prompts.SEARCH_REDUCTION_SCHEMA,
            # 재현성 — 같은 Safe Context 면 같은 축소안이 나와야 한다 (NFR-002).
            temperature=0.0,
            # 남은 예산만큼만 기다린다. 이 값이 없으면 설정값(20초)이 예산을 넘어선다.
            timeout=remaining,
        )
        # 라운드가 실제로 몇 초 걸리는지는 측정된 적이 없다. 예산(20초)이 적절한지
        # 판단하려면 이 값이 필요하다 — 프롬프트·응답 본문은 남기지 않는다(NFR-034).
        log.info(
            "축소 라운드 종료. round=%d elapsed=%.2fs remaining=%.2fs ok=%s",
            rounds + 1, time.monotonic() - started,
            deadline - time.monotonic(), error is None,
        )
        if error is not None:
            provider_error = error
            break

        rounds += 1
        proposal = data.get("reducedCards") or []
        if not reduction.validate_round(cards, proposal):
            log.info("축소 라운드 검증 실패 — 직전 상태 유지. round=%d", rounds)
            continue

        prev_n = n
        cards = reduction.apply_proposal(cards, proposal)
        n = reduction.combination_count(cards)

        stop = reduction.stop_reason(
            result_n=n,
            target_n=request.targetN,
            floor_n=request.floorN,
            round_no=rounds,
            max_rounds=max_rounds,
            prev_n=prev_n,
        )
        if stop:
            break

    if stop is None:
        # 제공자 장애로 끊긴 것과 예산이 다한 것을 **구분해서 보고한다.** 둘을 한
        # 코드로 묶으면 운영자가 "예산이 모자라구나"로 잘못 읽고 엉뚱한 값을 올린다
        # — 실제 원인은 AI 제공자였는데도.
        stop = "PROVIDER_ERROR" if provider_error is not None else "MAX_ROUNDS"

    if rounds == 0 or n == original_n:
        # 한 라운드도 줄이지 못했다. 제공자 오류가 원인이면 그 오류를 그대로 알린다 —
        # 429/503 을 422 로 위장시키지 않는다.
        if provider_error is not None:
            return provider_error
        log.warning("모든 축소 라운드가 실패했다. rounds=%d", rounds)
        return _error(422, "AI_SCHEMA_ERROR", "탐색공간을 줄이지 못했습니다.")

    reduced_cards = [{"cardId": c["cardId"], "months": reduction.months_of(c)} for c in cards]

    log.debug(
        "탐색공간 축소 완료. rounds=%d stopReason=%s targetReached=%s",
        rounds, stop, n <= request.targetN,
    )
    return schemas.SearchReductionResponse(
        reducedCards=reduced_cards,
        resultN=n,
        rounds=rounds,
        stopReason=stop,
        targetReached=n <= request.targetN,
    )
