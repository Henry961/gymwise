package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.UserRecordEntity;

import java.util.List;

@Repository
public interface IUserRecordCrudRepository extends JpaRepository<UserRecordEntity, Integer> {

    @Query(value = "SELECT TO_CHAR(ur.check_in_time, 'YYYY-MM-DD') AS day, COUNT(*) AS cnt " +
            "FROM user_record ur " +
            "WHERE ur.check_in_time >= (CURRENT_DATE - INTERVAL '30 days') " +
            "GROUP BY TO_CHAR(ur.check_in_time, 'YYYY-MM-DD') " +
            "ORDER BY day", nativeQuery = true)
    List<Object[]> countCheckInsByDayLast30Days();

    List<UserRecordEntity> findByUserIdOrderByCheckInTimeDesc(Integer userId);

    long countByUserId(Integer userId);
}
