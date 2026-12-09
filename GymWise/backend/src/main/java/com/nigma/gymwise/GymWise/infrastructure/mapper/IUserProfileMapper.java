package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.UserProfileDTO;


@Mapper(componentModel = "spring")
public interface IUserProfileMapper {

        @Mappings({
                        @Mapping(source = "idUser", target = "idUser"),
                        @Mapping(source = "idDocumentType", target = "idDocumentType"),
                        @Mapping(source = "NDocument", target = "NDocument"),
                        @Mapping(source = "nameUser", target = "nameUser"),
                        @Mapping(source = "lastName", target = "lastName"),
                        @Mapping(source = "birthdate", target = "birthdate"),
                        @Mapping(source = "email", target = "email"),
                        @Mapping(source = "phoneNumber", target = "phoneNumber"),
                        @Mapping(source = "passwordUser", target = "passwordUser"),
                        @Mapping(source = "idRol", target = "idRol"),
                        @Mapping(source = "urlImg", target = "urlImg"),
                        @Mapping(source = "gender", target = "gender")
        })
        UserProfile toUser(UserProfileEntity userProfileEntity);

        @InheritInverseConfiguration
        UserProfileEntity toUserEntity(UserProfile userProfile);

        UserProfileDTO toDTO(UserProfile domain);
        UserProfile toDomain(UserProfileDTO dto);
}
