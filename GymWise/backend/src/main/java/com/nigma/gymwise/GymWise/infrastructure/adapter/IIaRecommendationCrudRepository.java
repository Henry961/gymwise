package com.nigma.gymwise.GymWise.infrastructure.adapter;

import java.util.List;
import org.springframework.data.repository.CrudRepository;

import com.nigma.gymwise.GymWise.infrastructure.entity.IaRecommendationEntity;

public interface IIaRecommendationCrudRepository extends CrudRepository<IaRecommendationEntity, Integer> {
    List<IaRecommendationEntity> findByIdUserOrderByDateCreatedDesc(Integer idUser);
}
