package com.bhima.stockai.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Dtos {

    private Dtos() {}

    public record SendOtpRequest(
        @NotBlank @Email String email
    ) {}

    public record SendOtpResponse(
        String message,
        int expiresInSeconds,
        String devOtp
    ) {}

    public record RegisterRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotBlank String password,
        @NotBlank String otp,
        String riskTolerance
    ) {}

    public record ResetPasswordRequest(
        @NotBlank @Email String email,
        @NotBlank String otp,
        @NotBlank String newPassword
    ) {}

    public record MessageResponse(
        String message
    ) {}

    public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password
    ) {}

    public record UserProfileDto(
        Long id,
        String fullName,
        String email,
        String riskTolerance,
        BigDecimal cashBalance
    ) {}

    public record AuthResponse(
        String token,
        UserProfileDto user
    ) {}

    public record CreatePortfolioRequest(
        @NotBlank String name,
        String description,
        String targetRisk
    ) {}

    public record PortfolioSummaryDto(
        Long id,
        String name,
        String description,
        String targetRisk,
        Instant createdAt
    ) {}

    public record TradeRequest(
        @NotBlank String symbol,
        @NotBlank String tradeType,
        @NotNull @DecimalMin("0.0001") BigDecimal quantity,
        @DecimalMin("0.01") BigDecimal price
    ) {}

    public record TransactionDto(
        Long id,
        Long portfolioId,
        String symbol,
        String tradeType,
        BigDecimal quantity,
        BigDecimal price,
        BigDecimal totalAmount,
        Instant executedAt
    ) {}

    public record PricePointDto(String date, double close) {}

    public record StockRecommendationDto(
        String symbol,
        String companyName,
        String sector,
        String market,
        double currentPrice,
        double dayChangePct,
        double predictedPrice20d,
        double predictedReturnPct,
        String signal,
        double confidenceScore,
        double aiScore,
        String riskLevel,
        double rsi14,
        double sma20,
        double sma50,
        double annualizedVolatilityPct,
        double peRatio,
        double dividendYieldPct,
        String dataSource,
        List<String> rationale,
        List<PricePointDto> priceHistory
    ) {}
}
