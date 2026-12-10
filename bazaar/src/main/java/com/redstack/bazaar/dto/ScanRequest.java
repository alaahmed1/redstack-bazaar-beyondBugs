package com.redstack.bazaar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class ScanRequest {

    @NotNull(message = "productId is required")
    private UUID productId;

    @NotBlank(message = "sequence is required")
    @Size(max = 2000, message = "sequence must be at most 2000 characters")
    private String sequence;

    public ScanRequest() {}

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public String getSequence() {
        return sequence;
    }

    public void setSequence(String sequence) {
        this.sequence = sequence;
    }
}