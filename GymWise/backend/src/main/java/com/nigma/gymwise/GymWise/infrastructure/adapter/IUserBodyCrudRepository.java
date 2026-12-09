package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;

import com.nigma.gymwise.GymWise.infrastructure.entity.UserBodyEntity;

public interface IUserBodyCrudRepository extends CrudRepository<UserBodyEntity, Integer> {
}
