package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.TrainingRecommend;
import com.nigma.gymwise.GymWise.infrastructure.entity.TrainingRecommendEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.TrainingRecommendDTO;


@Mapper(componentModel = "spring")
public interface ITrainingRecommendMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "userId", target = "userId"),
            @Mapping(source = "exerciseMachineRelationId", target = "exerciseMachineRelationId"),
            @Mapping(source = "reps", target = "reps"),
            @Mapping(source = "serie", target = "serie"),
            @Mapping(source = "restTime", target = "restTime"),
            @Mapping(source = "startDate", target = "startDate"),
            @Mapping(source = "endDate", target = "endDate"),
    })
    TrainingRecommend toTrainingRecommend(TrainingRecommendEntity entity);

    @InheritInverseConfiguration
    TrainingRecommendEntity toTrainingRecommendEntity(TrainingRecommend model);

    TrainingRecommendDTO toDTO(TrainingRecommend domain);
    TrainingRecommend toDomain(TrainingRecommendDTO dto);
}
