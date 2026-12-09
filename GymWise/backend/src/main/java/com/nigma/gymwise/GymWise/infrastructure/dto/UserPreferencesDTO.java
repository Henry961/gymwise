package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPreferencesDTO {
    private Integer idUserPreferences;
    private Integer idUser;
    private String goal;
    private String dietaryRestrictions;
    private String limitations;
}
