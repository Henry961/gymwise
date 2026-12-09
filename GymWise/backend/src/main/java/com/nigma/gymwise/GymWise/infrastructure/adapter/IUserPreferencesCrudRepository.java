package com.nigma.gymwise.GymWise.infrastructure.adapter;

import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

import com.nigma.gymwise.GymWise.infrastructure.entity.UserPreferencesEntity;

public interface IUserPreferencesCrudRepository extends CrudRepository<UserPreferencesEntity, Integer> {
    Optional<UserPreferencesEntity> findByIdUser(Integer idUser);
}
