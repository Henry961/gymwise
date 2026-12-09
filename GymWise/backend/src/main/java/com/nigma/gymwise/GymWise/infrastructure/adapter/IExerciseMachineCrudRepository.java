package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.ExerciseMachineEntity;

@Repository
public interface IExerciseMachineCrudRepository extends CrudRepository<ExerciseMachineEntity, Integer> {
}
