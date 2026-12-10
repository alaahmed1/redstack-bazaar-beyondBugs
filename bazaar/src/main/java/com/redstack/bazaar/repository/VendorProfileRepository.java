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

    /** Vendor profiles with their accounts; a null status means all of them. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT v FROM VendorProfile v JOIN FETCH v.user
            WHERE (:status IS NULL OR v.status = :status)
            ORDER BY v.shopName, v.id
            """)
    java.util.List<VendorProfile> findForAdmin(
            @org.springframework.data.repository.query.Param("status") VendorStatus status);
}