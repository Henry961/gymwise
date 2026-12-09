package com.nigma.gymwise.GymWise.domain.port;

import com.nigma.gymwise.GymWise.domain.model.UserBody;

import java.util.List;
import java.util.Optional;

public interface IUserBodyRepository {
    void save(UserBody userBody);

    List<UserBody> findAll();

    Optional<UserBody> findById(Integer id);

    void deleteById(Integer id);
}
