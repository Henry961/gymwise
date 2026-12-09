package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.infrastructure.entity.VipTrainingSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Repository
public interface IVipTrainingSessionCrudRepository extends JpaRepository<VipTrainingSessionEntity, Integer> {

    List<VipTrainingSessionEntity> findBySessionDateBetweenOrderBySessionDateDescStartTimeAsc(LocalDate startDate, LocalDate endDate);

    List<VipTrainingSessionEntity> findBySessionDateOrderByStartTimeAsc(LocalDate sessionDate);

    List<VipTrainingSessionEntity> findByTrainerIdOrderBySessionDateDescStartTimeAsc(Integer trainerId);

    List<VipTrainingSessionEntity> findByTrainerIdAndSessionDateOrderByStartTimeAsc(Integer trainerId, LocalDate sessionDate);

    List<VipTrainingSessionEntity> findByUserIdOrderBySessionDateDescStartTimeAsc(Integer userId);

    @Query("SELECT s FROM VipTrainingSessionEntity s WHERE s.trainerId = :trainerId AND s.sessionDate = :sessionDate AND s.status <> 'CANCELLED' AND ((s.startTime < :endTime AND s.endTime > :startTime)) AND (:excludeId IS NULL OR s.id <> :excludeId)")
    List<VipTrainingSessionEntity> findOverlappingTrainerSessions(
            @Param("trainerId") Integer trainerId,
            @Param("sessionDate") LocalDate sessionDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("excludeId") Integer excludeId
    );

    @Query("SELECT s FROM VipTrainingSessionEntity s WHERE s.userId = :userId AND s.sessionDate = :sessionDate AND s.status <> 'CANCELLED' AND ((s.startTime < :endTime AND s.endTime > :startTime)) AND (:excludeId IS NULL OR s.id <> :excludeId)")
    List<VipTrainingSessionEntity> findOverlappingClientSessions(
            @Param("userId") Integer userId,
            @Param("sessionDate") LocalDate sessionDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("excludeId") Integer excludeId
    );

    List<VipTrainingSessionEntity> findByRecurringGroupIdOrderBySessionDateAscStartTimeAsc(String recurringGroupId);

    List<VipTrainingSessionEntity> findByRecurringGroupIdAndSessionDateGreaterThanEqual(String recurringGroupId, LocalDate sessionDate);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM VipTrainingSessionEntity s WHERE s.recurringGroupId = :groupId AND s.sessionDate >= :fromDate")
    void deleteByRecurringGroupIdFromDate(@Param("groupId") String groupId, @Param("fromDate") LocalDate fromDate);
}
