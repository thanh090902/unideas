package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.UserMapper;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.interfaces.UserService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserServiceImpl implements UserService {

    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;

    // ================= LIST (admin) =================
    @Override
    public PageResponse<UserResponse> list(UserRole role, int page, int size) {

        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<UserEntity> result = role != null
                ? userRepository.findByRole(role, pageable)
                : userRepository.findAll(pageable);

        return PageResponse.of(result.map(userMapper::toResponse));
    }

    // ================= CREATE (admin tao Instructor/Admin truc tiep) =================
    @Override
    @Transactional
    public UserResponse create(UserCreateRequest request) {

        if (request.role() == UserRole.STUDENT) {
            throw new AppException(ErrorCode.USER_ROLE_NOT_ALLOWED);
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        if (userRepository.existsByUsername(request.username())) {
            throw new AppException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        UserEntity user = new UserEntity();
        user.setEmail(request.email());
        user.setUsername(request.username());
        user.setFullName(request.fullName());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());

        return userMapper.toResponse(userRepository.save(user));
    }

    // ================= LIST INSTRUCTORS (public) =================
    @Override
    public List<UserResponse> listInstructors() {
        return userRepository.findByRoleOrderByFullNameAsc(UserRole.INSTRUCTOR).stream()
                .map(userMapper::toResponse)
                .toList();
    }
}
