package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.IaRecommendation;
import com.nigma.gymwise.GymWise.infrastructure.entity.IaRecommendationEntity;
import org.mapstruct.Mapper;
import com.nigma.gymwise.GymWise.infrastructure.dto.IaRecommendationDTO;


@Mapper(componentModel = "spring")
public interface IIaRecommendationMapper {
    IaRecommendation toIaRecommendation(IaRecommendationEntity iaRecommendationEntity);
    IaRecommendationEntity toIaRecommendationEntity(IaRecommendation iaRecommendation);

    IaRecommendationDTO toDTO(IaRecommendation domain);
    IaRecommendation toDomain(IaRecommendationDTO dto);
}
