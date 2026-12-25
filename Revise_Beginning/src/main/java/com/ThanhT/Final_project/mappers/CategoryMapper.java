package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CategoryResponse;
import com.ThanhT.Final_project.entities.course.CategoryEntity;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(CategoryEntity entity) {
        if (entity == null) return null;

        return new CategoryResponse(entity.getId(), entity.getName());
    }
}
