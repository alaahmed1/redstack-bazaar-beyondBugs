package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.ScanHistoryResponse;
import com.redstack.bazaar.dto.ScanRequest;
import com.redstack.bazaar.dto.ScanResponse;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.ScanRecord;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.repository.ScanRecordRepository;
import com.redstack.bazaar.service.scanner.BarcodeSequenceDecoder;
import com.redstack.bazaar.service.scanner.SequenceDecoder;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ScanService {

    private final ProductRepository productRepository;
    private final ScanRecordRepository scanRecordRepository;
    private final ProductService productService;
    private final SequenceDecoder decoder;

    public ScanService(ProductRepository productRepository,
                       ScanRecordRepository scanRecordRepository,
                       ProductService productService) {
        this.productRepository = productRepository;
        this.scanRecordRepository = scanRecordRepository;
        this.productService = productService;
        this.decoder = new BarcodeSequenceDecoder();
    }

    /**
     * Decode a barcode receipt, add the decoded units to the product's stock, and
     * store the scan — all in one transaction (F13). An invalid barcode surfaces
     * as a 400 via {@link IllegalArgumentException}; a valid receipt that totals
     * zero records the scan without making a (rejected) zero-delta stock call.
     */
    @Transactional
    public ScanResponse processScan(ScanRequest request,
                                    String sourceIp,
                                    Authentication authentication) {

        List<Integer> boxes = decoder.decode(request.getSequence());
        int unitsAdded = boxes.stream().mapToInt(Integer::intValue).sum();

        // Reuse the shared stock path so scans and checkout obey one rule and the
        // same optimistic-lock handling; skip it for a valid zero total.
        Product product = (unitsAdded > 0)
                ? productService.adjustStock(request.getProductId(), unitsAdded)
                : productRepository.findById(request.getProductId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Product not found"));

        ScanRecord record = new ScanRecord();
        record.setTimestamp(LocalDateTime.now());
        record.setSourceIp(sourceIp);
        record.setInput(request.getSequence());
        record.setOutput(boxes);
        record.setProduct(product);
        if (authentication != null) {
            record.setUsername(authentication.getName());
        }
        ScanRecord saved = scanRecordRepository.save(record);

        String scannedBy = (authentication != null) ? authentication.getName() : null;
        return new ScanResponse(saved.getId(), boxes, unitsAdded, product.getStock(), scannedBy);
    }

    /** Full scan history, newest first (staff/admin). */
    @Transactional(readOnly = true)
    public List<ScanHistoryResponse> listScans() {
        return scanRecordRepository.findAllByOrderByTimestampDesc().stream()
                .map(this::toHistory)
                .toList();
    }

    /** A single scan by id (staff/admin); 404 if it does not exist. */
    @Transactional(readOnly = true)
    public ScanHistoryResponse getScan(UUID scanId) {
        ScanRecord record = scanRecordRepository.findById(scanId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Scan not found"));
        return toHistory(record);
    }

    /**
     * Admin correction (#23): reset a scan's recorded unit count. The difference
     * from the original count is applied to the product's stock via
     * {@link ProductService#adjustStock}, so inventory reflects the correction; a
     * correction equal to the original leaves stock untouched. 404 if unknown.
     */
    @Transactional
    public ScanHistoryResponse correctScan(UUID scanId, int correctedUnits) {
        ScanRecord record = scanRecordRepository.findById(scanId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Scan not found"));

        List<Integer> boxes = (record.getOutput() != null) ? record.getOutput() : List.of();
        int originalUnits = boxes.stream().mapToInt(Integer::intValue).sum();
        int delta = correctedUnits - originalUnits;

        if (delta != 0 && record.getProduct() != null) {
            productService.adjustStock(record.getProduct().getId(), delta);
        }

        // Mutable list: Hibernate manages the @ElementCollection and cannot
        // reconcile an immutable List.of(...) on flush.
        record.setOutput(new ArrayList<>(List.of(correctedUnits)));
        return toHistory(scanRecordRepository.save(record));
    }

    /**
     * Admin clear (#23): delete the whole scan history. Audit-log operation only
     * — product stock is deliberately left unchanged.
     */
    @Transactional
    public void clearScans() {
        scanRecordRepository.deleteAll();
    }

    private ScanHistoryResponse toHistory(ScanRecord record) {
        List<Integer> boxes = (record.getOutput() != null) ? record.getOutput() : List.of();
        int unitsAdded = boxes.stream().mapToInt(Integer::intValue).sum();
        UUID productId = (record.getProduct() != null) ? record.getProduct().getId() : null;
        String productName = (record.getProduct() != null) ? record.getProduct().getName() : null;
        return new ScanHistoryResponse(
                record.getId(), productId, productName, boxes, unitsAdded,
                record.getUsername(), record.getSourceIp(), record.getTimestamp());
    }
}
