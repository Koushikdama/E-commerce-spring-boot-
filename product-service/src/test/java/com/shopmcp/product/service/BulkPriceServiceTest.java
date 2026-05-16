package com.shopmcp.product.service;

import static com.shopmcp.product.support.TestData.AUDIO;
import static com.shopmcp.product.support.TestData.PRODUCT_ID;
import static com.shopmcp.product.support.TestData.USER_A;
import static com.shopmcp.product.support.TestData.VENDOR_A;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shopmcp.product.config.BulkProperties;
import com.shopmcp.product.dto.request.BulkPriceItem;
import com.shopmcp.product.dto.request.BulkPriceRequest;
import com.shopmcp.product.dto.response.BulkItemStatus;
import com.shopmcp.product.dto.response.BulkResultResponse;
import com.shopmcp.product.entity.Product;
import com.shopmcp.product.exception.ValidationException;
import com.shopmcp.product.repository.ProductRepository;
import com.shopmcp.product.support.TestData;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

class BulkPriceServiceTest {

    private static final String OTHER_PRODUCT = "8d4f6b0c-5e7a-4c9d-b1f3-4a6c8e0f2b53";
    private static final String MISSING_PRODUCT = "2b7e9c1d-4f3a-4b8e-a6d2-9e1f3c5a7b80";
    private static final String OTHER_VENDOR = "c3e5a7b9-1d2f-4b6c-8e0a-3f5b7d9e1c42";

    private final VendorContextService vendorContextService = mock(VendorContextService.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final BulkPriceService service = new BulkPriceService(vendorContextService, productRepository,
            new TimeSource(Clock.fixed(TestData.NOW, ZoneOffset.UTC)), new BulkProperties(3, 2));

    @BeforeEach
    void setUp() {
        when(vendorContextService.requireApprovedVendor(any()))
                .thenReturn(Mono.just(TestData.vendor(VENDOR_A, USER_A, "APPROVED")));
        stored(PRODUCT_ID, VENDOR_A);
        stored(OTHER_PRODUCT, OTHER_VENDOR);
        when(productRepository.update(eq(MISSING_PRODUCT), any())).thenReturn(Mono.empty());
    }

    @Test
    void eachRowSucceedsOrFailsOnItsOwn() {
        BulkResultResponse result = service.changePrices(TestData.vendorUser(USER_A), new BulkPriceRequest(List.of(
                item(PRODUCT_ID, "999.00", "1499.00"), item(OTHER_PRODUCT, "10.00", null),
                item(MISSING_PRODUCT, "10.00", null)))).block();

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.succeeded()).isEqualTo(1);
        assertThat(result.results().get(0).status()).isEqualTo(BulkItemStatus.OK);
        assertThat(result.results().get(0).price()).isEqualByComparingTo("999.00");
        assertThat(result.results().get(0).mrp()).isEqualByComparingTo("1499.00");
        assertThat(result.results().get(1).code()).isEqualTo("PRODUCT_NOT_FOUND");
        assertThat(result.results().get(2).code()).isEqualTo("PRODUCT_NOT_FOUND");
    }

    @Test
    void currentMrpIsKeptAndRaisedToThePriceWhenLower() {
        BulkResultResponse kept = service.changePrices(TestData.vendorUser(USER_A),
                new BulkPriceRequest(List.of(item(PRODUCT_ID, "999.00", null)))).block();
        BulkResultResponse raised = service.changePrices(TestData.vendorUser(USER_A),
                new BulkPriceRequest(List.of(item(PRODUCT_ID, "5000.00", null)))).block();

        assertThat(kept.results().getFirst().mrp()).isEqualByComparingTo("4490.00");
        assertThat(raised.results().getFirst().mrp()).isEqualByComparingTo("5000.00");
    }

    @Test
    void duplicatesAndTooManyRowsAreRejectedBeforeAnyWrite() {
        BulkPriceRequest duplicates = new BulkPriceRequest(List.of(item(PRODUCT_ID, "1.00", null),
                item(PRODUCT_ID, "2.00", null)));
        BulkPriceRequest tooMany = new BulkPriceRequest(List.of(item(PRODUCT_ID, "1.00", null),
                item(OTHER_PRODUCT, "1.00", null), item(MISSING_PRODUCT, "1.00", null),
                item("e4f6a8b0-2c3d-4e5f-9a1b-7c8d9e0f1a23", "1.00", null)));

        assertThatThrownBy(() -> service.changePrices(TestData.vendorUser(USER_A), duplicates).block())
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.changePrices(TestData.vendorUser(USER_A), tooMany).block())
                .isInstanceOf(ValidationException.class);
    }

    private void stored(String productId, String vendorId) {
        Product product = TestData.product(productId, vendorId, AUDIO);
        when(productRepository.update(eq(productId), any())).thenAnswer(invocation -> Mono.fromSupplier(() ->
                invocation.<UnaryOperator<Product>>getArgument(1).apply(product)));
    }

    private static BulkPriceItem item(String productId, String price, String mrp) {
        return new BulkPriceItem(productId, new BigDecimal(price), mrp == null ? null : new BigDecimal(mrp));
    }
}
