package com.shopmcp.cart.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.UUID;

public record AddCartItemRequest(
        @NotBlank @UUID String productId,
        @NotNull @Min(1) Integer quantity) {
}
