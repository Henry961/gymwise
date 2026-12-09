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
@Table(name = "class_schedule")
public class ClassScheduleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id_schedule")
    private Integer id;

    @Column(name = "fk_id_class")
    private Integer classId;

    @Column(name = "fk_id_instructor")
    private Integer instructorId;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "room")
    private String room;

    @Column(name = "max_capacity")
    private Integer maxCapacity;
}
