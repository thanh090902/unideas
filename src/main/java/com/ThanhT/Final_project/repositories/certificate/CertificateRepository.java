package com.ThanhT.Final_project.repositories.certificate;

import com.ThanhT.Final_project.entities.certificate.CertificateEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CertificateRepository extends JpaRepository<CertificateEntity, Long> {

    Optional<CertificateEntity> findByUserIdAndCourseId(Long userId, Long courseId);

    Optional<CertificateEntity> findByUuid(UUID uuid);

    List<CertificateEntity> findByUserId(Long userId);

    List<CertificateEntity> findByWalletAddress(String walletAddress);
}
