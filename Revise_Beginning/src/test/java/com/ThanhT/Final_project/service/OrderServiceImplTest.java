package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.OrderCheckoutResponse;
import com.ThanhT.Final_project.dto.response.OrderDetailResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.cart.CartEntity;
import com.ThanhT.Final_project.entities.cart.CartItemEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.OrderMapper;
import com.ThanhT.Final_project.repositories.cart.CartItemRepository;
import com.ThanhT.Final_project.repositories.cart.CartRepository;
import com.ThanhT.Final_project.repositories.order.OrderItemRepository;
import com.ThanhT.Final_project.repositories.order.OrderRepository;
import com.ThanhT.Final_project.service.implementation.OrderServiceImpl;
import com.ThanhT.Final_project.service.interfaces.StripeCheckoutSession;
import com.ThanhT.Final_project.service.interfaces.StripeGateway;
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
class OrderServiceImplTest {

    @Mock
    CartRepository cartRepository;
    @Mock
    CartItemRepository cartItemRepository;
    @Mock
    OrderRepository orderRepository;
    @Mock
    OrderItemRepository orderItemRepository;
    @Mock
    OrderMapper orderMapper;
    @Mock
    StripeGateway stripeGateway;
    @Mock
    CurrentUserProvider currentUserProvider;

    @InjectMocks
    OrderServiceImpl orderService;

    private UserEntity student(long id) {
        UserEntity user = new UserEntity();
        user.setId(id);
        user.setRole(UserRole.STUDENT);
        return user;
    }

    @Test
    void checkout_throwsCartEmpty_whenUserHasNoCart() {
        UserEntity student = student(5L);
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.checkout())
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CART_EMPTY));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkout_throwsCartEmpty_whenCartHasNoItems() {
        UserEntity student = student(5L);
        CartEntity cart = new CartEntity();
        cart.setId(10L);

        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartId(10L)).thenReturn(List.of());

        assertThatThrownBy(() -> orderService.checkout())
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CART_EMPTY));
    }

    @Test
    void checkout_createsOrderAndOrderItems_thenClearsCart() {
        UserEntity student = student(5L);
        CartEntity cart = new CartEntity();
        cart.setId(10L);

        CourseEntity course = new CourseEntity();
        course.setId(1L);
        course.setTitle("Spring Boot Nang Cao");
        course.setCurrency("USD");

        CartItemEntity cartItem = new CartItemEntity();
        cartItem.setCart(cart);
        cartItem.setCourse(course);
        cartItem.setUnitPriceSnapshot(new BigDecimal("19.99"));

        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(cartRepository.findByUserId(5L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartId(10L)).thenReturn(List.of(cartItem));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(inv -> {
            OrderEntity o = inv.getArgument(0);
            o.setId(99L);
            o.setUuid(UUID.randomUUID());
            return o;
        });
        when(orderItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stripeGateway.createCheckoutSession(any(), any()))
                .thenReturn(new StripeCheckoutSession("sess_123", "https://checkout.stripe.com/sess_123"));

        OrderCheckoutResponse response = orderService.checkout();

        assertThat(response.checkoutUrl()).isEqualTo("https://checkout.stripe.com/sess_123");
        verify(orderRepository, times(2)).save(argThat(o -> "sess_123".equals(o.getProviderSessionId()) || o.getProviderSessionId() == null));
        verify(cartItemRepository).deleteByCartId(10L);
    }

    @Test
    void getOrder_throwsOrderNotOwner_whenCallerIsNeitherOwnerNorAdmin() {
        UserEntity owner = student(5L);
        UserEntity intruder = student(6L);

        OrderEntity order = new OrderEntity();
        order.setUuid(UUID.randomUUID());
        order.setUser(owner);

        when(orderRepository.findByUuid(order.getUuid())).thenReturn(Optional.of(order));
        when(currentUserProvider.getCurrentUser()).thenReturn(intruder);

        assertThatThrownBy(() -> orderService.getOrder(order.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_OWNER));
    }

    @Test
    void getOrder_returnsDetail_whenCallerIsOwner() {
        UserEntity owner = student(5L);

        OrderEntity order = new OrderEntity();
        order.setId(1L);
        order.setUuid(UUID.randomUUID());
        order.setUser(owner);

        when(orderRepository.findByUuid(order.getUuid())).thenReturn(Optional.of(order));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);
        when(orderItemRepository.findByOrderId(1L)).thenReturn(List.of());
        when(orderMapper.toDetail(eq(order), any())).thenReturn(
                new OrderDetailResponse(order.getUuid(), order.getStatus(), order.getTotalAmount(), order.getCurrency(), List.of(), null, null));

        var response = orderService.getOrder(order.getUuid());

        assertThat(response.orderId()).isEqualTo(order.getUuid());
    }
}
