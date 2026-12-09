
package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.ScanRequest;
import com.redstack.bazaar.dto.ScanResponse;
import com.redstack.bazaar.service.ScanService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inventory/scans")
public class ScanController {

    private final ScanService scanService;

    public ScanController(ScanService scanService) {
        this.scanService = scanService;
    }

    @PostMapping
    public ResponseEntity<ScanResponse> createScan(
            @RequestBody ScanRequest request,
            @RequestHeader(value = "X-Forwarded-For",
                    required = false) String forwardedIp,
            jakarta.servlet.http.HttpServletRequest httpRequest,
            Authentication authentication) {

        String sourceIp = forwardedIp != null
                ? forwardedIp.split(",")[0].trim()
                : httpRequest.getRemoteAddr();

        ScanResponse response = scanService.processScan(
                request,
                sourceIp,
                authentication
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
