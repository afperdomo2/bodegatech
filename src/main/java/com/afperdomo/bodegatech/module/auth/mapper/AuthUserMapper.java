package com.afperdomo.bodegatech.module.auth.mapper;

import com.afperdomo.bodegatech.module.auth.dto.response.AuthUserDto;
import com.afperdomo.bodegatech.module.user.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AuthUserMapper {

    AuthUserDto toDto(User user);
}
