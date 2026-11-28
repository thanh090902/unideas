package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.ProfileUpdateRequest;
import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.request.UserUpdateRequest;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.enums.UserRole;

import java.util.List;
import java.util.UUID;

public interface UserService {

    PageResponse<UserResponse> list(UserRole role, int page, int size);

    UserResponse create(UserCreateRequest request);

    UserResponse update(UUID uuid, UserUpdateRequest request);

    UserResponse setSuspended(UUID uuid, boolean suspended);

    List<UserResponse> listInstructors();

    // Tu nguoi dung sua chinh ho (student/instructor/admin deu goi duoc) - khac update() o tren
    // (chi admin, chi INSTRUCTOR/ADMIN) o cho khong doi role va doi email se bat lai xac thuc.
    UserResponse updateOwnProfile(UUID currentUuid, ProfileUpdateRequest request);
}
