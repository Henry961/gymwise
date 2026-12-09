package com.nigma.gymwise.GymWise.domain.port;

import com.nigma.gymwise.GymWise.domain.model.UserMeasuresBody;

import java.util.List;
import java.util.Optional;

public interface IUserMeasuresRepository {
    void save(UserMeasuresBody userMeasuresBody);

    List<UserMeasuresBody> findAll();

    Optional<UserMeasuresBody> findById(Integer id);

    void deleteById(Integer id);
}
