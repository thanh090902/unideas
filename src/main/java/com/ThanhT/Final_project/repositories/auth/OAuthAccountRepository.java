package com.ThanhT.Final_project.repositories.auth;

import com.ThanhT.Final_project.entities.auth.OAuthAccountEntity;
import com.ThanhT.Final_project.enums.OAuthProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OAuthAccountRepository extends JpaRepository<OAuthAccountEntity, Long> {

    Optional<OAuthAccountEntity> findByProviderAndProviderUserId(OAuthProvider provider, String providerUserId);
}
