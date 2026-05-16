package com.shopmcp.order.exception;

import org.springframework.http.HttpStatus;

public class InvoiceNotAvailableException extends ShopException {

    public static final String CODE = "INVOICE_NOT_AVAILABLE";

    public InvoiceNotAvailableException(String orderNumber) {
        super(CODE, HttpStatus.CONFLICT, "Invoice not available",
                "Order " + orderNumber + " has not been paid, so it has no invoice.");
    }
}
