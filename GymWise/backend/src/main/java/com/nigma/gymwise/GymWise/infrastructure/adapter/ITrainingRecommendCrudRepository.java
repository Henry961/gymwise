package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.TrainingRecommendEntity;

@Repository
public interface ITrainingRecommendCrudRepository extends CrudRepository<TrainingRecommendEntity, Integer> {
}
