package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.RolEntity;

@Repository
public interface IRolCrudRepository extends CrudRepository<RolEntity, Integer> {
}
