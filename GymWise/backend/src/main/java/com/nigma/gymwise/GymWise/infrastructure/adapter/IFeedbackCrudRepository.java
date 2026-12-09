package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.FeedbackEntity;

@Repository
public interface IFeedbackCrudRepository extends CrudRepository<FeedbackEntity, Integer> {
}
