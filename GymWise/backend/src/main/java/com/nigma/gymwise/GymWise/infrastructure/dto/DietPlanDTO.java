package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DietPlanDTO {
    private Integer id;
    private Integer userId;
    private Integer caloriesTarget;
    private Integer proteinTarget;
    private Integer fatTarget;
}
