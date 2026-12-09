package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExerciseMachineDTO {
    private Integer pkIdMch;
    private String emName;
    private String emDescription;
    private String urlImg;
    private String urlVideo;
    private String targetMuscle;
}
