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

    // Used by the @Scheduled SLA job: only filters "not yet acknowledged by anyone, no escalation
    // email sent yet" here - comparing the SLA deadline (notifiedInstructorAt + slaMinutes < now)
    // must be done at the Java layer because sla_minutes is stored per-row (it can differ from the
    // current config value), so it can't be correctly expressed with a single shared cutoff in the query.
    List<UrgencyEscalationEntity> findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull();
}
