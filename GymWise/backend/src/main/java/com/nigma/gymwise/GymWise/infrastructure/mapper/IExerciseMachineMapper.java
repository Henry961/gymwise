package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.ExerciseMachine;
import com.nigma.gymwise.GymWise.infrastructure.entity.ExerciseMachineEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.ExerciseMachineDTO;

@Mapper(componentModel = "spring")
public interface IExerciseMachineMapper {

    @Mappings({
            @Mapping(source = "pkIdMch", target = "pkIdMch"),
            @Mapping(source = "emName", target = "emName"),
            @Mapping(source = "emDescription", target = "emDescription"),
            @Mapping(source = "urlImg", target = "urlImg"),
            @Mapping(source = "urlVideo", target = "urlVideo"),
            @Mapping(source = "targetMuscle", target = "targetMuscle")
    })
    ExerciseMachine toExerciseMachine(ExerciseMachineEntity entity);

    @InheritInverseConfiguration
    ExerciseMachineEntity toExerciseMachineEntity(ExerciseMachine model);

    ExerciseMachineDTO toDTO(ExerciseMachine domain);
    ExerciseMachine toDomain(ExerciseMachineDTO dto);
}
