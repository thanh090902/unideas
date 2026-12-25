package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.OrderCheckoutResponse;
import com.ThanhT.Final_project.dto.response.OrderDetailResponse;
import com.ThanhT.Final_project.dto.response.OrderSummaryResponse;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.cart.CartEntity;
import com.ThanhT.Final_project.entities.cart.CartItemEntity;
import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.OrderItemEntity;
import com.ThanhT.Final_project.enums.OrderStatus;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.OrderMapper;
import com.ThanhT.Final_project.repositories.cart.CartItemRepository;
import com.ThanhT.Final_project.repositories.cart.CartRepository;
import com.ThanhT.Final_project.repositories.order.OrderItemRepository;
import com.ThanhT.Final_project.repositories.order.OrderRepository;
import com.ThanhT.Final_project.service.interfaces.OrderService;
import com.ThanhT.Final_project.service.interfaces.StripeCheckoutSession;
import com.ThanhT.Final_project.service.interfaces.StripeGateway;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderServiceImpl implements OrderService {

    CartRepository cartRepository;
    CartItemRepository cartItemRepository;
    OrderRepository orderRepository;
    OrderItemRepository orderItemRepository;
    OrderMapper orderMapper;
    StripeGateway stripeGateway;
    CurrentUserProvider currentUserProvider;

    // ================= CHECKOUT =================
    @Override
    @Transactional
    public OrderCheckoutResponse checkout() {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        CartEntity cart = cartRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new AppException(ErrorCode.CART_EMPTY));

        List<CartItemEntity> cartItems = cartItemRepository.findByCartId(cart.getId());
        if (cartItems.isEmpty()) {
            throw new AppException(ErrorCode.CART_EMPTY);
        }

        BigDecimal total = cartItems.stream()
                .map(CartItemEntity::getUnitPriceSnapshot)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String currency = cartItems.get(0).getCourse().getCurrency();

        OrderEntity order = new OrderEntity();
        order.setUser(currentUser);
        order.setTotalAmount(total);
        order.setCurrency(currency);
        order.setStatus(OrderStatus.PENDING);
        order = orderRepository.save(order);

        List<OrderItemEntity> orderItems = new ArrayList<>();
        for (CartItemEntity cartItem : cartItems) {
            OrderItemEntity orderItem = new OrderItemEntity();
            orderItem.setOrder(order);
            orderItem.setCourse(cartItem.getCourse());
            orderItem.setCourseTitleSnapshot(cartItem.getCourse().getTitle());
            orderItem.setUnitPrice(cartItem.getUnitPriceSnapshot());
            orderItems.add(orderItemRepository.save(orderItem));
        }

        StripeCheckoutSession session = stripeGateway.createCheckoutSession(order, orderItems);
        order.setProviderSessionId(session.sessionId());
        orderRepository.save(order);

        // The order has already snapshotted the cart - delete the items to avoid a duplicate checkout.
        cartItemRepository.deleteByCartId(cart.getId());

        return new OrderCheckoutResponse(order.getUuid(), session.checkoutUrl());
    }

    // ================= MY ORDERS =================
    @Override
    @Transactional
    public PageResponse<OrderSummaryResponse> myOrders(int page, int size) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        return PageResponse.of(orderRepository.findByUserId(currentUser.getId(), pageable).map(orderMapper::toSummary));
    }

    // ================= DETAIL =================
    @Override
    @Transactional
    public OrderDetailResponse getOrder(UUID orderId) {

        OrderEntity order = orderRepository.findByUuid(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        requireOwnerOrAdmin(order);

        List<OrderItemEntity> items = orderItemRepository.findByOrderId(order.getId());

        return orderMapper.toDetail(order, items);
    }

    // ================= ADMIN LIST =================
    @Override
    @Transactional
    public PageResponse<OrderSummaryResponse> adminList(OrderStatus status, int page, int size) {

        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<OrderEntity> result = status != null
                ? orderRepository.findByStatus(status, pageable)
                : orderRepository.findAll(pageable);

        return PageResponse.of(result.map(orderMapper::toSummary));
    }

    // ================= HELPER =================

    private void requireOwnerOrAdmin(OrderEntity order) {
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        if (!order.getUser().getId().equals(currentUser.getId()) && currentUser.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.ORDER_NOT_OWNER);
        }
    }
}
