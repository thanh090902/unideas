package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.dto.request.CategoryCreateRequest;
import com.ThanhT.Final_project.dto.request.CategoryUpdateRequest;
import com.ThanhT.Final_project.dto.response.CategoryResponse;
import com.ThanhT.Final_project.entities.course.CategoryEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CategoryMapper;
import com.ThanhT.Final_project.repositories.course.CategoryRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.service.implementation.CategoryServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    CategoryRepository categoryRepository;
    @Mock
    CourseRepository courseRepository;
    @Mock
    CategoryMapper categoryMapper;

    @InjectMocks
    CategoryServiceImpl categoryService;

    @Test
    void create_throwsAlreadyExists_whenNameTaken() {
        CategoryCreateRequest request = new CategoryCreateRequest("Coding");
        when(categoryRepository.existsByName("Coding")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create(request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CATEGORY_ALREADY_EXISTS));

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void create_savesCategory_whenNameIsNew() {
        CategoryCreateRequest request = new CategoryCreateRequest("New Category");
        when(categoryRepository.existsByName("New Category")).thenReturn(false);
        when(categoryRepository.save(any(CategoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryMapper.toResponse(any())).thenReturn(new CategoryResponse(1L, "New Category"));

        CategoryResponse response = categoryService.create(request);

        assertThat(response.name()).isEqualTo("New Category");
    }

    @Test
    void update_throwsNotFound_whenIdUnknown() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(99L, new CategoryUpdateRequest("Renamed")))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CATEGORY_NOT_FOUND));
    }

    @Test
    void update_throwsAlreadyExists_whenRenamingToTakenName() {
        CategoryEntity existing = new CategoryEntity();
        existing.setId(1L);
        existing.setName("Coding");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByName("Databases")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.update(1L, new CategoryUpdateRequest("Databases")))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CATEGORY_ALREADY_EXISTS));

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_allowsKeepingSameName() {
        CategoryEntity existing = new CategoryEntity();
        existing.setId(1L);
        existing.setName("Coding");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.save(any(CategoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryMapper.toResponse(any())).thenReturn(new CategoryResponse(1L, "Coding"));

        CategoryResponse response = categoryService.update(1L, new CategoryUpdateRequest("Coding"));

        assertThat(response.name()).isEqualTo("Coding");
        verify(categoryRepository, never()).existsByName(any());
    }

    @Test
    void delete_throwsCategoryInUse_whenCourseReferencesIt() {
        CategoryEntity existing = new CategoryEntity();
        existing.setId(1L);
        existing.setName("Coding");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByCategory_Id(1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CATEGORY_IN_USE));

        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void delete_removesCategory_whenNotInUse() {
        CategoryEntity existing = new CategoryEntity();
        existing.setId(1L);
        existing.setName("Coding");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByCategory_Id(1L)).thenReturn(false);

        categoryService.delete(1L);

        verify(categoryRepository).delete(existing);
    }

    @Test
    void list_returnsAllCategories() {
        CategoryEntity category = new CategoryEntity();
        category.setId(1L);
        category.setName("Coding");

        when(categoryRepository.findAll()).thenReturn(List.of(category));
        when(categoryMapper.toResponse(category)).thenReturn(new CategoryResponse(1L, "Coding"));

        List<CategoryResponse> result = categoryService.list();

        assertThat(result).hasSize(1);
    }
}
