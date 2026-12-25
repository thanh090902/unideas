package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.OrderCheckoutResponse;
import com.ThanhT.Final_project.dto.response.OrderDetailResponse;
import com.ThanhT.Final_project.dto.response.OrderSummaryResponse;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.enums.OrderStatus;

import java.util.UUID;

public interface OrderService {

    OrderCheckoutResponse checkout();

    PageResponse<OrderSummaryResponse> myOrders(int page, int size);

    OrderDetailResponse getOrder(UUID orderId);

    PageResponse<OrderSummaryResponse> adminList(OrderStatus status, int page, int size);
}
