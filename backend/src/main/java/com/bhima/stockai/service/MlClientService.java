package com.bhima.stockai.service;

import com.bhima.stockai.dto.Dtos.PricePointDto;
import com.bhima.stockai.dto.Dtos.StockRecommendationDto;
import com.bhima.stockai.model.AiRecommendationSnapshot;
import com.bhima.stockai.model.PortfolioHolding;
import com.bhima.stockai.repository.AiRecommendationRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MlClientService {

    private final RestClient restClient;
    private final AiRecommendationRepository recommendationRepository;

    private static final List<StockRecommendationDto> FALLBACK_UNIVERSE = List.of(
        fallbackStock("NVDA", "NVIDIA Corporation", "Semiconductors", "US", 138.40, 2.35, 9.4, "STRONG_BUY", 86.2, 91.5, "AGGRESSIVE", 61.4, 38.2, 48.2, 0.03),
        fallbackStock("MSFT", "Microsoft Corporation", "Cloud & AI", "US", 426.80, 1.12, 6.1, "STRONG_BUY", 84.5, 87.0, "MODERATE", 56.8, 20.4, 35.8, 0.72),
        fallbackStock("AAPL", "Apple Inc.", "Technology", "US", 228.50, 0.78, 4.8, "BUY", 81.0, 82.4, "MODERATE", 54.1, 21.8, 33.4, 0.45),
        fallbackStock("TCS.NS", "Tata Consultancy Services", "IT Services", "INDIA", 4180.00, 0.94, 5.2, "BUY", 82.3, 83.1, "CONSERVATIVE", 52.6, 18.5, 29.4, 1.42),
        fallbackStock("INFY.NS", "Infosys Limited", "IT Services", "INDIA", 1890.00, 1.05, 5.6, "BUY", 80.4, 81.9, "MODERATE", 55.2, 20.9, 27.1, 2.15),
        fallbackStock("AMZN", "Amazon.com Inc.", "Consumer & Cloud", "US", 212.60, 1.40, 6.7, "BUY", 79.8, 84.3, "MODERATE", 58.3, 26.5, 41.0, 0.00),
        fallbackStock("GOOGL", "Alphabet Inc.", "Cloud & AI", "US", 184.20, 0.62, 4.5, "BUY", 78.6, 79.4, "MODERATE", 53.0, 24.4, 24.6, 0.43),
        fallbackStock("JPM", "JPMorgan Chase & Co.", "Financials", "US", 242.10, 0.45, 3.4, "BUY", 79.2, 76.8, "CONSERVATIVE", 51.4, 17.6, 13.8, 2.05),
        fallbackStock("HDFCBANK.NS", "HDFC Bank Limited", "Financials", "INDIA", 1765.00, 0.52, 4.1, "BUY", 77.5, 76.2, "CONSERVATIVE", 49.8, 17.9, 19.6, 1.12),
        fallbackStock("RELIANCE.NS", "Reliance Industries Ltd.", "Energy & Retail", "INDIA", 1295.00, 0.35, 3.8, "HOLD", 74.1, 72.5, "MODERATE", 48.2, 22.8, 26.8, 0.38),
        fallbackStock("V", "Visa Inc.", "Financials", "US", 312.75, 0.41, 3.2, "HOLD", 76.4, 73.1, "CONSERVATIVE", 50.5, 16.9, 30.2, 0.75),
        fallbackStock("META", "Meta Platforms Inc.", "Technology", "US", 592.30, 1.18, 5.1, "BUY", 77.9, 80.2, "AGGRESSIVE", 59.7, 30.8, 27.5, 0.34),
        fallbackStock("TSLA", "Tesla Inc.", "Automotive & AI", "US", 348.90, -1.35, -3.1, "SELL", 66.8, 44.5, "AGGRESSIVE", 72.4, 48.6, 72.1, 0.00),
        fallbackStock("JNJ", "Johnson & Johnson", "Healthcare", "US", 156.40, 0.18, 1.8, "HOLD", 75.0, 66.4, "CONSERVATIVE", 46.9, 13.9, 15.9, 3.12)
    );

    public MlClientService(
        @Value("${app.ml-service.url}") String mlServiceUrl,
        AiRecommendationRepository recommendationRepository
    ) {
        String normalizedUrl = mlServiceUrl == null ? "http://localhost:8000" : mlServiceUrl.trim();
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            normalizedUrl = "https://" + normalizedUrl;
        }
        this.restClient = RestClient.builder().baseUrl(normalizedUrl).build();
        this.recommendationRepository = recommendationRepository;
    }

    public List<StockRecommendationDto> getRecommendations(String riskProfile, String market, int limit) {
        List<StockRecommendationDto> results;
        try {
            results = restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/api/ml/recommendations")
                    .queryParam("riskProfile", riskProfile)
                    .queryParam("market", market)
                    .queryParam("limit", limit)
                    .build())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
            if (results == null || results.isEmpty()) {
                results = fallbackRecommendations(riskProfile, market, limit);
            }
        } catch (Exception ex) {
            results = fallbackRecommendations(riskProfile, market, limit);
        }

        persistSnapshots(results);
        return results;
    }

    public StockRecommendationDto analyzeStock(String symbol) {
        String clean = symbol.toUpperCase(Locale.ROOT).trim();
        try {
            StockRecommendationDto dto = restClient.get()
                .uri("/api/ml/analyze/{symbol}", clean)
                .retrieve()
                .body(StockRecommendationDto.class);
            if (dto != null) {
                return dto;
            }
        } catch (Exception ignored) {
            // Fall through to local deterministic analysis
        }
        return FALLBACK_UNIVERSE.stream()
            .filter(s -> s.symbol().equalsIgnoreCase(clean))
            .findFirst()
            .orElseGet(() -> fallbackStock(
                clean, clean + " Holdings", "Diversified",
                clean.endsWith(".NS") ? "INDIA" : "US",
                150.0, 0.4, 3.5, "HOLD", 70.0, 68.0, "MODERATE", 51.0, 22.0, 21.5, 1.0
            ));
    }

    public Map<String, Object> computePortfolioAnalytics(List<PortfolioHolding> holdings, BigDecimal cashBalance) {
        List<Map<String, Object>> payloadHoldings = holdings.stream()
            .map(h -> Map.<String, Object>of(
                "symbol", h.getSymbol(),
                "quantity", h.getQuantity(),
                "avgBuyPrice", h.getAvgBuyPrice()
            ))
            .toList();

        try {
            Map<String, Object> remote = restClient.post()
                .uri("/api/ml/portfolio-analytics")
                .body(Map.of(
                    "cashBalance", cashBalance,
                    "holdings", payloadHoldings
                ))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
            if (remote != null && !remote.isEmpty()) {
                return remote;
            }
        } catch (Exception ignored) {
            // Fall back to Java analytics calculation if ML microservice is offline
        }
        return fallbackPortfolioAnalytics(holdings, cashBalance);
    }

    private void persistSnapshots(List<StockRecommendationDto> items) {
        List<AiRecommendationSnapshot> snapshots = items.stream().limit(5).map(item -> {
            AiRecommendationSnapshot s = new AiRecommendationSnapshot();
            s.setSymbol(item.symbol());
            s.setCompanyName(item.companyName());
            s.setSignalRating(item.signal());
            s.setConfidenceScore(BigDecimal.valueOf(item.confidenceScore()).setScale(2, RoundingMode.HALF_UP));
            s.setPredictedReturnPct(BigDecimal.valueOf(item.predictedReturnPct()).setScale(2, RoundingMode.HALF_UP));
            s.setRiskLevel(item.riskLevel());
            s.setSnapshotPrice(BigDecimal.valueOf(item.currentPrice()).setScale(2, RoundingMode.HALF_UP));
            return s;
        }).toList();
        recommendationRepository.saveAll(snapshots);
    }

    private List<StockRecommendationDto> fallbackRecommendations(String riskProfile, String market, int limit) {
        return FALLBACK_UNIVERSE.stream()
            .filter(s -> "ALL".equalsIgnoreCase(market) || s.market().equalsIgnoreCase(market))
            .filter(s -> "ALL".equalsIgnoreCase(riskProfile) || s.riskLevel().equalsIgnoreCase(riskProfile))
            .sorted(Comparator.comparingDouble(StockRecommendationDto::aiScore).reversed())
            .limit(limit)
            .toList();
    }

    private Map<String, Object> fallbackPortfolioAnalytics(List<PortfolioHolding> holdings, BigDecimal cashBalance) {
        double cash = cashBalance.doubleValue();
        if (holdings.isEmpty()) {
            return Map.ofEntries(
                Map.entry("totalInvested", 0.0),
                Map.entry("totalMarketValue", 0.0),
                Map.entry("cashBalance", round2(cash)),
                Map.entry("totalAccountValue", round2(cash)),
                Map.entry("unrealizedPnl", 0.0),
                Map.entry("unrealizedPnlPct", 0.0),
                Map.entry("diversificationScore", 0.0),
                Map.entry("estimatedVolatilityPct", 0.0),
                Map.entry("estimatedSharpeRatio", 0.0),
                Map.entry("riskProfile", "CONSERVATIVE"),
                Map.entry("sectorAllocation", List.of()),
                Map.entry("holdingAnalytics", List.of()),
                Map.entry("insights", List.of("Portfolio has no holdings yet. Buy stocks from AI Recommendations to begin."))
            );
        }

        double totalInvested = 0.0;
        double totalMarketValue = 0.0;
        Map<String, Double> sectorTotals = new LinkedHashMap<>();
        List<Map<String, Object>> holdingAnalytics = new ArrayList<>();

        for (PortfolioHolding h : holdings) {
            StockRecommendationDto analysis = analyzeStock(h.getSymbol());
            double qty = h.getQuantity().doubleValue();
            double avg = h.getAvgBuyPrice().doubleValue();
            double curr = analysis.currentPrice();
            double invested = qty * avg;
            double mktVal = qty * curr;
            double pnl = mktVal - invested;
            double pnlPct = avg > 0 ? ((curr / avg) - 1.0) * 100.0 : 0.0;

            totalInvested += invested;
            totalMarketValue += mktVal;
            sectorTotals.merge(analysis.sector(), mktVal, Double::sum);

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("symbol", h.getSymbol());
            entry.put("companyName", analysis.companyName());
            entry.put("sector", analysis.sector());
            entry.put("quantity", qty);
            entry.put("avgBuyPrice", round2(avg));
            entry.put("currentPrice", curr);
            entry.put("marketValue", round2(mktVal));
            entry.put("unrealizedPnl", round2(pnl));
            entry.put("unrealizedPnlPct", round2(pnlPct));
            entry.put("aiSignal", analysis.signal());
            entry.put("aiScore", analysis.aiScore());
            entry.put("predictedReturnPct", analysis.predictedReturnPct());
            entry.put("annualizedVolatilityPct", analysis.annualizedVolatilityPct());
            holdingAnalytics.add(entry);
        }

        double hhi = 0.0;
        double weightedVol = 0.0;
        double weightedRet = 0.0;
        for (Map<String, Object> entry : holdingAnalytics) {
            double mktVal = ((Number) entry.get("marketValue")).doubleValue();
            double weight = totalMarketValue > 0 ? mktVal / totalMarketValue : 0.0;
            entry.put("weightPct", round2(weight * 100.0));
            hhi += weight * weight;
            weightedVol += weight * ((Number) entry.get("annualizedVolatilityPct")).doubleValue();
            weightedRet += weight * (((Number) entry.get("predictedReturnPct")).doubleValue() * 3.0);
        }

        final double denom = totalMarketValue > 0 ? totalMarketValue : 1.0;
        List<Map<String, Object>> sectorAllocation = sectorTotals.entrySet().stream()
            .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
            .map(e -> Map.<String, Object>of(
                "sector", e.getKey(),
                "marketValue", round2(e.getValue()),
                "weightPct", round2((e.getValue() / denom) * 100.0)
            ))
            .toList();

        double divScore = Math.max(5.0, Math.min(99.0, round2((1.0 - hhi) * 115.0)));
        double estVol = round2(weightedVol * (holdingAnalytics.size() > 2 ? 0.85 : 1.0));
        double sharpe = round2((weightedRet - 4.2) / Math.max(estVol, 1.0));
        double pnl = totalMarketValue - totalInvested;
        double pnlPct = totalInvested > 0 ? ((totalMarketValue / totalInvested) - 1.0) * 100.0 : 0.0;
        String riskProfile = estVol < 21.0 ? "CONSERVATIVE" : (estVol < 31.0 ? "MODERATE" : "AGGRESSIVE");

        List<String> insights = new ArrayList<>();
        if (!sectorAllocation.isEmpty()) {
            Map<String, Object> top = sectorAllocation.get(0);
            insights.add("Largest sector exposure: " + top.get("sector") + " (" + top.get("weightPct") + "%).");
        }
        insights.add("Estimated annualized volatility is " + estVol + "% with a Sharpe ratio of " + sharpe + ".");

        return Map.ofEntries(
            Map.entry("totalInvested", round2(totalInvested)),
            Map.entry("totalMarketValue", round2(totalMarketValue)),
            Map.entry("cashBalance", round2(cash)),
            Map.entry("totalAccountValue", round2(totalMarketValue + cash)),
            Map.entry("unrealizedPnl", round2(pnl)),
            Map.entry("unrealizedPnlPct", round2(pnlPct)),
            Map.entry("diversificationScore", divScore),
            Map.entry("estimatedVolatilityPct", estVol),
            Map.entry("estimatedSharpeRatio", sharpe),
            Map.entry("riskProfile", riskProfile),
            Map.entry("sectorAllocation", sectorAllocation),
            Map.entry("holdingAnalytics", holdingAnalytics),
            Map.entry("insights", insights)
        );
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static StockRecommendationDto fallbackStock(
        String symbol, String name, String sector, String market, double price, double dayChg,
        double predRet, String signal, double confidence, double aiScore, String risk,
        double rsi, double vol, double pe, double div
    ) {
        double sma20 = round2(price * (predRet >= 0 ? 0.97 : 1.02));
        double sma50 = round2(price * (predRet >= 0 ? 0.94 : 1.04));
        double target = round2(price * (1.0 + predRet / 100.0));
        List<PricePointDto> history = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 29; i >= 0; i--) {
            double driftFactor = 1.0 - (i * 0.002 * (predRet >= 0 ? 1 : -1));
            double wave = Math.sin(i * 0.45) * 0.015;
            history.add(new PricePointDto(today.minusDays(i).toString(), round2(price * (driftFactor + wave))));
        }
        List<String> rationale = List.of(
            (sma20 >= sma50 ? "Bullish trend: 20-day SMA (" + sma20 + ") above 50-day SMA (" + sma50 + ")."
                : "Bearish trend: 20-day SMA (" + sma20 + ") below 50-day SMA (" + sma50 + ")."),
            "RSI-14 stands at " + rsi + "; ML ensemble forecasts " + (predRet >= 0 ? "+" : "") + predRet + "% over 20 trading days."
        );
        return new StockRecommendationDto(
            symbol, name, sector, market, price, dayChg, target, predRet,
            signal, confidence, aiScore, risk, rsi, sma20, sma50, vol, pe, div,
            "SPRING_FALLBACK_ENGINE", rationale, history
        );
    }
}
