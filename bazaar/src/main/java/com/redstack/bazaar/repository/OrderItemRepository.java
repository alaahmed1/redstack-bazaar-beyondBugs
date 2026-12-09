package com.redstack.bazaar.repository;

import com.redstack.bazaar.dto.CategoryRevenueResponse;
import com.redstack.bazaar.dto.TopProductResponse;
import com.redstack.bazaar.dto.VendorRevenueResponse;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

    /** A vendor's lines from orders not in the excluded status, newest order first. */
    List<OrderItem> findByVendorIdAndOrder_StatusNotOrderByOrder_CreatedAtDesc(
            UUID vendorId, OrderStatus excluded);

    /** Best sellers by units; ties are broken by product id. */
    @Query("""
            SELECT new com.redstack.bazaar.dto.TopProductResponse(
                i.productId, MAX(i.productName), SUM(i.quantity))
            FROM OrderItem i JOIN i.order o
            WHERE o.status IN :statuses
            GROUP BY i.productId
            ORDER BY SUM(i.quantity) DESC, i.productId ASC
            """)
    List<TopProductResponse> findTopSellingProducts(
            @Param("statuses") Collection<OrderStatus> statuses, Pageable pageable);

    /** Lines without a vendor form one group with a null id and shop name. */
    @Query("""
            SELECT new com.redstack.bazaar.dto.VendorRevenueResponse(
                i.vendorId, v.shopName, SUM(i.quantity),
                SUM(i.unitPrice * i.quantity), SUM(i.lineFee))
            FROM OrderItem i JOIN i.order o
            LEFT JOIN VendorProfile v ON v.id = i.vendorId
            WHERE o.status IN :statuses
            GROUP BY i.vendorId, v.shopName
            ORDER BY SUM(i.unitPrice * i.quantity) + SUM(i.lineFee) DESC, i.vendorId ASC
            """)
    List<VendorRevenueResponse> findRevenueByVendor(
            @Param("statuses") Collection<OrderStatus> statuses);

    @Query("""
            SELECT new com.redstack.bazaar.dto.CategoryRevenueResponse(
                i.category, SUM(i.quantity),
                SUM(i.unitPrice * i.quantity), SUM(i.lineFee))
            FROM OrderItem i JOIN i.order o
            WHERE o.status IN :statuses
            GROUP BY i.category
            ORDER BY SUM(i.unitPrice * i.quantity) + SUM(i.lineFee) DESC, i.category ASC
            """)
    List<CategoryRevenueResponse> findRevenueByCategory(
            @Param("statuses") Collection<OrderStatus> statuses);
}
