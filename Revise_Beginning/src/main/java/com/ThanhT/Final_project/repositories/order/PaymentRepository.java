package com.ThanhT.Final_project.repositories.order;

import com.ThanhT.Final_project.entities.order.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {

    List<PaymentEntity> findByOrderId(Long orderId);
}
