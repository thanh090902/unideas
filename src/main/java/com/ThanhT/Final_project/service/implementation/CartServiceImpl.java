package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CartAddItemRequest;
import com.ThanhT.Final_project.dto.response.CartResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.cart.CartEntity;
import com.ThanhT.Final_project.entities.cart.CartItemEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.CourseStatus;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CartMapper;
import com.ThanhT.Final_project.repositories.cart.CartItemRepository;
import com.ThanhT.Final_project.repositories.cart.CartRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.interfaces.CartService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CartServiceImpl implements CartService {

    CartRepository cartRepository;
    CartItemRepository cartItemRepository;
    CourseRepository courseRepository;
    EnrollmentRepository enrollmentRepository;
    CartMapper cartMapper;
    CurrentUserProvider currentUserProvider;

    // MVP supports only a single currency (courses.currency defaults to USD) - simplified, multi-currency carts not yet supported.
    private static final String DEFAULT_CURRENCY = "USD";

    // ================= GET CART =================
    @Override
    @Transactional
    public CartResponse getCart() {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        List<CartItemEntity> items = cartRepository.findByUserId(currentUser.getId())
                .map(cart -> cartItemRepository.findByCartId(cart.getId()))
                .orElseGet(List::of);

        String currency = items.isEmpty() ? DEFAULT_CURRENCY : items.get(0).getCourse().getCurrency();

        return cartMapper.toResponse(items, currency);
    }

    // ================= ADD ITEM =================
    @Override
    @Transactional
    public CartResponse addItem(CartAddItemRequest request) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        CourseEntity course = courseRepository.findByUuid(request.courseId())
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_FOUND);
        }
        if (course.getIsFree()) {
            throw new AppException(ErrorCode.CANNOT_ADD_FREE_COURSE_TO_CART);
        }
        if (enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId())) {
            throw new AppException(ErrorCode.COURSE_ALREADY_OWNED);
        }

        // Lazily create the cart - only insert when the user adds their first course.
        CartEntity cart = cartRepository.findByUserId(currentUser.getId())
                .orElseGet(() -> {
                    CartEntity created = new CartEntity();
                    created.setUser(currentUser);
                    return cartRepository.save(created);
                });

        if (cartItemRepository.existsByCartIdAndCourseId(cart.getId(), course.getId())) {
            throw new AppException(ErrorCode.COURSE_ALREADY_IN_CART);
        }

        CartItemEntity item = new CartItemEntity();
        item.setCart(cart);
        item.setCourse(course);
        item.setUnitPriceSnapshot(course.getPrice());
        cartItemRepository.save(item);

        return cartMapper.toResponse(cartItemRepository.findByCartId(cart.getId()), course.getCurrency());
    }

    // ================= REMOVE ITEM =================
    @Override
    @Transactional
    public CartResponse removeItem(UUID courseId) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        CourseEntity course = courseRepository.findByUuid(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        CartEntity cart = cartRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new AppException(ErrorCode.CART_ITEM_NOT_FOUND));

        CartItemEntity item = cartItemRepository.findByCartIdAndCourseId(cart.getId(), course.getId())
                .orElseThrow(() -> new AppException(ErrorCode.CART_ITEM_NOT_FOUND));

        cartItemRepository.delete(item);

        return cartMapper.toResponse(cartItemRepository.findByCartId(cart.getId()), DEFAULT_CURRENCY);
    }
}
