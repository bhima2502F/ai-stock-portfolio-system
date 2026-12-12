package com.bhima.stockai.repository;

import com.bhima.stockai.model.PortfolioHolding;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PortfolioHoldingRepository extends JpaRepository<PortfolioHolding, Long> {
    List<PortfolioHolding> findByPortfolioIdOrderBySymbolAsc(Long portfolioId);
    Optional<PortfolioHolding> findByPortfolioIdAndSymbolIgnoreCase(Long portfolioId, String symbol);
}
