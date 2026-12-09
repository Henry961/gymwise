package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClassEnrollmentDTO {
    private Integer id;
    private Integer scheduleId;
    private Integer userId;
    private String userName;
    private String userEmail;
    private String userImg;
    private LocalDateTime enrollmentDate;
    private Boolean attended;
}
