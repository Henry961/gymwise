package com.nigma.gymwise.GymWise.infrastructure.mapper;

import com.nigma.gymwise.GymWise.domain.model.UserRecord;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserRecordEntity;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import com.nigma.gymwise.GymWise.infrastructure.dto.UserRecordDTO;


@Mapper(componentModel = "spring")
public interface IUserRecordMapper {
    @Mappings({
            @Mapping(source = "id", target = "id"),
            @Mapping(source = "userId", target = "userId"),
            @Mapping(source = "checkInTime", target = "checkInTime"),
    })
    UserRecord toUserRecord(UserRecordEntity entity);

    @InheritInverseConfiguration
    UserRecordEntity toUserRecordEntity(UserRecord model);

    UserRecordDTO toDTO(UserRecord domain);
    UserRecord toDomain(UserRecordDTO dto);
}
