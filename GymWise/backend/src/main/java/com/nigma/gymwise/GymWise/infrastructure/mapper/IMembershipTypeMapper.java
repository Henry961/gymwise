package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.MembershipType;
import com.nigma.gymwise.GymWise.infrastructure.entity.MembershipTypeEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.MembershipTypeDTO;


@Mapper(componentModel = "spring")
public interface IMembershipTypeMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "abbreviation", target = "abbreviation"),
            @Mapping(source = "nameMembership", target = "nameMembership"),
    })
    MembershipType toMembershipType(MembershipTypeEntity entity);

    @InheritInverseConfiguration
    MembershipTypeEntity toMembershipTypeEntity(MembershipType model);

    MembershipTypeDTO toDTO(MembershipType domain);
    MembershipType toDomain(MembershipTypeDTO dto);
}
