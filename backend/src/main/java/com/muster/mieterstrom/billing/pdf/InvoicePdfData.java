package com.muster.mieterstrom.billing.pdf;

import com.muster.mieterstrom.billing.api.InvoiceDetail;

public record InvoicePdfData(
        InvoiceDetail invoice,
        String customerNumber,
        String customerFullName,
        String customerStreet,
        String customerPostalCode,
        String customerCity,
        String contractNumber,
        String mandateReference,
        String rawIban) {}
