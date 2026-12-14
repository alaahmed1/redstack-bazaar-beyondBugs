package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.InvoiceResponse;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.dto.VendorOrderLineResponse;
import com.redstack.bazaar.service.InvoiceService;
import com.redstack.bazaar.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Checkout and order lookups (F8). */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final InvoiceService invoiceService;

    public OrderController(OrderService orderService, InvoiceService invoiceService) {
        this.orderService = orderService;
        this.invoiceService = invoiceService;
    }

    /** Place an order for the authenticated customer. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public OrderResponse checkout(@Valid @RequestBody OrderRequest request,
                                  Authentication authentication) {
        return orderService.checkout(authentication.getName(), request);
    }

    /** List the authenticated customer's own orders. */
    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public List<OrderResponse> myOrders(Authentication authentication) {
        return orderService.getMyOrders(authentication.getName());
    }

    /** The authenticated vendor's own sold lines (no buyer details or invoices). */
    @GetMapping("/vendor")
    @PreAuthorize("hasRole('VENDOR')")
    public List<VendorOrderLineResponse> vendorLines(Authentication authentication) {
        return orderService.getVendorLines(authentication.getName());
    }

    /** Fetch a single order (owner, staff or admin). */
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public OrderResponse getOrder(@PathVariable UUID id, Authentication authentication) {
        return orderService.getOrder(id, authentication.getName(), canViewAnyOrder(authentication));
    }

    /** Fetch the invoice attached to an order (owner or admin). */
    @GetMapping("/{id}/invoice")
    @PreAuthorize("isAuthenticated()")
    public InvoiceResponse getOrderInvoice(@PathVariable UUID id, Authentication authentication) {
        return invoiceService.getByOrderId(id, authentication.getName(), isAdmin(authentication));
    }

    private boolean canViewAnyOrder(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> "ROLE_ADMIN".equals(a) || "ROLE_STAFF".equals(a));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }
}
