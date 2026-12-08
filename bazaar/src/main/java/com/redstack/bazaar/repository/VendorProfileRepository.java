package com.redstack.bazaar.repository;

import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VendorProfileRepository extends JpaRepository<VendorProfile, UUID> {

    Optional<VendorProfile> findByUser_Id(UUID userId);

    Page<VendorProfile> findAllByStatus(VendorStatus status, Pageable pageable);
}