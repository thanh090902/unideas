package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.ProfileUpdateRequest;
import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.request.UserUpdateRequest;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.UserMapper;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.implementation.UserServiceImpl;
import com.ThanhT.Final_project.service.interfaces.AuthenticationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    AuthenticationService authenticationService;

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
                new UserResponse(null, request.email(), request.username(), request.fullName(), null, UserRole.INSTRUCTOR, false, true, null, null));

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
                new UserResponse(null, "i@unideas.dev", "instructor1", "Instructor One", null, UserRole.INSTRUCTOR, false, true, null, null));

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
                new UserResponse(null, "a@unideas.dev", "admin1", "Admin One", null, UserRole.ADMIN, false, true, null, null));

        var result = userService.list(UserRole.ADMIN, 0, 10);

        assertThat(result.content()).hasSize(1);
        verify(userRepository, never()).findAll(any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void update_throwsUserRoleNotAllowed_whenRoleIsStudent() {
        UUID uuid = UUID.randomUUID();
        UserUpdateRequest request = new UserUpdateRequest("i@unideas.dev", "Instructor One", UserRole.STUDENT);

        assertThatThrownBy(() -> userService.update(uuid, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.USER_ROLE_NOT_ALLOWED));

        verify(userRepository, never()).findByUuid(any());
    }

    @Test
    void update_throwsUserNotFound_whenUuidUnknown() {
        UUID uuid = UUID.randomUUID();
        UserUpdateRequest request = new UserUpdateRequest("i@unideas.dev", "Instructor One", UserRole.INSTRUCTOR);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.update(uuid, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND));
    }

    @Test
    void update_throwsEmailAlreadyExists_whenEmailTakenByAnotherUser() {
        UUID uuid = UUID.randomUUID();
        UserEntity existing = new UserEntity();
        existing.setEmail("old@unideas.dev");
        UserUpdateRequest request = new UserUpdateRequest("taken@unideas.dev", "Instructor One", UserRole.INSTRUCTOR);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmail("taken@unideas.dev")).thenReturn(true);

        assertThatThrownBy(() -> userService.update(uuid, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));

        verify(userRepository, never()).save(any());
    }

    @Test
    void update_savesChanges_whenValid() {
        UUID uuid = UUID.randomUUID();
        UserEntity existing = new UserEntity();
        existing.setEmail("old@unideas.dev");
        existing.setFullName("Old Name");
        existing.setRole(UserRole.INSTRUCTOR);
        UserUpdateRequest request = new UserUpdateRequest("old@unideas.dev", "New Name", UserRole.ADMIN);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(uuid, "old@unideas.dev", "x", "New Name", null, UserRole.ADMIN, false, true, null, null));

        UserResponse response = userService.update(uuid, request);

        assertThat(response.fullName()).isEqualTo("New Name");
        assertThat(response.role()).isEqualTo(UserRole.ADMIN);
        verify(userRepository, never()).existsByEmail(any());
    }

    @Test
    void setSuspended_throwsCannotSuspendSelf_whenSuspendingOwnAccount() {
        UUID uuid = UUID.randomUUID();
        UserEntity self = new UserEntity();
        self.setId(1L);
        UserEntity current = new UserEntity();
        current.setId(1L);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(self));
        when(currentUserProvider.getCurrentUser()).thenReturn(current);

        assertThatThrownBy(() -> userService.setSuspended(uuid, true))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CANNOT_SUSPEND_SELF));

        verify(userRepository, never()).save(any());
    }

    @Test
    void setSuspended_suspendsOtherUser_whenNotSelf() {
        UUID uuid = UUID.randomUUID();
        UserEntity target = new UserEntity();
        target.setId(2L);
        UserEntity current = new UserEntity();
        current.setId(1L);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(target));
        when(currentUserProvider.getCurrentUser()).thenReturn(current);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(uuid, "x@unideas.dev", "x", "X", null, UserRole.INSTRUCTOR, true, true, null, null));

        UserResponse response = userService.setSuspended(uuid, true);

        assertThat(response.suspended()).isTrue();
        verify(userRepository).save(argThat(UserEntity::getSuspended));
    }

    @Test
    void setSuspended_unsuspendsWithoutSelfCheck_whenUnsuspending() {
        UUID uuid = UUID.randomUUID();
        UserEntity target = new UserEntity();
        target.setId(1L);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(target));
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(uuid, "x@unideas.dev", "x", "X", null, UserRole.INSTRUCTOR, false, true, null, null));

        UserResponse response = userService.setSuspended(uuid, false);

        assertThat(response.suspended()).isFalse();
        verify(currentUserProvider, never()).getCurrentUser();
    }

    @Test
    void update_triggersReverification_whenEmailChanged() {
        UUID uuid = UUID.randomUUID();
        UserEntity existing = new UserEntity();
        existing.setUuid(uuid);
        existing.setEmail("old@unideas.dev");
        existing.setFullName("Old Name");
        existing.setRole(UserRole.INSTRUCTOR);
        existing.setActive(true);
        UserUpdateRequest request = new UserUpdateRequest("new@unideas.dev", "Old Name", UserRole.INSTRUCTOR);

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmail("new@unideas.dev")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(uuid, "new@unideas.dev", "x", "Old Name", null, UserRole.INSTRUCTOR, false, false, null, null));

        userService.update(uuid, request);

        assertThat(existing.getActive()).isFalse();
        verify(authenticationService).sendVerificationEmail(uuid);
    }

    @Test
    void updateOwnProfile_updatesNameOnly_whenEmailUnchanged() {
        UUID uuid = UUID.randomUUID();
        UserEntity self = new UserEntity();
        self.setUuid(uuid);
        self.setEmail("me@unideas.dev");
        self.setFullName("Old Name");
        self.setActive(true);
        ProfileUpdateRequest request = new ProfileUpdateRequest("New Name", "me@unideas.dev");

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(self));
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(uuid, "me@unideas.dev", "x", "New Name", null, UserRole.STUDENT, false, true, null, null));

        UserResponse response = userService.updateOwnProfile(uuid, request);

        assertThat(response.fullName()).isEqualTo("New Name");
        assertThat(self.getActive()).isTrue();
        verify(authenticationService, never()).sendVerificationEmail(any());
    }

    @Test
    void updateOwnProfile_triggersReverification_whenEmailChanged() {
        UUID uuid = UUID.randomUUID();
        UserEntity self = new UserEntity();
        self.setUuid(uuid);
        self.setEmail("old@unideas.dev");
        self.setFullName("Name");
        self.setActive(true);
        ProfileUpdateRequest request = new ProfileUpdateRequest("Name", "new@unideas.dev");

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(self));
        when(userRepository.existsByEmail("new@unideas.dev")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any())).thenReturn(
                new UserResponse(uuid, "new@unideas.dev", "x", "Name", null, UserRole.STUDENT, false, false, null, null));

        userService.updateOwnProfile(uuid, request);

        assertThat(self.getActive()).isFalse();
        verify(authenticationService).sendVerificationEmail(uuid);
    }

    @Test
    void updateOwnProfile_throwsEmailAlreadyExists_whenEmailTakenByAnotherUser() {
        UUID uuid = UUID.randomUUID();
        UserEntity self = new UserEntity();
        self.setUuid(uuid);
        self.setEmail("old@unideas.dev");
        ProfileUpdateRequest request = new ProfileUpdateRequest("Name", "taken@unideas.dev");

        when(userRepository.findByUuid(uuid)).thenReturn(Optional.of(self));
        when(userRepository.existsByEmail("taken@unideas.dev")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateOwnProfile(uuid, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));

        verify(userRepository, never()).save(any());
        verify(authenticationService, never()).sendVerificationEmail(any());
    }
}
