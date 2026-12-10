package com.redstack.bazaar.repository;

import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * All accounts with a role, row-locked until the transaction ends, so two
     * concurrent role changes cannot both act on the same count. Ordered so
     * that competing transactions lock rows in the same sequence.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query(
            "SELECT u FROM AppUser u WHERE u.role = :role ORDER BY u.id")
    java.util.List<AppUser> findAllByRoleForUpdate(
            @org.springframework.data.repository.query.Param("role") Role role);
}