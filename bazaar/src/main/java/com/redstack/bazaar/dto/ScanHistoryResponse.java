package com.redstack.bazaar.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A stored scan as returned by the staff/admin history endpoints (#23).
 * Read-only audit view: what was scanned, how many units it added, and by whom.
 */
public class ScanHistoryResponse {

    private UUID scanId;
    private UUID productId;
    private String productName;
    private List<Integer> boxes;
    private int unitsAdded;
    private String scannedBy;
    private String sourceIp;
    private LocalDateTime scannedAt;

    public ScanHistoryResponse(UUID scanId, UUID productId, String productName,
                               List<Integer> boxes, int unitsAdded,
                               String scannedBy, String sourceIp, LocalDateTime scannedAt) {
        this.scanId = scanId;
        this.productId = productId;
        this.productName = productName;
        this.boxes = boxes;
        this.unitsAdded = unitsAdded;
        this.scannedBy = scannedBy;
        this.sourceIp = sourceIp;
        this.scannedAt = scannedAt;
    }

    public UUID getScanId() {
        return scanId;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public List<Integer> getBoxes() {
        return boxes;
    }

    public int getUnitsAdded() {
        return unitsAdded;
    }

    public String getScannedBy() {
        return scannedBy;
    }

    public String getSourceIp() {
        return sourceIp;
    }

    public LocalDateTime getScannedAt() {
        return scannedAt;
    }
}
