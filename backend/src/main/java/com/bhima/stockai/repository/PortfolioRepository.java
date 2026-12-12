package com.bhima.stockai.repository;

import com.bhima.stockai.model.Portfolio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PortfolioRepository extends JpaRepository<Portfolio, Long> {
    List<Portfolio> findByUserIdOrderByIdAsc(Long userId);
    Optional<Portfolio> findByIdAndUserId(Long id, Long userId);
}
