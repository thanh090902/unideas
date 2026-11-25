package com.ThanhT.Final_project.repositories.auth;

import com.ThanhT.Final_project.entities.auth.OAuthExchangeCodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OAuthExchangeCodeRepository extends JpaRepository<OAuthExchangeCodeEntity, Long> {

    Optional<OAuthExchangeCodeEntity> findByCode(UUID code);
}
