package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.CartItemResponse;
import com.ThanhT.Final_project.dto.response.CartResponse;
import com.ThanhT.Final_project.entities.cart.CartItemEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class CartMapper {

    public CartResponse toResponse(List<CartItemEntity> items, String currency) {
        List<CartItemResponse> itemResponses = items.stream()
                .map(item -> new CartItemResponse(
                        item.getCourse().getUuid(),
                        item.getCourse().getTitle(),
                        item.getCourse().getThumbnailUrl(),
                        item.getUnitPriceSnapshot()
                ))
                .toList();

        BigDecimal total = items.stream()
                .map(CartItemEntity::getUnitPriceSnapshot)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(itemResponses, total, currency);
    }
}
