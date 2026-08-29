package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.UserCreateRequest;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.enums.UserRole;

import java.util.List;

public interface UserService {

    PageResponse<UserResponse> list(UserRole role, int page, int size);

    UserResponse create(UserCreateRequest request);

    List<UserResponse> listInstructors();
}
