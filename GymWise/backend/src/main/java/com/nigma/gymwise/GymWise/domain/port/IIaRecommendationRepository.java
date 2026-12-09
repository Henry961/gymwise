package com.nigma.gymwise.GymWise.domain.port;

import java.util.List;
import java.util.Optional;

import com.nigma.gymwise.GymWise.domain.model.IaRecommendation;

public interface IIaRecommendationRepository {
    void save(IaRecommendation iaRecommendation);

    Optional<IaRecommendation> findById(Integer id);

    List<IaRecommendation> findAll();

    List<IaRecommendation> findByUserId(Integer userId);

    void deleteById(Integer id);
}
