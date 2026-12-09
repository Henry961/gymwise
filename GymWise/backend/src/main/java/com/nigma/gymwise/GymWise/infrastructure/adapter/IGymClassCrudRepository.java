package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.infrastructure.entity.GymClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IGymClassCrudRepository extends JpaRepository<GymClassEntity, Integer> {
}
