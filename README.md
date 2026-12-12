# AI-Based Stock Recommendation and Portfolio Management System (QuantPulse AI)

Full-stack fintech application combining **Java (Spring Boot)**, **React.js (Vite + Tailwind CSS)**, **Python (FastAPI + scikit-learn)**, and **MySQL 8.0** for AI-driven stock recommendations, technical analysis, portfolio tracking, and simulated order execution.

## Architecture

```text
React Frontend (Vite + Tailwind)  --->  Spring Boot REST API (:8080)  --->  MySQL 8.0 / H2 Dev DB
                                                 |
                                                 v
                                  Python ML Service (:8000 / FastAPI + scikit-learn)
```

## Key Features

- **Python ML Recommendation Engine (`ml-service/`):**
  - Engineers quantitative & technical features (`RSI-14`, `SMA-20`, `SMA-50`, 5D/20D momentum, annualized volatility).
  - Trains a `RandomForestRegressor` ensemble per ticker to project 20-day forward returns, confidence scores, and `STRONG_BUY / BUY / HOLD / SELL` ratings across US & Indian (NSE) equities.
  - Supports live Yahoo Finance (`USE_LIVE_MARKET_DATA=true`) with automatic deterministic simulation fallback.
- **Spring Boot Backend (`backend/`):**
  - JWT + PBKDF2 authentication (`/api/auth/register`, `/api/auth/login`, `/api/auth/me`) with a pre-seeded demo account (`demo@bhima.ai` / `Demo@1234`).
  - Portfolio & Trade Execution (`/api/portfolios`, `/api/portfolios/{id}/trade`, `/api/portfolios/{id}/analytics`, `/api/transactions`) with cash balance checks and weighted average cost basis tracking.
  - Database schema in `database/schema.sql` (`users`, `portfolios`, `portfolio_holdings`, `transactions`, `ai_recommendations`).
- **React Dashboard (`frontend/`):**
  - KPI overview (total value, unrealized P&L, diversification score, Sharpe ratio & volatility).
  - Interactive AI Recommendations explorer with Market (`US` / `INDIA`) and Risk (`CONSERVATIVE` / `MODERATE` / `AGGRESSIVE`) filters, price sparklines, and 1-click Buy/Sell trade modal.

## Quick Start (Local Development)

### 1. Python ML Service (`:8000`)
```bash
cd ml-service
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

### 2. Spring Boot Backend (`:8080`)
Uses an embedded MySQL-compatible H2 database by default for zero-config startup (pass `--spring.profiles.active=mysql` to connect to MySQL 8.0):
```bash
cd backend
mvn spring-boot:run
```

### 3. React Frontend (`:5173`)
```bash
cd frontend
npm install
npm run dev
```

## Running Tests

- **Python ML tests:** `cd ml-service && pytest`
- **Spring Boot tests:** `cd backend && mvn test`
- **Frontend build check:** `cd frontend && npm run build`
