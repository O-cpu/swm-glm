package com.muster.mieterstrom.content.api;

import java.util.List;

public record SupportContent(Contact contact, List<FaqEntry> faq) {

    public record Contact(
            String supplierName,
            String street,
            String postalCode,
            String city,
            String email,
            String phone,
            String serviceHours) {}

    public record FaqEntry(String question, String answer) {}
}
