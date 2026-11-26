package com.example.revise.mappers;

import com.example.revise.dto.response.UserResponse;
import com.example.revise.entities.auth.UserEntity;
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
                entity.getCreatedAt(),
                entity.getLastLoginAt()
        );
    }
}
