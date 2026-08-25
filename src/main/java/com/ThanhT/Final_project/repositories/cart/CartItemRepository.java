package com.ThanhT.Final_project.repositories.cart;

import com.ThanhT.Final_project.entities.cart.CartItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItemEntity, Long> {

    List<CartItemEntity> findByCartId(Long cartId);

    Optional<CartItemEntity> findByCartIdAndCourseId(Long cartId, Long courseId);

    boolean existsByCartIdAndCourseId(Long cartId, Long courseId);

    void deleteByCartId(Long cartId);
}
