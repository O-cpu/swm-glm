package com.muster.mieterstrom.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.muster.mieterstrom.account.api.AccountNotification;
import com.muster.mieterstrom.account.api.LatestInvoiceNotice;
import com.muster.mieterstrom.account.api.NotificationTypeCode;
import com.muster.mieterstrom.account.api.OpenInvoiceNotice;
import com.muster.mieterstrom.account.domain.IbanValidator;
import com.muster.mieterstrom.account.domain.NotificationBuilder;
import com.muster.mieterstrom.account.domain.PaymentDetailsValidator;
import com.muster.mieterstrom.shared.FieldViolation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class AccountDomainTest {

    @Test
    void ibanValidatorEnforcesIso13616Mod97Checksum() {
        assertThat(IbanValidator.isValid("DE89370400440532013000")).isTrue();
        assertThat(IbanValidator.isValid("de89 3704 0044 0532 0130 00")).isTrue();
        assertThat(IbanValidator.isValid("AT611904300234573201")).isTrue();

        assertThat(IbanValidator.isValid("DE00370400440532013000")).isFalse();
        assertThat(IbanValidator.isValid("DE89370400440532013001")).isFalse();
        assertThat(IbanValidator.isValid("DE893704004405320130")).isFalse();
        assertThat(IbanValidator.isValid("DE89")).isFalse();
        assertThat(IbanValidator.isValid("")).isFalse();
        assertThat(IbanValidator.isValid(null)).isFalse();
    }

    @Test
    void paymentDetailsValidatorCollectsAllErrorsAndHandlesPaymentMethods() {
        assertThat(PaymentDetailsValidator.validate(
                        "SEPA_DIRECT_DEBIT", "Jürgen Müller-O'Connor Dr.", "DE89 3704 0044 0532 0130 00", "EMAIL"))
                .isEmpty();

        // BANK_TRANSFER ignores empty or invalid IBAN
        assertThat(PaymentDetailsValidator.validate("BANK_TRANSFER", "Alex Mustermann", "", "POSTAL"))
                .isEmpty();
        assertThat(PaymentDetailsValidator.validate("BANK_TRANSFER", "Alex Mustermann", null, "EMAIL"))
                .isEmpty();
        assertThat(PaymentDetailsValidator.validate("BANK_TRANSFER", "Alex Mustermann", "INVALID", "EMAIL"))
                .isEmpty();

        // Collects EVERY field error instead of failing on the first
        List<FieldViolation> multi = PaymentDetailsValidator.validate("CASH", "   ", null, "FAX");
        assertThat(multi)
                .containsExactly(
                        new FieldViolation("paymentMethod", "paymentMethod.invalid"),
                        new FieldViolation("invoiceDelivery", "invoiceDelivery.invalid"),
                        new FieldViolation("accountHolder", "accountHolder.required"));

        // SEPA with invalid holder, invalid delivery, and missing IBAN
        List<FieldViolation> sepaMulti = PaymentDetailsValidator.validate("SEPA_DIRECT_DEBIT", "Alex 123", "", "SMS");
        assertThat(sepaMulti)
                .containsExactly(
                        new FieldViolation("invoiceDelivery", "invoiceDelivery.invalid"),
                        new FieldViolation("accountHolder", "accountHolder.invalid"),
                        new FieldViolation("iban", "iban.required"));

        // Invalid checksum IBAN
        assertThat(PaymentDetailsValidator.validate(
                        "SEPA_DIRECT_DEBIT", "Alex Mustermann", "DE00370400440532013000", "EMAIL"))
                .containsExactly(new FieldViolation("iban", "iban.invalid"));

        // Over 70 characters
        String tooLong = "A".repeat(71);
        assertThat(PaymentDetailsValidator.validate("BANK_TRANSFER", tooLong, null, "EMAIL"))
                .containsExactly(new FieldViolation("accountHolder", "accountHolder.invalid"));
    }

    @Test
    void notificationBuilderUsesFixedOrderAsciiSpaceAndOmitsCollectionWhenNothingOpen() {
        LatestInvoiceNotice latest = new LatestInvoiceNotice(
                "RE-2026-11", YearMonth.of(2026, 11), LocalDate.of(2026, 12, 2), new BigDecimal("97.37"));
        OpenInvoiceNotice open =
                new OpenInvoiceNotice("RE-2026-11", LocalDate.of(2026, 12, 12), new BigDecimal("97.37"));

        List<AccountNotification> withOpen = NotificationBuilder.build(LocalDate.of(2026, 12, 10), latest, open);
        assertThat(withOpen).hasSize(4);

        assertThat(withOpen.get(0).type()).isEqualTo(NotificationTypeCode.INVOICE);
        assertThat(withOpen.get(0).date()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(withOpen.get(0).text()).isEqualTo("Neue Rechnung für November 2026 verfügbar");
        assertThat(withOpen.get(0).invoiceNumber()).isEqualTo("RE-2026-11");
        assertThat(withOpen.get(0).grossAmount()).isEqualByComparingTo("97.37");

        assertThat(withOpen.get(1).type()).isEqualTo(NotificationTypeCode.COLLECTION);
        assertThat(withOpen.get(1).date()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(withOpen.get(1).text()).isEqualTo("Abbuchung am 12.12.2026: 97,37 €");
        assertThat(withOpen.get(1).text()).doesNotContain(" ");
        assertThat(withOpen.get(1).invoiceNumber()).isEqualTo("RE-2026-11");
        assertThat(withOpen.get(1).grossAmount()).isEqualByComparingTo("97.37");

        assertThat(withOpen.get(2).type()).isEqualTo(NotificationTypeCode.METER);
        assertThat(withOpen.get(2).date()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(withOpen.get(2).text()).isEqualTo("Zählerstand automatisch übermittelt");
        assertThat(withOpen.get(2).invoiceNumber()).isNull();
        assertThat(withOpen.get(2).grossAmount()).isNull();

        assertThat(withOpen.get(3).type()).isEqualTo(NotificationTypeCode.PRICE_CHANGE);
        assertThat(withOpen.get(3).date()).isEqualTo(LocalDate.of(2025, 11, 1));
        assertThat(withOpen.get(3).text()).isEqualTo("Preisanpassung zum 01.01.2026");

        List<AccountNotification> withoutOpen = NotificationBuilder.build(LocalDate.of(2026, 12, 11), latest, null);
        assertThat(withoutOpen)
                .extracting(AccountNotification::type)
                .containsExactly(
                        NotificationTypeCode.INVOICE, NotificationTypeCode.METER, NotificationTypeCode.PRICE_CHANGE);

        assertThat(NotificationBuilder.formatGermanEuroAsciiSpace(new BigDecimal("1234.56")))
                .isEqualTo("1.234,56 €");
    }
}
