package com.redstack.bazaar.dto;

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
        String filePath
) {
}
