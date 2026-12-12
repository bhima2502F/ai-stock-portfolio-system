"""FastAPI entry point for the AI Stock Recommendation & Portfolio Analytics service."""

from __future__ import annotations

from typing import List, Optional

from fastapi import FastAPI, Query
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

from app.data_provider import list_universe
from app.ml_engine import analyze_stock, compute_portfolio_analytics, generate_recommendations

app = FastAPI(
    title="AI Stock Recommendation & Analytics ML Service",
    version="1.0.0",
    description="Python + scikit-learn service for technical indicators, ML return forecasts, and portfolio risk analytics.",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


class HoldingInput(BaseModel):
    symbol: str = Field(..., min_length=1)
    quantity: float = Field(..., gt=0)
    avgBuyPrice: float = Field(..., ge=0)


class PortfolioAnalyticsRequest(BaseModel):
    cashBalance: float = Field(default=0.0, ge=0)
    holdings: List[HoldingInput] = Field(default_factory=list)


@app.get("/health")
def health():
    return {"status": "UP", "service": "ml-service"}


@app.get("/api/ml/stocks")
def get_supported_stocks(market: Optional[str] = Query(default="ALL")):
    stocks = list_universe(market)
    return [
        {
            "symbol": s.symbol,
            "companyName": s.company_name,
            "sector": s.sector,
            "market": s.market,
        }
        for s in stocks
    ]


@app.get("/api/ml/recommendations")
def get_recommendations(
    riskProfile: str = Query(default="ALL"),
    market: str = Query(default="ALL"),
    limit: int = Query(default=10, ge=1, le=20),
):
    return generate_recommendations(risk_profile=riskProfile, market=market, limit=limit)


@app.get("/api/ml/analyze/{symbol}")
def get_stock_analysis(symbol: str):
    return analyze_stock(symbol)


@app.post("/api/ml/portfolio-analytics")
def post_portfolio_analytics(payload: PortfolioAnalyticsRequest):
    holdings_dicts = [h.model_dump() for h in payload.holdings]
    return compute_portfolio_analytics(holdings_dicts, cash_balance=payload.cashBalance)
