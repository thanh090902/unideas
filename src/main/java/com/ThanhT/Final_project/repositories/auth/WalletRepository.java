package com.ThanhT.Final_project.repositories.auth;

import com.ThanhT.Final_project.entities.auth.WalletEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WalletRepository extends JpaRepository<WalletEntity, Long> {

    Optional<WalletEntity> findByUserId(Long userId);

    Optional<WalletEntity> findByAddress(String address);
}
