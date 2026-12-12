package com.muster.mieterstrom.web;

import com.muster.mieterstrom.billing.api.BillingQuery;
import com.muster.mieterstrom.billing.api.InvoiceDetail;
import com.muster.mieterstrom.billing.api.InvoiceListResult;
import com.muster.mieterstrom.catchup.CatchUpCoordinator;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.web.api.InvoicesApi;
import com.muster.mieterstrom.web.dto.InvoiceDetailResponse;
import com.muster.mieterstrom.web.dto.InvoiceListResponse;
import java.time.Clock;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InvoiceController implements InvoicesApi {

    private final CatchUpCoordinator catchUpCoordinator;
    private final BillingQuery billingQuery;
    private final Clock clock;

    public InvoiceController(CatchUpCoordinator catchUpCoordinator, BillingQuery billingQuery, Clock clock) {
        this.catchUpCoordinator = catchUpCoordinator;
        this.billingQuery = billingQuery;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<InvoiceListResponse> listInvoices() {
        catchUpCoordinator.ensureUpToDate();
        InvoiceListResult list = billingQuery.listInvoices(clock);
        return ResponseEntity.ok(new InvoiceListResponse(
                list.openCount(),
                ApiDtoMapper.dec2(list.openGrossAmount()),
                ApiDtoMapper.dec2(list.paidGrossAmount()),
                list.invoices().stream()
                        .map(ApiDtoMapper::toInvoiceSummaryResponse)
                        .toList()));
    }

    @Override
    public ResponseEntity<InvoiceDetailResponse> getInvoice(String invoiceNumber) {
        catchUpCoordinator.ensureUpToDate();
        InvoiceDetail detail = billingQuery
                .findInvoice(invoiceNumber, clock)
                .orElseThrow(() -> ApiProblemException.notFound("Invoice not found: " + invoiceNumber));
        return ResponseEntity.ok(ApiDtoMapper.toInvoiceDetailResponse(detail));
    }

    @Override
    public ResponseEntity<Resource> downloadInvoice(String invoiceNumber) {
        catchUpCoordinator.ensureUpToDate();
        byte[] pdfBytes = billingQuery
                .renderInvoicePdf(invoiceNumber, clock)
                .orElseThrow(() -> ApiProblemException.notFound("Invoice not found: " + invoiceNumber));

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Rechnung_" + invoiceNumber + ".pdf\"")
                .body(new ByteArrayResource(pdfBytes));
    }
}
