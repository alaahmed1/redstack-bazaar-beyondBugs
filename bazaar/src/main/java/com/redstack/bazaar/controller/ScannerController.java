package com.redstack.bazaar.controller;

import com.redstack.bazaar.service.scanner.BarcodeSequenceDecoder;
import com.redstack.bazaar.service.scanner.SequenceDecoder;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/scanner")
public class ScannerController {

    private final SequenceDecoder decoder = new BarcodeSequenceDecoder();

    @GetMapping("/decode")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public List<Integer> decode(@RequestParam String input) {
        return decoder.decode(input);
    }
}