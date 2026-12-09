package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;

import com.nigma.gymwise.GymWise.infrastructure.entity.DietMealEntity;

public interface IDietMealCrudRepository extends CrudRepository<DietMealEntity, Integer> {
}
