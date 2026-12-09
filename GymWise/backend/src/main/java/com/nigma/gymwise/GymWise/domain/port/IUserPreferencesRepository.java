package com.nigma.gymwise.GymWise.domain.port;

import com.nigma.gymwise.GymWise.domain.model.UserPreferences;

import java.util.List;
import java.util.Optional;

public interface IUserPreferencesRepository {
    void save(UserPreferences userPreferences);

    List<UserPreferences> findAll();

    Optional<UserPreferences> findById(Integer id);

    void deleteById(Integer id);
}
