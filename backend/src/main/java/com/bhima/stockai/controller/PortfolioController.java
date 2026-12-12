package com.bhima.stockai.controller;

import com.bhima.stockai.dto.Dtos.CreatePortfolioRequest;
import com.bhima.stockai.dto.Dtos.PortfolioSummaryDto;
import com.bhima.stockai.dto.Dtos.TradeRequest;
import com.bhima.stockai.dto.Dtos.TransactionDto;
import com.bhima.stockai.security.AuthInterceptor;
import com.bhima.stockai.service.PortfolioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping("/portfolios")
    public List<PortfolioSummaryDto> listPortfolios(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return portfolioService.listPortfolios(userId);
    }

    @PostMapping("/portfolios")
    public PortfolioSummaryDto createPortfolio(
        HttpServletRequest request,
        @Valid @RequestBody CreatePortfolioRequest req
    ) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return portfolioService.createPortfolio(userId, req);
    }

    @GetMapping("/portfolios/{id}/analytics")
    public Map<String, Object> getPortfolioAnalytics(
        HttpServletRequest request,
        @PathVariable Long id
    ) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return portfolioService.getPortfolioAnalytics(userId, id);
    }

    @PostMapping("/portfolios/{id}/trade")
    public Map<String, Object> executeTrade(
        HttpServletRequest request,
        @PathVariable Long id,
        @Valid @RequestBody TradeRequest req
    ) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return portfolioService.executeTrade(userId, id, req);
    }

    @GetMapping("/transactions")
    public List<TransactionDto> listTransactions(
        HttpServletRequest request,
        @RequestParam(required = false) Long portfolioId
    ) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        return portfolioService.listTransactions(userId, portfolioId);
    }
}
