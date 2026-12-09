package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.ExerciseEntity;

@Repository
public interface IExerciseCrudRepository extends CrudRepository<ExerciseEntity, Integer> {
}
