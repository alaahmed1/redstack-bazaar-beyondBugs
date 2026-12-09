package com.redstack.bazaar.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Checkout request body: the list of items the customer wants to buy. */
public record OrderRequest(

        @NotEmpty(message = "an order must contain at least one item")
        List<@NotNull(message = "an order item must not be null") @Valid OrderItemRequest> items
) {
}
