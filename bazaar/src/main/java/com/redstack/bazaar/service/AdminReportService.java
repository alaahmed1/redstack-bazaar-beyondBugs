package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.CategoryRevenueResponse;
import com.redstack.bazaar.dto.LowStockProductResponse;
import com.redstack.bazaar.dto.TopProductResponse;
import com.redstack.bazaar.dto.VendorRevenueResponse;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.repository.OrderItemRepository;
import com.redstack.bazaar.repository.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Admin reports (F14). All aggregation happens in the database.
 *
 * <p>Sales policy: only {@code PAID}, {@code SHIPPED} and {@code DELIVERED}
 * orders count. {@code PLACED} is not yet paid and {@code CANCELLED} was undone.
 * The legacy {@code COMPLETED} status is not counted.</p>
 *
 * <p>Revenue is {@code unit price x quantity + line fee}, summed per group, using
 * the values stored on the order line at checkout. VAT is excluded.</p>
 */
@Service
@Transactional(readOnly = true)
public class AdminReportService {

    static final Set<OrderStatus> SALES_STATUSES =
            Set.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    private static final int TOP_PRODUCTS = 5;
    private static final int LOW_STOCK_THRESHOLD = 5;

    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;

    public AdminReportService(OrderItemRepository orderItemRepository,
                              ProductRepository productRepository) {
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
    }

    public List<TopProductResponse> topProducts() {
        return orderItemRepository.findTopSellingProducts(
                SALES_STATUSES, PageRequest.of(0, TOP_PRODUCTS));
    }

    public List<VendorRevenueResponse> revenueByVendor() {
        return orderItemRepository.findRevenueByVendor(SALES_STATUSES);
    }

    public List<CategoryRevenueResponse> revenueByCategory() {
        return orderItemRepository.findRevenueByCategory(SALES_STATUSES);
    }

    public List<LowStockProductResponse> lowStock() {
        return productRepository.findLowStock(LOW_STOCK_THRESHOLD);
    }
}
