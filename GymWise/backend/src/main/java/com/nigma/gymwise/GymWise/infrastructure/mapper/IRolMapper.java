package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.Rol;
import com.nigma.gymwise.GymWise.infrastructure.entity.RolEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.RolDTO;


@Mapper(componentModel = "spring")
public interface IRolMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "descriptionRol", target = "descriptionRol"),
    })
    Rol toRol(RolEntity entity);

    @InheritInverseConfiguration
    RolEntity toRolEntity(Rol model);

    RolDTO toDTO(Rol domain);
    Rol toDomain(RolDTO dto);
}
