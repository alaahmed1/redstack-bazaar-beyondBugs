package com.redstack.bazaar.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Full invoice view returned by the invoice endpoints (F11). */
public record InvoiceResponse(
        String invoiceNumber,
        UUID orderId,
        String customerEmail,
        Instant issuedAt,
        List<OrderLineResponse> lines,
        BigDecimal subtotal,
        BigDecimal feesTotal,
        BigDecimal vatTotal,
        BigDecimal grandTotal,
        // Server-side only: used for the download, never sent to clients.
        @JsonIgnore
        String filePath
) {
}
