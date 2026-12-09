package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrainingRealizedDTO {
    private Integer id;
    private Integer exerciseMachineRelationId;
    private Integer userId;
    private Integer reps;
    private Integer serie;
    private Integer restTime;
    private String note;
}
