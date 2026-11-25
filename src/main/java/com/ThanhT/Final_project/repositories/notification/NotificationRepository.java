package com.ThanhT.Final_project.repositories.notification;

import com.ThanhT.Final_project.entities.notification.NotificationEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {

    List<NotificationEntity> findByRecipient_IdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);

    long countByRecipient_IdAndReadAtIsNull(Long recipientId);

    Optional<NotificationEntity> findByUuidAndRecipient_Id(UUID uuid, Long recipientId);

    List<NotificationEntity> findByRecipient_IdAndReadAtIsNull(Long recipientId);
}
