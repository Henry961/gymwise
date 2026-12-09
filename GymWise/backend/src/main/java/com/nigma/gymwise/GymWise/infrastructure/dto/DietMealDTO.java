package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DietMealDTO {
    private Integer id;
    private Integer dietPlanId;
    private String mealType;
    private String name;
    private Integer calories;
    private Integer protein;
    private Integer carbs;
    private Integer fat;
}
