package com.nigma.gymwise.GymWise.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "class_enrollment")
public class ClassEnrollmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id_enrollment")
    private Integer id;

    @Column(name = "fk_id_schedule")
    private Integer scheduleId;

    @Column(name = "fk_id_user")
    private Integer userId;

    @Column(name = "enrollment_date")
    private LocalDateTime enrollmentDate;

    @Column(name = "attended")
    private Boolean attended;
}
