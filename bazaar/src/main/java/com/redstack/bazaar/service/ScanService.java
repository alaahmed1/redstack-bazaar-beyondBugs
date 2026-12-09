
package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.ScanRequest;
import com.redstack.bazaar.dto.ScanResponse;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.ScanRecord;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.repository.ScanRecordRepository;
import com.redstack.bazaar.service.scanner.BarcodeSequenceDecoder;
import com.redstack.bazaar.service.scanner.SequenceDecoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ScanService {

    private final ProductRepository productRepository;
    private final ScanRecordRepository scanRecordRepository;
    private final SequenceDecoder decoder;

    public ScanService(ProductRepository productRepository,
                       ScanRecordRepository scanRecordRepository) {

        this.productRepository = productRepository;
        this.scanRecordRepository = scanRecordRepository;
        this.decoder = new BarcodeSequenceDecoder();
    }

    @Transactional
    public ScanResponse processScan(ScanRequest request,
                                    String sourceIp,
                                    Authentication authentication) {

        // Decode the barcode
        List<Integer> boxes = decoder.decode(request.getSequence());

        // Calculate the total quantity
        int total = boxes.stream()
                .mapToInt(Integer::intValue)
                .sum();

        // Find the product
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Product not found"
                        ));
        // Increase the product stock
        product.setStock(product.getStock() + total);

        // Save the updated product
        productRepository.save(product);

        // Create a scan record
        ScanRecord record = new ScanRecord();

        record.setTimestamp(LocalDateTime.now());
        record.setSourceIp(sourceIp);
        record.setInput(request.getSequence());
        record.setOutput(boxes);
        record.setProduct(product);

        if (authentication != null) {
            record.setUsername(authentication.getName());
        }

        // Save the scan record
        ScanRecord savedRecord = scanRecordRepository.save(record);

        // Return the response
        return new ScanResponse(
                savedRecord.getId(),
                product.getId(),
                boxes,
                total
        );
    }
}
