package com.shopmcp.vendor.repository;

import com.shopmcp.vendor.entity.VendorStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record VendorSearch(List<VendorStatus> status, Optional<String> searchToken, VendorSortField sortField,
                           boolean descending, Instant createdFrom, Instant createdTo) {

    public VendorSearch(List<VendorStatus> status, Optional<String> searchToken, VendorSortField sortField,
                        boolean descending) {
        this(status, searchToken, sortField, descending, null, null);
    }

    public static VendorSearch approvedByStoreName(Optional<String> searchToken) {
        return new VendorSearch(List.of(VendorStatus.APPROVED), searchToken, VendorSortField.STORE_NAME, false);
    }
}
