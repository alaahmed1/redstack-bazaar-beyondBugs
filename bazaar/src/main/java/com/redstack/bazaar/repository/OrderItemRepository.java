package com.redstack.bazaar.repository;

import com.redstack.bazaar.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

    /** All order lines belonging to a vendor's products, newest order first. */
    List<OrderItem> findByVendorIdOrderByOrder_CreatedAtDesc(UUID vendorId);
}
