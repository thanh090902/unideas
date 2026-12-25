package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.UserMapper;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.implementation.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    UserRepository userRepository;
    @Mock
    UserMapper userMapper;
    @Mock
    PasswordEncoder passwordEncoder;

    @InjectMocks
    UserServiceImpl userService;

    @Test
    void create_throwsUserRoleNotAllowed_whenRoleIsStudent() {
        UserCreateRequest request = new UserCreateRequest("new@unideas.dev", "newuser", "password123", "New User", UserRole.STUDENT);

        assertThatThrownBy(() -> userService.create(request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.USER_ROLE_NOT_ALLOWED));

        verify(userRepository, never()).save(any());
    }

    @Test
    void create_throwsEmailAlreadyExists_whenEmailTaken() {
        UserCreateRequest request = new UserCreateRequest("dup@unideas.dev", "instructor2", "password123", "Instructor Two", UserRole.INSTRUCTOR);

        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> userService.create(request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));

        verify(userRepository, never()).save(any());
    }

    @Test
    void create_savesInstructorWithHashedPassword_whenValid() {
        UserCreateRequest request = new UserCreateRequest("instructor2@unideas.dev", "instructor2", "password123", "Instructor Two", UserRole.INSTRUCTOR);

        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(userRepository.existsByUsername(request.username())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("hashed");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(null, request.email(), request.username(), request.fullName(), null, UserRole.INSTRUCTOR, null, null));

        UserResponse response = userService.create(request);

        assertThat(response.role()).isEqualTo(UserRole.INSTRUCTOR);
        verify(userRepository).save(argThat(u ->
                u.getPasswordHash().equals("hashed") && u.getRole() == UserRole.INSTRUCTOR));
    }

    @Test
    void listInstructors_returnsOnlyInstructorRole() {
        UserEntity instructor = new UserEntity();
        instructor.setRole(UserRole.INSTRUCTOR);

        when(userRepository.findByRoleOrderByFullNameAsc(UserRole.INSTRUCTOR)).thenReturn(List.of(instructor));
        when(userMapper.toResponse(instructor)).thenReturn(
                new UserResponse(null, "i@unideas.dev", "instructor1", "Instructor One", null, UserRole.INSTRUCTOR, null, null));

        List<UserResponse> result = userService.listInstructors();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).role()).isEqualTo(UserRole.INSTRUCTOR);
    }

    @Test
    void list_filtersByRole_whenRoleProvided() {
        UserEntity admin = new UserEntity();
        admin.setRole(UserRole.ADMIN);
        Page<UserEntity> page = new PageImpl<>(List.of(admin));

        when(userRepository.findByRole(eq(UserRole.ADMIN), any())).thenReturn(page);
        when(userMapper.toResponse(admin)).thenReturn(
                new UserResponse(null, "a@unideas.dev", "admin1", "Admin One", null, UserRole.ADMIN, null, null));

        var result = userService.list(UserRole.ADMIN, 0, 10);

        assertThat(result.content()).hasSize(1);
        verify(userRepository, never()).findAll(any(org.springframework.data.domain.Pageable.class));
    }
}
