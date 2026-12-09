package com.redstack.bazaar.dto;

import java.util.List;
import java.util.UUID;

public class ScanResponse {

    private UUID scanId;
    private UUID productId;
    private List<Integer> boxes;
    private int total;

    public ScanResponse(UUID scanId, UUID productId,
                        List<Integer> boxes, int total) {
        this.scanId = scanId;
        this.productId = productId;
        this.boxes = boxes;
        this.total = total;
    }

    public UUID getScanId() {
        return scanId;
    }

    public UUID getProductId() {
        return productId;
    }

    public List<Integer> getBoxes() {
        return boxes;
    }

    public int getTotal() {
        return total;
    }
}