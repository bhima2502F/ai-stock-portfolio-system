"""Machine learning stock recommendation and portfolio analytics engine."""

from __future__ import annotations

from typing import Any, Dict, List

import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestRegressor

from app.data_provider import fetch_price_history, get_stock_meta, list_universe


def _compute_rsi(series: pd.Series, period: int = 14) -> pd.Series:
    delta = series.diff()
    gain = delta.clip(lower=0.0)
    loss = (-delta).clip(lower=0.0)
    avg_gain = gain.ewm(alpha=1.0 / period, min_periods=period, adjust=False).mean()
    avg_loss = loss.ewm(alpha=1.0 / period, min_periods=period, adjust=False).mean()
    rs = avg_gain / avg_loss.replace(0.0, np.nan)
    rsi = 100.0 - (100.0 / (1.0 + rs))
    return rsi.fillna(50.0)


def _engineer_features(df: pd.DataFrame) -> pd.DataFrame:
    work = df.copy()
    close = work["close"]
    work["ret_1d"] = close.pct_change(1)
    work["ret_5d"] = close.pct_change(5)
    work["ret_20d"] = close.pct_change(20)
    work["sma_20"] = close.rolling(20).mean()
    work["sma_50"] = close.rolling(50).mean()
    work["sma_ratio"] = (work["sma_20"] / work["sma_50"]) - 1.0
    work["price_to_sma20"] = (close / work["sma_20"]) - 1.0
    work["rsi_14"] = _compute_rsi(close, 14)
    work["vol_20d"] = work["ret_1d"].rolling(20).std() * np.sqrt(252.0)
    work["target_fwd_20d"] = close.shift(-20) / close - 1.0
    return work


def _classify_risk(annual_vol: float) -> str:
    if annual_vol < 0.21:
        return "CONSERVATIVE"
    if annual_vol < 0.31:
        return "MODERATE"
    return "AGGRESSIVE"


def _classify_signal(predicted_return_pct: float, rsi: float, sma_ratio: float) -> str:
    score = predicted_return_pct + (2.0 if sma_ratio > 0 else -1.5)
    if rsi < 35:
        score += 1.5
    elif rsi > 75:
        score -= 2.0

    if score >= 5.5:
        return "STRONG_BUY"
    if score >= 2.0:
        return "BUY"
    if score <= -2.5:
        return "SELL"
    return "HOLD"


def analyze_stock(symbol: str) -> Dict[str, Any]:
    """Run technical feature extraction and Random Forest return forecast for one symbol."""
    meta = get_stock_meta(symbol)
    raw_df, data_source = fetch_price_history(meta.symbol, days=180)
    feat_df = _engineer_features(raw_df)

    feature_cols = ["ret_5d", "ret_20d", "sma_ratio", "price_to_sma20", "rsi_14", "vol_20d"]
    train_df = feat_df.dropna(subset=feature_cols + ["target_fwd_20d"])
    latest = feat_df.iloc[-1]

    if len(train_df) >= 30:
        model = RandomForestRegressor(
            n_estimators=80,
            max_depth=5,
            min_samples_leaf=4,
            random_state=42,
        )
        X_train = train_df[feature_cols].values
        y_train = train_df["target_fwd_20d"].values
        model.fit(X_train, y_train)

        X_latest = latest[feature_cols].fillna(0.0).values.reshape(1, -1)
        pred_ret = float(model.predict(X_latest)[0])

        # Estimate confidence from tree agreement (inverse std of tree predictions)
        tree_preds = np.array([tree.predict(X_latest)[0] for tree in model.estimators_])
        dispersion = float(np.std(tree_preds))
        raw_conf = 88.0 - min(dispersion * 450.0, 35.0)
        confidence = round(float(np.clip(raw_conf, 52.0, 94.0)), 1)
    else:
        pred_ret = float(latest["ret_20d"] * 0.5) if pd.notna(latest["ret_20d"]) else 0.03
        confidence = 60.0

    current_price = float(latest["close"])
    prev_price = float(raw_df["close"].iloc[-2]) if len(raw_df) > 1 else current_price
    day_change_pct = round(((current_price / prev_price) - 1.0) * 100.0, 2)

    predicted_return_pct = round(float(np.clip(pred_ret * 100.0, -18.0, 25.0)), 2)
    target_price = round(current_price * (1.0 + predicted_return_pct / 100.0), 2)

    rsi = round(float(latest["rsi_14"]), 1)
    sma_20 = round(float(latest["sma_20"]), 2)
    sma_50 = round(float(latest["sma_50"]), 2)
    sma_ratio = float(latest["sma_ratio"]) if pd.notna(latest["sma_ratio"]) else 0.0
    annual_vol = float(latest["vol_20d"]) if pd.notna(latest["vol_20d"]) else meta.annual_vol

    risk_level = _classify_risk(annual_vol)
    signal = _classify_signal(predicted_return_pct, rsi, sma_ratio)

    # Composite AI score (0 - 100)
    ai_score = round(
        float(
            np.clip(
                55.0 + predicted_return_pct * 2.2 + (confidence - 60.0) * 0.4 + (4.0 if sma_ratio > 0 else -4.0),
                15.0,
                98.0,
            )
        ),
        1,
    )

    rationale: List[str] = []
    if sma_20 > sma_50:
        rationale.append(f"Bullish trend: 20-day SMA ({sma_20}) trades above 50-day SMA ({sma_50}).")
    else:
        rationale.append(f"Consolidation: 20-day SMA ({sma_20}) sits below 50-day SMA ({sma_50}).")

    if rsi < 35:
        rationale.append(f"RSI-14 at {rsi} signals oversold rebound potential.")
    elif rsi > 70:
        rationale.append(f"RSI-14 at {rsi} indicates elevated momentum; watch for pullbacks.")
    else:
        rationale.append(f"RSI-14 at {rsi} reflects balanced momentum.")

    rationale.append(
        f"Random Forest ensemble forecasts {predicted_return_pct:+.2f}% over 20 trading days ({confidence}% model confidence)."
    )

    history_points = [
        {"date": row["date"].isoformat(), "close": float(row["close"])}
        for _, row in raw_df.tail(45).iterrows()
    ]

    return {
        "symbol": meta.symbol,
        "companyName": meta.company_name,
        "sector": meta.sector,
        "market": meta.market,
        "currentPrice": round(current_price, 2),
        "dayChangePct": day_change_pct,
        "predictedPrice20d": target_price,
        "predictedReturnPct": predicted_return_pct,
        "signal": signal,
        "confidenceScore": confidence,
        "aiScore": ai_score,
        "riskLevel": risk_level,
        "rsi14": rsi,
        "sma20": sma_20,
        "sma50": sma_50,
        "annualizedVolatilityPct": round(annual_vol * 100.0, 2),
        "peRatio": meta.pe_ratio,
        "dividendYieldPct": meta.dividend_yield,
        "dataSource": data_source,
        "rationale": rationale,
        "priceHistory": history_points,
    }


def generate_recommendations(
    risk_profile: str = "ALL",
    market: str = "ALL",
    limit: int = 10,
) -> List[Dict[str, Any]]:
    """Score all stocks in the selected market and rank by AI score."""
    universe = list_universe(market)
    analyses = [analyze_stock(stock.symbol) for stock in universe]

    target_risk = risk_profile.upper().strip()
    if target_risk and target_risk != "ALL":
        filtered = [a for a in analyses if a["riskLevel"] == target_risk]
        if filtered:
            analyses = filtered

    analyses.sort(key=lambda item: item["aiScore"], reverse=True)
    return analyses[:limit]


def compute_portfolio_analytics(holdings: List[Dict[str, Any]], cash_balance: float = 0.0) -> Dict[str, Any]:
    """Evaluate portfolio valuation, P&L, sector weights, diversification, and risk."""
    if not holdings:
        return {
            "totalInvested": 0.0,
            "totalMarketValue": 0.0,
            "cashBalance": round(cash_balance, 2),
            "totalAccountValue": round(cash_balance, 2),
            "unrealizedPnl": 0.0,
            "unrealizedPnlPct": 0.0,
            "diversificationScore": 0.0,
            "estimatedVolatilityPct": 0.0,
            "estimatedSharpeRatio": 0.0,
            "riskProfile": "CONSERVATIVE",
            "sectorAllocation": [],
            "holdingAnalytics": [],
            "insights": ["Portfolio has no active positions yet. Explore AI Recommendations to allocate capital."],
        }

    total_invested = 0.0
    total_market_value = 0.0
    sector_totals: Dict[str, float] = {}
    enriched_holdings: List[Dict[str, Any]] = []
    weighted_vol_sum = 0.0
    weighted_return_sum = 0.0

    for item in holdings:
        symbol = str(item["symbol"]).upper().strip()
        qty = float(item["quantity"])
        avg_buy = float(item["avgBuyPrice"])
        if qty <= 0:
            continue

        analysis = analyze_stock(symbol)
        curr_price = analysis["currentPrice"]
        invested = qty * avg_buy
        mkt_val = qty * curr_price
        pnl = mkt_val - invested
        pnl_pct = ((curr_price / avg_buy) - 1.0) * 100.0 if avg_buy > 0 else 0.0

        total_invested += invested
        total_market_value += mkt_val
        sector = analysis["sector"]
        sector_totals[sector] = sector_totals.get(sector, 0.0) + mkt_val

        enriched_holdings.append(
            {
                "symbol": symbol,
                "companyName": analysis["companyName"],
                "sector": sector,
                "quantity": qty,
                "avgBuyPrice": round(avg_buy, 2),
                "currentPrice": curr_price,
                "marketValue": round(mkt_val, 2),
                "unrealizedPnl": round(pnl, 2),
                "unrealizedPnlPct": round(pnl_pct, 2),
                "aiSignal": analysis["signal"],
                "aiScore": analysis["aiScore"],
                "predictedReturnPct": analysis["predictedReturnPct"],
                "annualizedVolatilityPct": analysis["annualizedVolatilityPct"],
            }
        )

    if total_market_value <= 0:
        return compute_portfolio_analytics([], cash_balance)

    # Calculate weights, Herfindahl diversification index, weighted vol & Sharpe estimate
    hhi = 0.0
    for h in enriched_holdings:
        weight = h["marketValue"] / total_market_value
        h["weightPct"] = round(weight * 100.0, 2)
        hhi += weight**2
        weighted_vol_sum += weight * h["annualizedVolatilityPct"]
        weighted_return_sum += weight * (h["predictedReturnPct"] * 3.0)

    # HHI ranges from 1/N (diversified) to 1.0 (concentrated)
    diversification_score = round(float(np.clip((1.0 - hhi) * 115.0, 5.0, 99.0)), 1)
    est_vol = round(weighted_vol_sum * (0.85 if len(enriched_holdings) > 2 else 1.0), 2)
    risk_free_rate = 4.2
    sharpe = round((weighted_return_sum - risk_free_rate) / max(est_vol, 1.0), 2)

    sector_allocation = [
        {
            "sector": sec,
            "marketValue": round(val, 2),
            "weightPct": round((val / total_market_value) * 100.0, 2),
        }
        for sec, val in sorted(sector_totals.items(), key=lambda x: x[1], reverse=True)
    ]

    unrealized_pnl = total_market_value - total_invested
    unrealized_pnl_pct = ((total_market_value / total_invested) - 1.0) * 100.0 if total_invested > 0 else 0.0

    insights: List[str] = []
    top_sector = sector_allocation[0]
    if top_sector["weightPct"] > 45.0:
        insights.append(
            f"High sector concentration: {top_sector['sector']} represents {top_sector['weightPct']}% of invested capital."
        )
    else:
        insights.append(
            f"Well-balanced sector exposure with {top_sector['sector']} as the largest allocation ({top_sector['weightPct']}%)."
        )

    sell_candidates = [h["symbol"] for h in enriched_holdings if h["aiSignal"] == "SELL"]
    if sell_candidates:
        insights.append(f"AI model flags {', '.join(sell_candidates)} as SELL; consider trimming or taking profits.")

    buy_candidates = [h["symbol"] for h in enriched_holdings if h["aiSignal"] in ("STRONG_BUY", "BUY")]
    if buy_candidates:
        insights.append(f"Positive ML momentum detected in existing positions: {', '.join(buy_candidates)}.")

    return {
        "totalInvested": round(total_invested, 2),
        "totalMarketValue": round(total_market_value, 2),
        "cashBalance": round(cash_balance, 2),
        "totalAccountValue": round(total_market_value + cash_balance, 2),
        "unrealizedPnl": round(unrealized_pnl, 2),
        "unrealizedPnlPct": round(unrealized_pnl_pct, 2),
        "diversificationScore": diversification_score,
        "estimatedVolatilityPct": est_vol,
        "estimatedSharpeRatio": sharpe,
        "riskProfile": _classify_risk(est_vol / 100.0),
        "sectorAllocation": sector_allocation,
        "holdingAnalytics": enriched_holdings,
        "insights": insights,
    }
