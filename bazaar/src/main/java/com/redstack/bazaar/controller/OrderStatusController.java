package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.dto.OrderStatusRequest;
import com.redstack.bazaar.service.OrderStatusService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderStatusController {

    private final OrderStatusService orderStatusService;

    public OrderStatusController(OrderStatusService orderStatusService) {
        this.orderStatusService = orderStatusService;
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public OrderResponse updateOrderStatus(
            @PathVariable UUID id,
            @Valid @RequestBody OrderStatusRequest request) {

        return orderStatusService.updateStatus(id, request.status());
    }
}
