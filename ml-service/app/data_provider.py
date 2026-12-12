"""Market data provider with optional live Yahoo Finance and deterministic fallback."""

from __future__ import annotations

import hashlib
import os
from dataclasses import dataclass
from datetime import date, timedelta
from typing import Dict, List

import numpy as np
import pandas as pd


@dataclass(frozen=True)
class StockMeta:
    symbol: str
    company_name: str
    sector: str
    market: str
    base_price: float
    annual_drift: float
    annual_vol: float
    pe_ratio: float
    dividend_yield: float


STOCK_UNIVERSE: Dict[str, StockMeta] = {
    "AAPL": StockMeta("AAPL", "Apple Inc.", "Technology", "US", 228.50, 0.16, 0.22, 33.4, 0.45),
    "MSFT": StockMeta("MSFT", "Microsoft Corporation", "Cloud & AI", "US", 426.80, 0.18, 0.21, 35.8, 0.72),
    "NVDA": StockMeta("NVDA", "NVIDIA Corporation", "Semiconductors", "US", 138.40, 0.34, 0.42, 48.2, 0.03),
    "GOOGL": StockMeta("GOOGL", "Alphabet Inc.", "Cloud & AI", "US", 184.20, 0.17, 0.25, 24.6, 0.43),
    "AMZN": StockMeta("AMZN", "Amazon.com Inc.", "Consumer & Cloud", "US", 212.60, 0.20, 0.27, 41.0, 0.00),
    "META": StockMeta("META", "Meta Platforms Inc.", "Technology", "US", 592.30, 0.22, 0.31, 27.5, 0.34),
    "TSLA": StockMeta("TSLA", "Tesla Inc.", "Automotive & AI", "US", 348.90, 0.19, 0.49, 72.1, 0.00),
    "JPM": StockMeta("JPM", "JPMorgan Chase & Co.", "Financials", "US", 242.10, 0.13, 0.18, 13.8, 2.05),
    "JNJ": StockMeta("JNJ", "Johnson & Johnson", "Healthcare", "US", 156.40, 0.08, 0.14, 15.9, 3.12),
    "V": StockMeta("V", "Visa Inc.", "Financials", "US", 312.75, 0.14, 0.17, 30.2, 0.75),
    "TCS.NS": StockMeta("TCS.NS", "Tata Consultancy Services", "IT Services", "INDIA", 4180.00, 0.14, 0.19, 29.4, 1.42),
    "RELIANCE.NS": StockMeta("RELIANCE.NS", "Reliance Industries Ltd.", "Energy & Retail", "INDIA", 1295.00, 0.15, 0.23, 26.8, 0.38),
    "INFY.NS": StockMeta("INFY.NS", "Infosys Limited", "IT Services", "INDIA", 1890.00, 0.15, 0.21, 27.1, 2.15),
    "HDFCBANK.NS": StockMeta("HDFCBANK.NS", "HDFC Bank Limited", "Financials", "INDIA", 1765.00, 0.13, 0.18, 19.6, 1.12),
    "ICICIBANK.NS": StockMeta("ICICIBANK.NS", "ICICI Bank Limited", "Financials", "INDIA", 1310.00, 0.16, 0.20, 18.9, 0.78),
}


def get_stock_meta(symbol: str) -> StockMeta:
    """Return metadata for a known symbol or synthesize sensible defaults."""
    key = symbol.upper().strip()
    if key in STOCK_UNIVERSE:
        return STOCK_UNIVERSE[key]
    market = "INDIA" if key.endswith(".NS") or key.endswith(".BO") else "US"
    return StockMeta(
        symbol=key,
        company_name=f"{key} Holdings",
        sector="Diversified",
        market=market,
        base_price=150.0,
        annual_drift=0.12,
        annual_vol=0.24,
        pe_ratio=22.0,
        dividend_yield=1.0,
    )


def list_universe(market: str | None = None) -> List[StockMeta]:
    """List supported stocks optionally filtered by market ('US' or 'INDIA')."""
    stocks = list(STOCK_UNIVERSE.values())
    if market and market.upper() != "ALL":
        target = market.upper()
        stocks = [s for s in stocks if s.market == target]
    return stocks


def _generate_synthetic_history(meta: StockMeta, days: int = 180) -> pd.DataFrame:
    """Generate deterministic Geometric Brownian Motion history ending near base_price."""
    seed_bytes = hashlib.sha256(meta.symbol.encode("utf-8")).digest()
    seed = int.from_bytes(seed_bytes[:4], "little")
    rng = np.random.default_rng(seed)

    dt = 1.0 / 252.0
    mu = meta.annual_drift
    sigma = meta.annual_vol

    shocks = rng.normal(
        loc=(mu - 0.5 * sigma**2) * dt,
        scale=sigma * np.sqrt(dt),
        size=days,
    )
    # Add gentle cyclicality so technical indicators (RSI, SMA crossovers) reflect realistic waves
    t = np.linspace(0, 4 * np.pi, days)
    cycle = 0.0025 * np.sin(t + (seed % 7))
    log_returns = shocks + cycle

    rel_prices = np.exp(np.cumsum(log_returns))
    # Scale series so the latest close aligns cleanly with meta.base_price
    closes = meta.base_price * (rel_prices / rel_prices[-1])
    highs = closes * (1.0 + np.abs(rng.normal(0.006, 0.004, days)))
    lows = closes * (1.0 - np.abs(rng.normal(0.006, 0.004, days)))
    volumes = rng.integers(1_500_000, 18_000_000, size=days)

    end_date = date.today()
    dates = [end_date - timedelta(days=days - 1 - i) for i in range(days)]
    return pd.DataFrame(
        {
            "date": dates,
            "close": np.round(closes, 2),
            "high": np.round(highs, 2),
            "low": np.round(lows, 2),
            "volume": volumes,
        }
    )


def fetch_price_history(symbol: str, days: int = 180) -> tuple[pd.DataFrame, str]:
    """Fetch price history from Yahoo Finance when enabled, else deterministic synthetic data."""
    meta = get_stock_meta(symbol)
    use_live = os.getenv("USE_LIVE_MARKET_DATA", "false").lower() == "true"

    if use_live:
        try:
            import yfinance as yf  # type: ignore

            ticker = yf.Ticker(meta.symbol)
            hist = ticker.history(period="9mo", interval="1d")
            if hist is not None and len(hist) >= 60:
                df = pd.DataFrame(
                    {
                        "date": [d.date() for d in hist.index],
                        "close": hist["Close"].astype(float).round(2).values,
                        "high": hist["High"].astype(float).round(2).values,
                        "low": hist["Low"].astype(float).round(2).values,
                        "volume": hist["Volume"].astype(int).values,
                    }
                ).tail(days)
                if len(df) >= 60:
                    return df.reset_index(drop=True), "YAHOO_FINANCE"
        except Exception:
            pass

    return _generate_synthetic_history(meta, days=days), "QUANT_SIMULATION"
