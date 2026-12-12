package com.redstack.bazaar.repository;

import com.redstack.bazaar.entity.CustomerOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

    /** All orders placed by a given customer, newest first. */
    List<CustomerOrder> findByCustomerEmailOrderByCreatedAtDesc(String customerEmail);

    /** Every order, newest first. */
    List<CustomerOrder> findAllByOrderByCreatedAtDesc();

    boolean existsByCustomerEmail(String customerEmail);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM CustomerOrder o WHERE o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") UUID id);
}
