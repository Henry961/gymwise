package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrainingRecommendDTO {
    private Integer id;
    private Integer userId;
    private Integer exerciseMachineRelationId;
    private Integer reps;
    private Integer serie;
    private Integer restTime;
}
