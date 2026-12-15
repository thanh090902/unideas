package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.OrderDetailResponse;
import com.ThanhT.Final_project.dto.response.OrderItemResponse;
import com.ThanhT.Final_project.dto.response.OrderSummaryResponse;
import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.OrderItemEntity;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderMapper {

    public OrderSummaryResponse toSummary(OrderEntity entity) {
        if (entity == null) return null;

        return new OrderSummaryResponse(
                entity.getUuid(),
                entity.getStatus(),
                entity.getTotalAmount(),
                entity.getCurrency(),
                entity.getCreatedAt(),
                entity.getPaidAt()
        );
    }

    public OrderDetailResponse toDetail(OrderEntity entity, List<OrderItemEntity> items) {
        if (entity == null) return null;

        List<OrderItemResponse> itemResponses = items.stream()
                .map(item -> new OrderItemResponse(item.getCourseTitleSnapshot(), item.getUnitPrice()))
                .toList();

        return new OrderDetailResponse(
                entity.getUuid(),
                entity.getStatus(),
                entity.getTotalAmount(),
                entity.getCurrency(),
                itemResponses,
                entity.getCreatedAt(),
                entity.getPaidAt()
        );
    }
}
