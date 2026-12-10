package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.MeResponse;
import com.redstack.bazaar.dto.SignupRequest;
import com.redstack.bazaar.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/api/me")
    @SecurityRequirement(name = "basicAuth")
    public MeResponse me(Authentication authentication) {
        return accountService.getCurrentAccount(authentication.getName());
    }
//test
    @PostMapping("/api/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public MeResponse signup(@Valid @RequestBody SignupRequest request) {
        return accountService.register(request);
    }
}