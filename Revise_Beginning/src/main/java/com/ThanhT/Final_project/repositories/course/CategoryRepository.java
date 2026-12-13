package com.ThanhT.Final_project.repositories.course;

import com.ThanhT.Final_project.entities.course.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {

    boolean existsByName(String name);
}
