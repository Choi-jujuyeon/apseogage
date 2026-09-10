"""`AI-I01`~`AI-I03` 엔드포인트 (`docs/api-spec/internal/ai.md`).

**모두 `/internal` 아래에 둔다.** AI Service 는 외부 진입점이 아니다 —
소유 서비스(Simulation·Financial)만 부른다. Nginx 는 이 경로를 외부로
라우팅하지 않고 컨테이너는 private 네트워크에만 있다.

<b>이 서비스는 무상태다.</b> 루프는 소유 서비스가 돌린다 (`OQ-015`).
턴 간 상태를 들지 않으므로 수평 확장에서 깨지지 않는다.
"""

from __future__ import annotations

import logging

from fastapi import APIRouter, Depends
from fastapi.responses import JSONResponse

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
    client: StructuredLlm, *, system: str, user: str, name: str, schema: dict
) -> tuple[dict | None, JSONResponse | None]:
    """LLM 을 부르고 실패를 계약 오류로 바꾼다.

    <b>로그에 프롬프트와 응답 본문을 남기지 않는다</b> (`AI-15` 명세 §6, `NFR-034`).
    예외 종류와 목적만 남긴다.
    """
    try:
        return await client.complete(
            system=system, user=user, schema_name=name, schema=schema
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
        system=prompts.BOUNDARY,
        user=prompts.narrative_user_message(payload),
        name="narrative",
        schema=prompts.NARRATIVE_SCHEMA,
    )
    if error is not None:
        return error

    result = schemas.NarrativeResponse(**data)

    if not result.headline.strip() and not any(b.strip() for b in result.body):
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
