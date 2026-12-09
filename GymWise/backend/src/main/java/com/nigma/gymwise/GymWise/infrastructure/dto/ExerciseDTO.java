package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExerciseDTO {
    private Integer id;
    private String name;
    private String description;
    private String urlImg;
    private String urlVideo;
    private String targetMuscle;
}
