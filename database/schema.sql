-- AI-Based Stock Recommendation and Portfolio Management System
-- MySQL 8.0 Database Schema

CREATE DATABASE IF NOT EXISTS stock_portfolio_ai;
USE stock_portfolio_ai;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    risk_tolerance VARCHAR(30) NOT NULL DEFAULT 'MODERATE',
    cash_balance DECIMAL(15, 2) NOT NULL DEFAULT 25000.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS portfolios (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(300),
    target_risk VARCHAR(30) NOT NULL DEFAULT 'MODERATE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_portfolios_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS portfolio_holdings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    portfolio_id BIGINT NOT NULL,
    symbol VARCHAR(24) NOT NULL,
    company_name VARCHAR(150) NOT NULL,
    sector VARCHAR(80) NOT NULL,
    quantity DECIMAL(15, 4) NOT NULL,
    avg_buy_price DECIMAL(15, 2) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_portfolio_symbol UNIQUE (portfolio_id, symbol),
    CONSTRAINT fk_holdings_portfolio FOREIGN KEY (portfolio_id) REFERENCES portfolios(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    portfolio_id BIGINT NOT NULL,
    symbol VARCHAR(24) NOT NULL,
    trade_type VARCHAR(10) NOT NULL,
    quantity DECIMAL(15, 4) NOT NULL,
    price DECIMAL(15, 2) NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL,
    executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_transactions_portfolio FOREIGN KEY (portfolio_id) REFERENCES portfolios(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ai_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    symbol VARCHAR(24) NOT NULL,
    company_name VARCHAR(150) NOT NULL,
    signal_rating VARCHAR(20) NOT NULL,
    confidence_score DECIMAL(5, 2) NOT NULL,
    predicted_return_pct DECIMAL(6, 2) NOT NULL,
    risk_level VARCHAR(30) NOT NULL,
    snapshot_price DECIMAL(15, 2) NOT NULL,
    generated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_transactions_portfolio_time ON transactions(portfolio_id, executed_at DESC);
CREATE INDEX idx_recommendations_symbol_time ON ai_recommendations(symbol, generated_at DESC);
