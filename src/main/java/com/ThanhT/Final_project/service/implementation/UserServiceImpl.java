package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.ProfileUpdateRequest;
import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.request.UserUpdateRequest;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.UserMapper;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.interfaces.AuthenticationService;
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
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserServiceImpl implements UserService {

    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    CurrentUserProvider currentUserProvider;
    AuthenticationService authenticationService;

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

    // ================= UPDATE (admin sua Instructor/Admin) =================
    @Override
    @Transactional
    public UserResponse update(UUID uuid, UserUpdateRequest request) {

        if (request.role() == UserRole.STUDENT) {
            throw new AppException(ErrorCode.USER_ROLE_NOT_ALLOWED);
        }

        UserEntity user = userRepository.findByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        boolean emailChanged = !user.getEmail().equalsIgnoreCase(request.email());
        if (emailChanged && userRepository.existsByEmail(request.email())) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setRole(request.role());

        // Admin doi email thay nguoi dung cung phai bat lai xac thuc - giu nhat quan voi
        // updateOwnProfile(), tranh truong hop admin go nham email ma khong ai biet.
        if (emailChanged) {
            user.setActive(false);
        }

        UserEntity saved = userRepository.save(user);
        if (emailChanged) {
            authenticationService.sendVerificationEmail(saved.getUuid());
        }

        return userMapper.toResponse(saved);
    }

    // ================= UPDATE OWN PROFILE (student/instructor/admin tu sua chinh ho) =================
    @Override
    @Transactional
    public UserResponse updateOwnProfile(UUID currentUuid, ProfileUpdateRequest request) {

        UserEntity user = userRepository.findByUuid(currentUuid)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        boolean emailChanged = !user.getEmail().equalsIgnoreCase(request.email());
        if (emailChanged && userRepository.existsByEmail(request.email())) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        user.setFullName(request.fullName());
        user.setEmail(request.email());

        // Doi email = coi nhu chua xac thuc dia chi moi, tai su dung dung luong email dang ky
        // (xem AuthenticationServiceImpl.sendVerificationEmail) - khong dang xuat session hien tai,
        // chi chan lan login tiep theo cho den khi xac thuc (giong han che da chap nhan cua suspended).
        if (emailChanged) {
            user.setActive(false);
        }

        UserEntity saved = userRepository.save(user);
        if (emailChanged) {
            authenticationService.sendVerificationEmail(saved.getUuid());
        }

        return userMapper.toResponse(saved);
    }

    // ================= SUSPEND / UNSUSPEND (admin khoa-mo tai khoan) =================
    @Override
    @Transactional
    public UserResponse setSuspended(UUID uuid, boolean suspended) {

        UserEntity user = userRepository.findByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        if (suspended && user.getId().equals(currentUserProvider.getCurrentUser().getId())) {
            throw new AppException(ErrorCode.CANNOT_SUSPEND_SELF);
        }

        user.setSuspended(suspended);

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
