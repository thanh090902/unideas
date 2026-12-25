package com.ThanhT.Final_project.service;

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
import com.ThanhT.Final_project.service.implementation.CartServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    CartRepository cartRepository;
    @Mock
    CartItemRepository cartItemRepository;
    @Mock
    CourseRepository courseRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    CartMapper cartMapper;
    @Mock
    CurrentUserProvider currentUserProvider;

    @InjectMocks
    CartServiceImpl cartService;

    private UserEntity student(long id) {
        UserEntity user = new UserEntity();
        user.setId(id);
        return user;
    }

    private CourseEntity paidPublishedCourse() {
        CourseEntity course = new CourseEntity();
        course.setId(1L);
        course.setUuid(UUID.randomUUID());
        course.setStatus(CourseStatus.PUBLISHED);
        course.setIsFree(false);
        course.setPrice(new BigDecimal("19.99"));
        course.setCurrency("USD");
        return course;
    }

    @Test
    void addItem_throwsCannotAddFree_whenCourseIsFree() {
        CourseEntity course = paidPublishedCourse();
        course.setIsFree(true);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> cartService.addItem(new CartAddItemRequest(course.getUuid())))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CANNOT_ADD_FREE_COURSE_TO_CART));

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void addItem_throwsCourseAlreadyOwned_whenAlreadyEnrolled() {
        CourseEntity course = paidPublishedCourse();
        UserEntity student = student(5L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> cartService.addItem(new CartAddItemRequest(course.getUuid())))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_ALREADY_OWNED));
    }

    @Test
    void addItem_createsCartLazily_thenSavesItem_whenFirstItemInCart() {
        CourseEntity course = paidPublishedCourse();
        UserEntity student = student(5L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(false);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.empty());

        CartEntity newCart = new CartEntity();
        newCart.setId(100L);
        newCart.setUser(student);
        when(cartRepository.save(any(CartEntity.class))).thenReturn(newCart);
        when(cartItemRepository.existsByCartIdAndCourseId(100L, 1L)).thenReturn(false);
        when(cartItemRepository.findByCartId(100L)).thenReturn(List.of());
        when(cartMapper.toResponse(any(), any())).thenReturn(new CartResponse(List.of(), BigDecimal.ZERO, "USD"));

        cartService.addItem(new CartAddItemRequest(course.getUuid()));

        verify(cartRepository).save(argThat(c -> c.getUser() == student));
        verify(cartItemRepository).save(argThat(item ->
                item.getCart() == newCart && item.getCourse() == course
                        && item.getUnitPriceSnapshot().compareTo(new BigDecimal("19.99")) == 0));
    }

    @Test
    void addItem_throwsAlreadyInCart_whenCourseAlreadyAdded() {
        CourseEntity course = paidPublishedCourse();
        UserEntity student = student(5L);

        CartEntity cart = new CartEntity();
        cart.setId(100L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(false);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.existsByCartIdAndCourseId(100L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> cartService.addItem(new CartAddItemRequest(course.getUuid())))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_ALREADY_IN_CART));

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void removeItem_throwsCartItemNotFound_whenUserHasNoCart() {
        CourseEntity course = paidPublishedCourse();
        UserEntity student = student(5L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.removeItem(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CART_ITEM_NOT_FOUND));
    }

    @Test
    void removeItem_deletesItem_whenItExists() {
        CourseEntity course = paidPublishedCourse();
        UserEntity student = student(5L);

        CartEntity cart = new CartEntity();
        cart.setId(100L);
        CartItemEntity item = new CartItemEntity();

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndCourseId(100L, 1L)).thenReturn(Optional.of(item));
        when(cartItemRepository.findByCartId(100L)).thenReturn(List.of());
        when(cartMapper.toResponse(any(), any())).thenReturn(new CartResponse(List.of(), BigDecimal.ZERO, "USD"));

        cartService.removeItem(course.getUuid());

        verify(cartItemRepository).delete(item);
    }
}
