package com.bhima.stockai.repository;

import com.bhima.stockai.model.AiRecommendationSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiRecommendationRepository extends JpaRepository<AiRecommendationSnapshot, Long> {
}
