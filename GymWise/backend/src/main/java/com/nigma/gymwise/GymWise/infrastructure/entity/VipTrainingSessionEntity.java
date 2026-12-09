package com.nigma.gymwise.GymWise.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "vip_training_session")
public class VipTrainingSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id_session")
    private Integer id;

    @Column(name = "fk_id_user", nullable = false)
    private Integer userId;

    @Column(name = "fk_id_trainer", nullable = false)
    private Integer trainerId;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "status", length = 30)
    private String status;

    @Column(name = "notes")
    private String notes;

    @Column(name = "recurring_group_id", length = 36)
    private String recurringGroupId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
