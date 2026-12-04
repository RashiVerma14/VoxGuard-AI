package com.voxguard.security;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VoxGuardUserRepository extends JpaRepository<VoxGuardUser, UUID> {
    Optional<VoxGuardUser> findByUsername(String username);
}
