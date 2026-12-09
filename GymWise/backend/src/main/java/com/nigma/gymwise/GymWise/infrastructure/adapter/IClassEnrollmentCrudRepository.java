package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.infrastructure.entity.ClassEnrollmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IClassEnrollmentCrudRepository extends JpaRepository<ClassEnrollmentEntity, Integer> {

    @Query(value = "SELECT TO_CHAR(ce.enrollment_date, 'YYYY-MM-DD') AS day, COUNT(*) AS cnt " +
            "FROM class_enrollment ce " +
            "WHERE ce.enrollment_date >= (CURRENT_DATE - INTERVAL '30 days') " +
            "GROUP BY TO_CHAR(ce.enrollment_date, 'YYYY-MM-DD') " +
            "ORDER BY day", nativeQuery = true)
    List<Object[]> countEnrollmentsByDayLast30Days();

    @Query(value = "SELECT ce.pk_id_enrollment, ce.fk_id_schedule, ce.fk_id_user, " +
            "COALESCE(up.name_user || ' ' || up.last_name, 'Usuario') AS user_name, " +
            "up.email AS user_email, COALESCE(up.url_img, '') AS user_img, " +
            "ce.enrollment_date, COALESCE(ce.attended, false) AS attended " +
            "FROM class_enrollment ce " +
            "JOIN user_profile up ON ce.fk_id_user = up.pk_id_user " +
            "WHERE ce.fk_id_schedule = :scheduleId " +
            "ORDER BY ce.enrollment_date ASC", nativeQuery = true)
    List<Object[]> findEnrollmentsByScheduleId(@org.springframework.data.repository.query.Param("scheduleId") Integer scheduleId);

    boolean existsByScheduleIdAndUserId(Integer scheduleId, Integer userId);

    long countByScheduleId(Integer scheduleId);

    java.util.Optional<ClassEnrollmentEntity> findByScheduleIdAndUserId(Integer scheduleId, Integer userId);

    java.util.List<ClassEnrollmentEntity> findByUserId(Integer userId);

    void deleteByScheduleIdAndUserId(Integer scheduleId, Integer userId);
}
