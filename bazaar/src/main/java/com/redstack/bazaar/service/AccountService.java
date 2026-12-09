package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.MeResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.redstack.bazaar.dto.SignupRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AccountService {

    private final AppUserRepository appUserRepository;
    private final VendorProfileRepository vendorProfileRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(
            AppUserRepository appUserRepository,
            VendorProfileRepository vendorProfileRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.appUserRepository = appUserRepository;
        this.vendorProfileRepository = vendorProfileRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public MeResponse getCurrentAccount(String authenticatedEmail) {
        AppUser account = appUserRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Account no longer exists"
                ));

        VendorStatus vendorStatus = null;
        if (account.getRole() == Role.VENDOR) {
            vendorStatus = vendorProfileRepository.findByUser_Id(account.getId())
                    .map(VendorProfile::getStatus)
                    .orElse(null);
        }

        return new MeResponse(
                account.getId(),
                account.getEmail(),
                account.getRole(),
                vendorStatus
        );
    }


    @Transactional
    public MeResponse register(SignupRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (appUserRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email is already registered"
            );
        }

        boolean isVendor = request.accountType() == SignupRequest.AccountType.VENDOR;
        String shopName = request.shopName();

        if (isVendor && (shopName == null || shopName.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Shop name is required for vendor accounts"
            );
        }

        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must be at most 72 bytes"
            );
        }

        Role role = isVendor ? Role.VENDOR : Role.CUSTOMER;
        String passwordHash = passwordEncoder.encode(request.password());
        AppUser savedUser;
        try {
            // Flush now so a concurrent signup with the same e-mail fails here.
            savedUser = appUserRepository.saveAndFlush(
                    new AppUser(email, passwordHash, role)
            );
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email is already registered", e
            );
        }

        VendorStatus vendorStatus = null;
        if (isVendor) {
            VendorProfile profile = vendorProfileRepository.save(
                    new VendorProfile(shopName.strip(), savedUser)
            );
            vendorStatus = profile.getStatus();
        }

        return new MeResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getRole(),
                vendorStatus
        );
    }
}