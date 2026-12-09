package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.ExerciseMachineRelation;
import com.nigma.gymwise.GymWise.infrastructure.entity.ExerciseMachineRelationEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.ExerciseMachineRelationDTO;


@Mapper(componentModel = "spring")
public interface IExerciseMachineRelationMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "exerciseId", target = "exerciseId"),
            @Mapping(source = "machineId", target = "machineId"),
    })
    ExerciseMachineRelation toExerciseMachineRelation(ExerciseMachineRelationEntity entity);

    @InheritInverseConfiguration
    ExerciseMachineRelationEntity toExerciseMachineRelationEntity(ExerciseMachineRelation model);

    ExerciseMachineRelationDTO toDTO(ExerciseMachineRelation domain);
    ExerciseMachineRelation toDomain(ExerciseMachineRelationDTO dto);
}
