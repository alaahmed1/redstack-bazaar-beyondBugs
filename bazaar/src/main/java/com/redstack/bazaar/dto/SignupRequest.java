package com.redstack.bazaar.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignupRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, message = "Password must be at least 8 characters")
        String password,

        @NotNull(message = "Account type is required")
        AccountType accountType,

        @Size(max = 150, message = "Shop name must be at most 150 characters")
        String shopName

) {
    public enum AccountType {
        CUSTOMER,
        VENDOR
    }

    @AssertTrue(message = "Shop name is required for vendor accounts")
    @JsonIgnore
    public boolean isShopNameValid() {
        return accountType != AccountType.VENDOR
                || (shopName != null && !shopName.isBlank());
    }
}