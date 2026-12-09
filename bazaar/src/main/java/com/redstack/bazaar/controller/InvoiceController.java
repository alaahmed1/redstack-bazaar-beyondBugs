package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.InvoiceResponse;
import com.redstack.bazaar.service.InvoiceService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;

/** Invoice lookups and downloads (F11). */
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /** Fetch an invoice as JSON (owner or admin). */
    @GetMapping("/{invoiceNumber}")
    @PreAuthorize("isAuthenticated()")
    public InvoiceResponse getInvoice(@PathVariable String invoiceNumber,
                                      Authentication authentication) {
        return invoiceService.getByNumber(
                invoiceNumber, authentication.getName(), isAdmin(authentication));
    }

    /** Download the rendered invoice text file (owner or admin). */
    @GetMapping("/{invoiceNumber}/file")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> downloadInvoice(@PathVariable String invoiceNumber,
                                                    Authentication authentication) {
        InvoiceResponse invoice = invoiceService.getByNumber(
                invoiceNumber, authentication.getName(), isAdmin(authentication));

        if (invoice.filePath() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice file not available");
        }
        Path path = Path.of(invoice.filePath());
        if (!Files.exists(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice file missing on disk");
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + invoiceNumber + ".txt\"")
                .contentType(MediaType.TEXT_PLAIN)
                .body(new FileSystemResource(path));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }
}
