package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.Exercise;
import com.nigma.gymwise.GymWise.infrastructure.entity.ExerciseEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.ExerciseDTO;


@Mapper(componentModel = "spring")
public interface IExerciseMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "name", target = "name"),
            @Mapping(source = "description", target = "description"),
            @Mapping(source = "urlImg", target = "urlImg"),
            @Mapping(source = "urlVideo", target = "urlVideo"),
            @Mapping(source = "targetMuscle", target = "targetMuscle")
    })
    Exercise toExercise(ExerciseEntity entity);

    @InheritInverseConfiguration
    ExerciseEntity toExerciseEntity(Exercise model);

    ExerciseDTO toDTO(Exercise domain);
    Exercise toDomain(ExerciseDTO dto);
}
