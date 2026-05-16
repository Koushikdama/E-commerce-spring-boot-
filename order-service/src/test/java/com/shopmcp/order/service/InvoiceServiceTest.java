package com.shopmcp.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.shopmcp.order.config.InvoiceProperties;
import com.shopmcp.order.dto.response.InvoiceFile;
import com.shopmcp.order.dto.response.OrderResponse;
import com.shopmcp.order.entity.Order;
import com.shopmcp.order.exception.InvoiceNotAvailableException;
import com.shopmcp.order.mapper.OrderMapper;
import com.shopmcp.order.support.TestData;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class InvoiceServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private final OrderMapper mapper = new OrderMapper();
    private final InvoiceService service = new InvoiceService(properties("18.00"));

    @Test
    void paidOrderGetsAPdfWithLinesTotalsAndIncludedTax() throws IOException {
        Order order = TestData.confirmedOrder(TestData.USER_ID);
        order.setCouponCode("SAVE10");
        order.setDiscount(new BigDecimal("100.00"));
        order.setTotalAmount(new BigDecimal("2547.00"));
        OrderResponse response = mapper.toResponse(order);

        InvoiceFile file = service.invoice(response).block();

        String text = new PdfTextExtractor(new PdfReader(file.content())).getTextFromPage(1);
        assertThat(file.fileName()).isEqualTo("invoice-" + order.getOrderNumber() + ".pdf");
        assertThat(text).contains("TAX INVOICE", "ShopMCP", "INV-" + order.getOrderNumber(), "14 Oct 2026",
                "boAt Airdopes 141", "ACME-EB-141", "1,299.00", "1,348.00", "Asha Rao", "Bengaluru",
                "Discount (SAVE10)", "-100.00", "2,547.00", "Includes GST 18%", "388.53", "SUCCEEDED");
    }

    @Test
    void taxLineIsLeftOutWhenTheRateIsZero() throws IOException {
        InvoiceFile file = new InvoiceService(properties("0.00"))
                .invoice(mapper.toResponse(TestData.confirmedOrder(TestData.USER_ID))).block();

        String text = new PdfTextExtractor(new PdfReader(file.content())).getTextFromPage(1);
        assertThat(text).contains("INVOICE", "2,647.00").doesNotContain("TAX INVOICE", "Includes");
    }

    @Test
    void unpaidOrderHasNoInvoice() {
        StepVerifier.create(service.invoice(mapper.toResponse(TestData.pendingOrder(TestData.USER_ID))))
                .expectError(InvoiceNotAvailableException.class)
                .verify();
    }

    @Test
    void includedTaxIsThePartOfTheTotalThatIsTax() {
        assertThat(service.includedTax(new BigDecimal("118.00"))).isEqualByComparingTo("18.00");
        assertThat(service.includedTax(new BigDecimal("0.00"))).isEqualByComparingTo("0.00");
    }

    private static InvoiceProperties properties(String taxPercent) {
        return new InvoiceProperties("ShopMCP", "12 Market Road, Hyderabad", "36ABCDE1234F1Z5", "GST",
                new BigDecimal(taxPercent), ZONE);
    }
}
