package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import com.nigma.gymwise.GymWise.infrastructure.entity.UserMeasuresEntity;

import java.util.List;

public interface IUserMeasuresCrudRepository extends CrudRepository<UserMeasuresEntity, Integer> {

    @Query("SELECT m FROM UserMeasuresEntity m WHERE m.idUser = :idUser ORDER BY m.dateCreated DESC NULLS LAST, m.idProgress DESC")
    List<UserMeasuresEntity> findMeasuresHistoryByUserId(@Param("idUser") Integer idUser);

}
