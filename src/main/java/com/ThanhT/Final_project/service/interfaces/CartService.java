package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.CartAddItemRequest;
import com.ThanhT.Final_project.dto.response.CartResponse;

import java.util.UUID;

public interface CartService {

    CartResponse getCart();

    CartResponse addItem(CartAddItemRequest request);

    CartResponse removeItem(UUID courseId);
}
