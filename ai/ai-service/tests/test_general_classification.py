from fastapi.testclient import TestClient
from app.main import app
from app.api.routes import llm
from tests.test_internal_ai import FakeLlm

client = TestClient(app)

def test_general_transaction_uses_real_category_and_no_recurring_evidence():
    fake = FakeLlm(result={"category": "FIXED_OPEX", "confidence": 0.91, "reason": "월세 지출 근거"})
    app.dependency_overrides[llm] = lambda: fake
    try:
        response = client.post("/internal/ai/transaction-classifications/general", json={"direction": "OUT", "memoKeywords": ["월세", "수수료"]})
        assert response.status_code == 200
        assert response.json()["category"] == "FIXED_OPEX"
        assert "occurrenceCount" not in fake.last_user
    finally:
        app.dependency_overrides.clear()

def test_general_rejects_raw_names_and_missing_evidence():
    for keywords in (["홍길동"], []):
        response = client.post("/internal/ai/transaction-classifications/general", json={"direction": "OUT", "memoKeywords": keywords})
        assert response.status_code == 400

def test_general_rejects_out_of_contract_llm_response():
    fake = FakeLlm(result={"category": "RENT", "confidence": 0.91, "reason": "월세"})
    app.dependency_overrides[llm] = lambda: fake
    try:
        response = client.post("/internal/ai/transaction-classifications/general", json={"direction": "OUT", "memoKeywords": ["월세"]})
        assert response.status_code == 422
    finally:
        app.dependency_overrides.clear()
