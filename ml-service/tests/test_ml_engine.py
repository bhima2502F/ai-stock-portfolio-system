from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_health_endpoint():
    resp = client.get("/health")
    assert resp.status_code == 200
    assert resp.json()["status"] == "UP"


def test_recommendations_ranked_by_ai_score():
    resp = client.get("/api/ml/recommendations?market=US&limit=5")
    assert resp.status_code == 200
    data = resp.json()
    assert len(data) == 5
    scores = [item["aiScore"] for item in data]
    assert scores == sorted(scores, reverse=True)
    assert all("signal" in item and "predictedReturnPct" in item for item in data)


def test_analyze_single_stock():
    resp = client.get("/api/ml/analyze/AAPL")
    assert resp.status_code == 200
    body = resp.json()
    assert body["symbol"] == "AAPL"
    assert body["currentPrice"] > 0
    assert len(body["priceHistory"]) == 45
    assert len(body["rationale"]) >= 2


def test_portfolio_analytics_calculations():
    payload = {
        "cashBalance": 2500.0,
        "holdings": [
            {"symbol": "AAPL", "quantity": 10, "avgBuyPrice": 200.0},
            {"symbol": "JPM", "quantity": 5, "avgBuyPrice": 220.0},
        ],
    }
    resp = client.post("/api/ml/portfolio-analytics", json=payload)
    assert resp.status_code == 200
    body = resp.json()
    assert body["totalInvested"] == 3100.0
    assert body["totalMarketValue"] > 0
    assert body["diversificationScore"] > 0
    assert len(body["sectorAllocation"]) == 2
