package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(UserEntity entity) {
        if (entity == null) return null;

        return new UserResponse(
                entity.getUuid(),
                entity.getEmail(),
                entity.getUsername(),
                entity.getFullName(),
                entity.getAvatarUrl(),
                entity.getRole(),
                entity.getSuspended(),
                entity.getActive(),
                entity.getCreatedAt(),
                entity.getLastLoginAt()
        );
    }
}
