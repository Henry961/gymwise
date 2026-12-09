package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.UserPreferences;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserPreferencesEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.UserPreferencesDTO;


@Mapper(componentModel = "spring")
public interface IUserPreferencesMapper {

        @Mappings({
                        @Mapping(source = "idUserPreferences", target = "idUserPreferences"),
                        @Mapping(source = "idUser", target = "idUser"),
                        @Mapping(source = "goal", target = "goal"),
                        @Mapping(source = "dietaryRestrictions", target = "dietaryRestrictions"),
                        @Mapping(source = "limitations", target = "limitations")
        })
        UserPreferences toUserPreferences(UserPreferencesEntity userPreferencesEntity);

        @InheritInverseConfiguration
        UserPreferencesEntity toUserPreferencesEntity(UserPreferences userPreferences);


    UserPreferencesDTO toDTO(UserPreferences domain);
    UserPreferences toDomain(UserPreferencesDTO dto);
}
