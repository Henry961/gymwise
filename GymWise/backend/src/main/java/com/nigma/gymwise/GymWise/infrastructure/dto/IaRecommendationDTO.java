package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IaRecommendationDTO {
    private Integer idIaRecommendation;
    private Integer idUser;
    private String recommendationText;
    private Date dateCreated;
}
