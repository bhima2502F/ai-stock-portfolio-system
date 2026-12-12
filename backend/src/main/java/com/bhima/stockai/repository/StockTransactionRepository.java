package com.bhima.stockai.repository;

import com.bhima.stockai.model.StockTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {
    List<StockTransaction> findByPortfolioUserIdOrderByExecutedAtDesc(Long userId);
    List<StockTransaction> findByPortfolioIdAndPortfolioUserIdOrderByExecutedAtDesc(Long portfolioId, Long userId);
}
