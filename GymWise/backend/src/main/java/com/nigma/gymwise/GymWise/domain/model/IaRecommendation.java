package com.nigma.gymwise.GymWise.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IaRecommendation {
    private Integer idIaRecommendation;
    private Integer idUser;
    private String recommendationText;
    private Date dateCreated;
}
