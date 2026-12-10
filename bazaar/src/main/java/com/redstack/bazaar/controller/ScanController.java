package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.ScanHistoryResponse;
import com.redstack.bazaar.dto.ScanRequest;
import com.redstack.bazaar.dto.ScanResponse;
import com.redstack.bazaar.service.ScanService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory/scans")
public class ScanController {

    private final ScanService scanService;

    /**
     * Only honour X-Forwarded-For when a trusted proxy sits in front of the app:
     * the header is client-supplied and spoofable otherwise. Defaults to off, so
     * the real connection IP is recorded.
     */
    @Value("${bazaar.scanner.trust-forwarded-header:false}")
    private boolean trustForwardedHeader;

    public ScanController(ScanService scanService) {
        this.scanService = scanService;
    }

    @PostMapping
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<ScanResponse> createScan(
            @Valid @RequestBody ScanRequest request,
            @RequestHeader(value = "X-Forwarded-For", required = false) String forwardedIp,
            HttpServletRequest httpRequest,
            Authentication authentication) {

        String sourceIp = (trustForwardedHeader && forwardedIp != null && !forwardedIp.isBlank())
                ? forwardedIp.split(",")[0].trim()
                : httpRequest.getRemoteAddr();

        ScanResponse response = scanService.processScan(request, sourceIp, authentication);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<ScanHistoryResponse> listScans() {
        return scanService.listScans();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public ScanHistoryResponse getScan(@PathVariable UUID id) {
        return scanService.getScan(id);
    }
}
