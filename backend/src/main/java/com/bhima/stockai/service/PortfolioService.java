package com.bhima.stockai.service;

import com.bhima.stockai.dto.Dtos.CreatePortfolioRequest;
import com.bhima.stockai.dto.Dtos.PortfolioSummaryDto;
import com.bhima.stockai.dto.Dtos.StockRecommendationDto;
import com.bhima.stockai.dto.Dtos.TradeRequest;
import com.bhima.stockai.dto.Dtos.TransactionDto;
import com.bhima.stockai.model.Portfolio;
import com.bhima.stockai.model.PortfolioHolding;
import com.bhima.stockai.model.StockTransaction;
import com.bhima.stockai.model.UserAccount;
import com.bhima.stockai.repository.PortfolioHoldingRepository;
import com.bhima.stockai.repository.PortfolioRepository;
import com.bhima.stockai.repository.StockTransactionRepository;
import com.bhima.stockai.repository.UserAccountRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PortfolioService {

    private final UserAccountRepository userRepo;
    private final PortfolioRepository portfolioRepo;
    private final PortfolioHoldingRepository holdingRepo;
    private final StockTransactionRepository txRepo;
    private final MlClientService mlClientService;

    public PortfolioService(
        UserAccountRepository userRepo,
        PortfolioRepository portfolioRepo,
        PortfolioHoldingRepository holdingRepo,
        StockTransactionRepository txRepo,
        MlClientService mlClientService
    ) {
        this.userRepo = userRepo;
        this.portfolioRepo = portfolioRepo;
        this.holdingRepo = holdingRepo;
        this.txRepo = txRepo;
        this.mlClientService = mlClientService;
    }

    @Transactional(readOnly = true)
    public List<PortfolioSummaryDto> listPortfolios(Long userId) {
        return portfolioRepo.findByUserIdOrderByIdAsc(userId).stream()
            .map(p -> new PortfolioSummaryDto(p.getId(), p.getName(), p.getDescription(), p.getTargetRisk(), p.getCreatedAt()))
            .toList();
    }

    @Transactional
    public PortfolioSummaryDto createPortfolio(Long userId, CreatePortfolioRequest req) {
        UserAccount user = userRepo.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Portfolio p = new Portfolio();
        p.setUser(user);
        p.setName(req.name().trim());
        p.setDescription(req.description() != null ? req.description().trim() : "Custom investment portfolio");
        p.setTargetRisk(req.targetRisk() != null && !req.targetRisk().isBlank()
            ? req.targetRisk().toUpperCase(Locale.ROOT)
            : user.getRiskTolerance());
        Portfolio saved = portfolioRepo.save(p);
        return new PortfolioSummaryDto(saved.getId(), saved.getName(), saved.getDescription(), saved.getTargetRisk(), saved.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPortfolioAnalytics(Long userId, Long portfolioId) {
        Portfolio portfolio = portfolioRepo.findByIdAndUserId(portfolioId, userId)
            .orElseThrow(() -> new IllegalArgumentException("Portfolio not found"));
        List<PortfolioHolding> holdings = holdingRepo.findByPortfolioIdOrderBySymbolAsc(portfolio.getId());
        Map<String, Object> analytics = new java.util.LinkedHashMap<>(
            mlClientService.computePortfolioAnalytics(holdings, portfolio.getUser().getCashBalance())
        );
        analytics.put("portfolioId", portfolio.getId());
        analytics.put("portfolioName", portfolio.getName());
        analytics.put("targetRisk", portfolio.getTargetRisk());
        return analytics;
    }

    @Transactional
    public Map<String, Object> executeTrade(Long userId, Long portfolioId, TradeRequest req) {
        Portfolio portfolio = portfolioRepo.findByIdAndUserId(portfolioId, userId)
            .orElseThrow(() -> new IllegalArgumentException("Portfolio not found"));
        UserAccount user = portfolio.getUser();

        String symbol = req.symbol().toUpperCase(Locale.ROOT).trim();
        String tradeType = req.tradeType().toUpperCase(Locale.ROOT).trim();
        if (!"BUY".equals(tradeType) && !"SELL".equals(tradeType)) {
            throw new IllegalArgumentException("tradeType must be BUY or SELL");
        }

        StockRecommendationDto analysis = mlClientService.analyzeStock(symbol);
        BigDecimal execPrice = req.price() != null
            ? req.price().setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.valueOf(analysis.currentPrice()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal qty = req.quantity().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalAmount = execPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);

        if ("BUY".equals(tradeType)) {
            if (user.getCashBalance().compareTo(totalAmount) < 0) {
                throw new IllegalArgumentException("Insufficient cash balance. Required: $" + totalAmount + ", Available: $" + user.getCashBalance());
            }
            user.setCashBalance(user.getCashBalance().subtract(totalAmount));
            userRepo.save(user);

            PortfolioHolding holding = holdingRepo.findByPortfolioIdAndSymbolIgnoreCase(portfolioId, symbol)
                .orElseGet(() -> {
                    PortfolioHolding h = new PortfolioHolding();
                    h.setPortfolio(portfolio);
                    h.setSymbol(symbol);
                    h.setCompanyName(analysis.companyName());
                    h.setSector(analysis.sector());
                    h.setQuantity(BigDecimal.ZERO);
                    h.setAvgBuyPrice(BigDecimal.ZERO);
                    return h;
                });

            BigDecimal existingCost = holding.getQuantity().multiply(holding.getAvgBuyPrice());
            BigDecimal newQty = holding.getQuantity().add(qty);
            BigDecimal weightedAvg = existingCost.add(totalAmount).divide(newQty, 2, RoundingMode.HALF_UP);
            holding.setQuantity(newQty);
            holding.setAvgBuyPrice(weightedAvg);
            holding.setUpdatedAt(Instant.now());
            holdingRepo.save(holding);
        } else {
            PortfolioHolding holding = holdingRepo.findByPortfolioIdAndSymbolIgnoreCase(portfolioId, symbol)
                .orElseThrow(() -> new IllegalArgumentException("No holding found for symbol " + symbol));
            if (holding.getQuantity().compareTo(qty) < 0) {
                throw new IllegalArgumentException("Insufficient shares to sell. Owned: " + holding.getQuantity());
            }
            BigDecimal remaining = holding.getQuantity().subtract(qty);
            if (remaining.compareTo(BigDecimal.ZERO) == 0) {
                holdingRepo.delete(holding);
            } else {
                holding.setQuantity(remaining);
                holding.setUpdatedAt(Instant.now());
                holdingRepo.save(holding);
            }
            user.setCashBalance(user.getCashBalance().add(totalAmount));
            userRepo.save(user);
        }

        StockTransaction tx = new StockTransaction();
        tx.setPortfolio(portfolio);
        tx.setSymbol(symbol);
        tx.setTradeType(tradeType);
        tx.setQuantity(qty);
        tx.setPrice(execPrice);
        tx.setTotalAmount(totalAmount);
        txRepo.save(tx);

        return getPortfolioAnalytics(userId, portfolioId);
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> listTransactions(Long userId, Long portfolioId) {
        List<StockTransaction> txs = portfolioId != null
            ? txRepo.findByPortfolioIdAndPortfolioUserIdOrderByExecutedAtDesc(portfolioId, userId)
            : txRepo.findByPortfolioUserIdOrderByExecutedAtDesc(userId);
        return txs.stream()
            .map(tx -> new TransactionDto(
                tx.getId(),
                tx.getPortfolio().getId(),
                tx.getSymbol(),
                tx.getTradeType(),
                tx.getQuantity(),
                tx.getPrice(),
                tx.getTotalAmount(),
                tx.getExecutedAt()
            ))
            .toList();
    }
}
