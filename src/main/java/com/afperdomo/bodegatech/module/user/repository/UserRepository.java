package com.afperdomo.bodegatech.module.user.repository;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    boolean existsByRolesContaining(UserRole role);

    long countByRolesContainingAndIsActiveTrueAndDeletedAtIsNull(UserRole role);

    long countByIsActiveTrueAndDeletedAtIsNull();

    long countByIsActiveFalseAndDeletedAtIsNull();

    long countByDeletedAtIsNull();

    long countByDeletedAtIsNotNull();
}
