"""앞서가게 AI Service.

경계 (CLAUDE.md 7):
  - 의도 / Decision Card / Constraint / SearchPolicy / 설명을 만든다.
  - 잔액 · 부족액 · 이자 · Cash Gap 을 계산하거나 수정하지 않는다.
  - DB 에 직접 접근하지 않는다.
  - 외부 LLM 에는 Safe Context 만 전달한다.
"""

from fastapi import FastAPI

from app.api.routes import router as internal_router
from app.health import router as health_router

app = FastAPI(
    title="앞서가게 AI Service",
    version="0.1.0",
    docs_url="/docs",
    openapi_url="/openapi.json",
)

app.include_router(health_router)
app.include_router(internal_router)
