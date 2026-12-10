package com.redstack.bazaar.dto;

import java.util.UUID;

public class ScanRequest {

    private UUID productId;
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