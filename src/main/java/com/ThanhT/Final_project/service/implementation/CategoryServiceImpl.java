package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.dto.request.CategoryCreateRequest;
import com.ThanhT.Final_project.dto.request.CategoryUpdateRequest;
import com.ThanhT.Final_project.dto.response.CategoryResponse;
import com.ThanhT.Final_project.entities.course.CategoryEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CategoryMapper;
import com.ThanhT.Final_project.repositories.course.CategoryRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.service.interfaces.CategoryService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CategoryServiceImpl implements CategoryService {

    CategoryRepository categoryRepository;
    CourseRepository courseRepository;
    CategoryMapper categoryMapper;

    // ================= LIST =================
    @Override
    public List<CategoryResponse> list() {
        return categoryRepository.findAll().stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    // ================= CREATE =================
    @Override
    @Transactional
    public CategoryResponse create(CategoryCreateRequest request) {

        if (categoryRepository.existsByName(request.name())) {
            throw new AppException(ErrorCode.CATEGORY_ALREADY_EXISTS);
        }

        CategoryEntity category = new CategoryEntity();
        category.setName(request.name());

        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    // ================= UPDATE =================
    @Override
    @Transactional
    public CategoryResponse update(Long id, CategoryUpdateRequest request) {

        CategoryEntity category = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        if (!category.getName().equalsIgnoreCase(request.name()) && categoryRepository.existsByName(request.name())) {
            throw new AppException(ErrorCode.CATEGORY_ALREADY_EXISTS);
        }

        category.setName(request.name());

        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    // ================= DELETE (blocked if any course is still using it) =================
    @Override
    @Transactional
    public void delete(Long id) {

        CategoryEntity category = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        if (courseRepository.existsByCategory_Id(id)) {
            throw new AppException(ErrorCode.CATEGORY_IN_USE);
        }

        categoryRepository.delete(category);
    }
}
