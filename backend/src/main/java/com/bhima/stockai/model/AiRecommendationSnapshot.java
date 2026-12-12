package com.bhima.stockai.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ai_recommendations")
public class AiRecommendationSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 24)
    private String symbol;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(name = "signal_rating", nullable = false, length = 20)
    private String signalRating;

    @Column(name = "confidence_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal confidenceScore;

    @Column(name = "predicted_return_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal predictedReturnPct;

    @Column(name = "risk_level", nullable = false, length = 30)
    private String riskLevel;

    @Column(name = "snapshot_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal snapshotPrice;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private Instant generatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getSignalRating() { return signalRating; }
    public void setSignalRating(String signalRating) { this.signalRating = signalRating; }

    public BigDecimal getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(BigDecimal confidenceScore) { this.confidenceScore = confidenceScore; }

    public BigDecimal getPredictedReturnPct() { return predictedReturnPct; }
    public void setPredictedReturnPct(BigDecimal predictedReturnPct) { this.predictedReturnPct = predictedReturnPct; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public BigDecimal getSnapshotPrice() { return snapshotPrice; }
    public void setSnapshotPrice(BigDecimal snapshotPrice) { this.snapshotPrice = snapshotPrice; }

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}
