package com.shopmcp.vendor.dto.request;

import com.shopmcp.vendor.entity.VendorStatus;
import com.shopmcp.vendor.validation.ValidationPatterns;
import com.shopmcp.vendor.web.EnumSelection;
import com.shopmcp.vendor.web.TextFilter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record VendorSearchFilters(
        @Size(max = ValidationPatterns.SEARCH_MAX) String phrase,
        List<@NotNull VendorStatus> status,
        Instant createdFrom,
        Instant createdTo) {

    public static final VendorSearchFilters NONE = new VendorSearchFilters(null, null, null, null);

    public VendorSearchFilters {
        phrase = TextFilter.of(phrase);
        status = EnumSelection.of(status);
    }

    public boolean hasDateRange() {
        return createdFrom != null || createdTo != null;
    }
}
