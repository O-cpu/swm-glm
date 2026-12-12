package com.muster.mieterstrom.web;

import com.muster.mieterstrom.content.api.ContentQuery;
import com.muster.mieterstrom.content.api.SupportContent;
import com.muster.mieterstrom.web.api.ContentApi;
import com.muster.mieterstrom.web.dto.FaqItem;
import com.muster.mieterstrom.web.dto.SupportContactInfo;
import com.muster.mieterstrom.web.dto.SupportContentResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SupportController implements ContentApi {

    private final ContentQuery contentQuery;

    public SupportController(ContentQuery contentQuery) {
        this.contentQuery = contentQuery;
    }

    @Override
    public ResponseEntity<SupportContentResponse> getSupportContent() {
        SupportContent content = contentQuery.getSupportContent();
        SupportContent.Contact c = content.contact();
        return ResponseEntity.ok(new SupportContentResponse(
                new SupportContactInfo(
                        c.supplierName(), c.street(), c.postalCode(), c.city(), c.email(), c.phone(), c.serviceHours()),
                content.faq().stream()
                        .map(entry -> new FaqItem(entry.question(), entry.answer()))
                        .toList()));
    }
}
