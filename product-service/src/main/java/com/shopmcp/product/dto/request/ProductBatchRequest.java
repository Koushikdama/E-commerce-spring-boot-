package com.shopmcp.product.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.hibernate.validator.constraints.UUID;

public record ProductBatchRequest(@NotEmpty List<@NotBlank @UUID String> productIds) {
}
