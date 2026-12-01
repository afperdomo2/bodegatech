package com.afperdomo.bodegatech.module.user.mapper;

import com.afperdomo.bodegatech.module.user.dto.request.UpdateUserRequest;
import com.afperdomo.bodegatech.module.user.dto.response.UserDetail;
import com.afperdomo.bodegatech.module.user.dto.response.UserDto;
import com.afperdomo.bodegatech.module.user.dto.response.UserSummaryDto;
import com.afperdomo.bodegatech.module.user.entity.User;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    UserSummaryDto toSummaryDto(User user);

    UserDto toDto(User user);

    UserDetail toDetail(User user);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(UpdateUserRequest request, @MappingTarget User user);
}
