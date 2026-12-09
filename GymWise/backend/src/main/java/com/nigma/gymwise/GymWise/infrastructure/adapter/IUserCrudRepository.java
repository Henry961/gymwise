package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.constants.QueryConstants;
import com.nigma.gymwise.GymWise.infrastructure.dto.FindDataPlanUserDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IUserCrudRepository extends CrudRepository<UserProfileEntity, Integer> {

    @Query(value = QueryConstants.userFindEmailDateExpired, nativeQuery = true)
    List<String> findEmailDateExpired();

    @Query(value = QueryConstants.findDataPlanUser, nativeQuery = true)
    FindDataPlanUserDTO findDataPlanUser(@Param("email") String email);

    List<UserProfileEntity> findByEmail(String email);

    List<UserProfileEntity> findByPhoneNumber(String phoneNumber);

    @Query("SELECT u FROM UserProfileEntity u WHERE u.nDocument = :nDocument")
    List<UserProfileEntity> findByNDocument(@Param("nDocument") String nDocument);

    @Query(value = "SELECT COUNT(*) FROM user_profile WHERE fk_id_rol = 3 AND date_created >= DATE_TRUNC('month', CURRENT_DATE)", nativeQuery = true)
    long countNewSignupsThisMonth();

    @Query("SELECT u FROM UserProfileEntity u WHERE u.idRol = 2")
    List<UserProfileEntity> findTrainers();

    @Query("SELECT u FROM UserProfileEntity u WHERE u.idRol = 3")
    List<UserProfileEntity> findClients();
}
