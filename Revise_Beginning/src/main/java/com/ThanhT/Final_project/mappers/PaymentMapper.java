package com.ThanhT.Final_project.mappers;

import com.ThanhT.Final_project.dto.response.PaymentResponse;
import com.ThanhT.Final_project.entities.order.PaymentEntity;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toResponse(PaymentEntity entity) {
        if (entity == null) return null;

        return new PaymentResponse(
                entity.getProviderPaymentIntentId(),
                entity.getAmount(),
                entity.getCurrency(),
                entity.getStatus(),
                entity.getCreatedAt()
        );
    }
}
