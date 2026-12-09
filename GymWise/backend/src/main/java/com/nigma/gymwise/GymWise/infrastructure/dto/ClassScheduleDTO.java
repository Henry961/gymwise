package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClassScheduleDTO {
    private Integer id;
    private Integer classId;
    private String className;
    private Integer instructorId;
    private String instructorName;
    private String instructorImg;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String room;
    private Integer maxCapacity;
    private Integer enrolledCount;
}
