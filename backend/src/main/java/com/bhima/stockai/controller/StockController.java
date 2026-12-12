package com.bhima.stockai.controller;

import com.bhima.stockai.dto.Dtos.StockRecommendationDto;
import com.bhima.stockai.service.MlClientService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class StockController {

    private final MlClientService mlClientService;

    public StockController(MlClientService mlClientService) {
        this.mlClientService = mlClientService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "stock-portfolio-backend");
    }

    @GetMapping("/stocks/recommendations")
    public List<StockRecommendationDto> recommendations(
        @RequestParam(defaultValue = "ALL") String riskProfile,
        @RequestParam(defaultValue = "ALL") String market,
        @RequestParam(defaultValue = "12") int limit
    ) {
        return mlClientService.getRecommendations(riskProfile, market, limit);
    }

    @GetMapping("/stocks/{symbol}/analysis")
    public StockRecommendationDto analyzeStock(@PathVariable String symbol) {
        return mlClientService.analyzeStock(symbol);
    }
}
