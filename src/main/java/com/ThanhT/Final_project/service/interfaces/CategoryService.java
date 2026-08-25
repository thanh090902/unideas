package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.CategoryCreateRequest;
import com.ThanhT.Final_project.dto.response.CategoryResponse;

import java.util.List;

public interface CategoryService {

    List<CategoryResponse> list();

    CategoryResponse create(CategoryCreateRequest request);
}
