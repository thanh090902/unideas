package com.ThanhT.Final_project.repositories.urgency;

import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UrgencyEscalationRepository extends JpaRepository<UrgencyEscalationEntity, Long> {

    Optional<UrgencyEscalationEntity> findByUuid(UUID uuid);

    List<UrgencyEscalationEntity> findByInstructor_IdOrderByNotifiedInstructorAtDesc(Long instructorId);

    List<UrgencyEscalationEntity> findByInstructor_IdAndAcknowledgedAtIsNullOrderByNotifiedInstructorAtDesc(Long instructorId);

    // Dung cho @Scheduled SLA job: chi loc "chua ai acknowledge, chua tung gui email escalation" o
    // day - viec so sanh han SLA (notifiedInstructorAt + slaMinutes < now) can lam o tang Java vi
    // sla_minutes luu rieng tung dong (co the khac gia tri cau hinh hien tai), khong the bieu dien
    // dung bang 1 cutoff chung trong query.
    List<UrgencyEscalationEntity> findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull();
}
