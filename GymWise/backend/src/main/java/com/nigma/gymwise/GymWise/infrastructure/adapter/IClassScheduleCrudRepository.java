package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.infrastructure.entity.ClassScheduleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface IClassScheduleCrudRepository extends JpaRepository<ClassScheduleEntity, Integer> {

    @Query("SELECT s FROM ClassScheduleEntity s WHERE s.instructorId = :instructorId AND s.startTime < :endTime AND s.endTime > :startTime AND (:excludeId IS NULL OR s.id <> :excludeId)")
    List<ClassScheduleEntity> findOverlappingInstructorSchedules(
            @org.springframework.data.repository.query.Param("instructorId") Integer instructorId,
            @org.springframework.data.repository.query.Param("startTime") LocalDateTime startTime,
            @org.springframework.data.repository.query.Param("endTime") LocalDateTime endTime,
            @org.springframework.data.repository.query.Param("excludeId") Integer excludeId);

    @Query("SELECT s FROM ClassScheduleEntity s WHERE LOWER(TRIM(s.room)) = LOWER(TRIM(:room)) AND s.startTime < :endTime AND s.endTime > :startTime AND (:excludeId IS NULL OR s.id <> :excludeId)")
    List<ClassScheduleEntity> findOverlappingRoomSchedules(
            @org.springframework.data.repository.query.Param("room") String room,
            @org.springframework.data.repository.query.Param("startTime") LocalDateTime startTime,
            @org.springframework.data.repository.query.Param("endTime") LocalDateTime endTime,
            @org.springframework.data.repository.query.Param("excludeId") Integer excludeId);

    @Query("SELECT s FROM ClassScheduleEntity s JOIN ClassEnrollmentEntity ce ON ce.scheduleId = s.id WHERE ce.userId = :userId AND s.startTime < :endTime AND s.endTime > :startTime")
    List<ClassScheduleEntity> findOverlappingStudentSchedules(
            @org.springframework.data.repository.query.Param("userId") Integer userId,
            @org.springframework.data.repository.query.Param("startTime") LocalDateTime startTime,
            @org.springframework.data.repository.query.Param("endTime") LocalDateTime endTime);

    @Query("SELECT s FROM ClassScheduleEntity s WHERE s.instructorId = :instructorId AND s.startTime < :dayEnd AND s.endTime > :dayStart")
    List<ClassScheduleEntity> findSchedulesByInstructorBetween(
            @org.springframework.data.repository.query.Param("instructorId") Integer instructorId,
            @org.springframework.data.repository.query.Param("dayStart") LocalDateTime dayStart,
            @org.springframework.data.repository.query.Param("dayEnd") LocalDateTime dayEnd);

    @Query(value = "SELECT cs.pk_id_schedule, gc.class_name, " +
            "COALESCE(up.name_user || ' ' || up.last_name, 'Instructor') AS instructor_name, " +
            "cs.room, cs.start_time, cs.max_capacity, " +
            "(SELECT COUNT(*) FROM class_enrollment ce WHERE ce.fk_id_schedule = cs.pk_id_schedule) AS enrolled_count " +
            "FROM class_schedule cs " +
            "JOIN gym_class gc ON cs.fk_id_class = gc.pk_id_class " +
            "LEFT JOIN user_profile up ON cs.fk_id_instructor = up.pk_id_user " +
            "ORDER BY cs.start_time DESC LIMIT 4", nativeQuery = true)
    List<Object[]> findUpcomingClassesSummary();

    @Query(value = "SELECT cs.pk_id_schedule, gc.pk_id_class, gc.class_name, " +
            "cs.fk_id_instructor, COALESCE(up.name_user || ' ' || up.last_name, 'Instructor') AS instructor_name, " +
            "COALESCE(up.url_img, '') AS instructor_img, " +
            "cs.start_time, cs.end_time, cs.room, cs.max_capacity, " +
            "(SELECT COUNT(*) FROM class_enrollment ce WHERE ce.fk_id_schedule = cs.pk_id_schedule) AS enrolled_count " +
            "FROM class_schedule cs " +
            "JOIN gym_class gc ON cs.fk_id_class = gc.pk_id_class " +
            "LEFT JOIN user_profile up ON cs.fk_id_instructor = up.pk_id_user " +
            "ORDER BY cs.start_time ASC", nativeQuery = true)
    List<Object[]> findAllSchedulesDetailed();

    @Query(value = "SELECT cs.pk_id_schedule, gc.pk_id_class, gc.class_name, " +
            "cs.fk_id_instructor, COALESCE(up.name_user || ' ' || up.last_name, 'Instructor') AS instructor_name, " +
            "COALESCE(up.url_img, '') AS instructor_img, " +
            "cs.start_time, cs.end_time, cs.room, cs.max_capacity, " +
            "(SELECT COUNT(*) FROM class_enrollment ce WHERE ce.fk_id_schedule = cs.pk_id_schedule) AS enrolled_count " +
            "FROM class_schedule cs " +
            "JOIN gym_class gc ON cs.fk_id_class = gc.pk_id_class " +
            "LEFT JOIN user_profile up ON cs.fk_id_instructor = up.pk_id_user " +
            "WHERE cs.pk_id_schedule = :id", nativeQuery = true)
    List<Object[]> findScheduleDetailedById(@org.springframework.data.repository.query.Param("id") Integer id);

    @Query(value = "SELECT cs.pk_id_schedule, gc.pk_id_class, gc.class_name, " +
            "cs.fk_id_instructor, COALESCE(up.name_user || ' ' || up.last_name, 'Instructor') AS instructor_name, " +
            "COALESCE(up.url_img, '') AS instructor_img, " +
            "cs.start_time, cs.end_time, cs.room, cs.max_capacity, " +
            "(SELECT COUNT(*) FROM class_enrollment ce WHERE ce.fk_id_schedule = cs.pk_id_schedule) AS enrolled_count, " +
            "(SELECT COUNT(*) FROM class_enrollment ce WHERE ce.fk_id_schedule = cs.pk_id_schedule AND ce.attended = true) AS attended_count, " +
            "(SELECT COUNT(*) FROM class_enrollment ce WHERE ce.fk_id_schedule = cs.pk_id_schedule AND (ce.attended = false OR ce.attended IS NULL)) AS absent_count " +
            "FROM class_schedule cs " +
            "JOIN gym_class gc ON cs.fk_id_class = gc.pk_id_class " +
            "LEFT JOIN user_profile up ON cs.fk_id_instructor = up.pk_id_user " +
            "WHERE cs.start_time >= :startTime AND cs.start_time <= :endTime " +
            "ORDER BY cs.start_time DESC", nativeQuery = true)
    List<Object[]> findSchedulesWithAttendanceByDateRange(
            @org.springframework.data.repository.query.Param("startTime") java.time.LocalDateTime startTime,
            @org.springframework.data.repository.query.Param("endTime") java.time.LocalDateTime endTime);
}
