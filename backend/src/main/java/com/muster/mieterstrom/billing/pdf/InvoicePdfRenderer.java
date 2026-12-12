package com.muster.mieterstrom.billing.pdf;

import com.muster.mieterstrom.billing.api.InvoiceDetail;
import com.muster.mieterstrom.billing.api.InvoiceSummary;
import com.muster.mieterstrom.billing.api.TariffSnapshot;
import com.muster.mieterstrom.billing.domain.BillingCalculator;
import com.muster.mieterstrom.billing.domain.CalculatedInvoiceLine;
import com.muster.mieterstrom.billing.domain.InvoiceLineType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class InvoicePdfRenderer {

    private static final String FONT_REGULAR = "fonts/LiberationSans-Regular.ttf";
    private static final String FONT_BOLD = "fonts/LiberationSans-Bold.ttf";

    private static final String SUPPLIER_NAME = "MUSTER company GmbH";
    private static final String SUPPLIER_ADDRESS = "Musterstraße 1, 70173 Stuttgart";
    private static final String SUPPLIER_REGISTER = "Amtsgericht Stuttgart, HRB 000000 (fiktiv)";
    private static final String SUPPLIER_VAT_ID = "USt-IdNr.: DE000000000 (fiktiv)";
    private static final String SUPPLIER_CONTACT = "E-Mail: service@muster-mieterstrom.example | Tel.: +49 711 0000000";
    private static final String SUPPLIER_CREDITOR_ID = "DE98ZZZ09999999999";

    private static final DateTimeFormatter DE_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DE_MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN);
    private static final DecimalFormatSymbols DE_SYMBOLS = DecimalFormatSymbols.getInstance(Locale.GERMANY);

    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float MARGIN = 40f;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN;
    private static final float BOTTOM_LIMIT = 56f;

    public byte[] render(InvoicePdfData data) {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType0Font regular = loadFont(document, FONT_REGULAR);
            PDType0Font bold = loadFont(document, FONT_BOLD);

            LayoutCursor cursor = new LayoutCursor(document, regular, bold);
            try {
                renderContent(cursor, data);
            } finally {
                cursor.close();
            }

            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to render invoice PDF", e);
        }
    }

    private void renderContent(LayoutCursor c, InvoicePdfData data) throws IOException {
        InvoiceDetail detail = data.invoice();
        InvoiceSummary summary = detail.summary();
        TariffSnapshot tariff = detail.tariff();

        // 1. Supplier block
        c.writeLine(SUPPLIER_NAME, true, 13f, 15f);
        c.writeLine(SUPPLIER_ADDRESS + " | " + SUPPLIER_REGISTER, false, 8f, 10.5f);
        c.writeLine(SUPPLIER_VAT_ID + " | " + SUPPLIER_CONTACT, false, 8f, 12f);

        // 2. Unmissable DEMO banner
        c.drawBanner("DEMO — keine echte Rechnung");
        c.advance(8f);

        // 3 & 4. Recipient (left) and Invoice metadata (right)
        float headerTopY = c.y;
        c.writeLineAt(MARGIN, headerTopY, data.customerFullName(), true, 9.5f);
        c.writeLineAt(MARGIN, headerTopY - 12f, data.customerStreet(), false, 8.8f);
        c.writeLineAt(MARGIN, headerTopY - 23f, data.customerPostalCode() + " " + data.customerCity(), false, 8.8f);
        c.writeLineAt(MARGIN, headerTopY - 36f, "Kundennummer: " + data.customerNumber(), false, 8.5f);
        c.writeLineAt(MARGIN, headerTopY - 47f, "Vertragsnummer: " + data.contractNumber(), false, 8.5f);

        float rightCol = 315f;
        c.writeLineAt(rightCol, headerTopY, "Rechnung " + summary.invoiceNumber(), true, 11f);
        c.writeLineAt(rightCol, headerTopY - 14f, "Rechnungsnummer: " + summary.invoiceNumber(), false, 8.5f);
        c.writeLineAt(rightCol, headerTopY - 25f, "Rechnungsdatum: " + formatDate(summary.issuedOn()), false, 8.5f);
        c.writeLineAt(
                rightCol,
                headerTopY - 36f,
                "Abrechnungszeitraum: " + formatDate(summary.periodStart()) + " – " + formatDate(summary.periodEnd()),
                false,
                8.5f);
        c.writeLineAt(rightCol, headerTopY - 47f, "Einzugsdatum: " + formatDate(summary.collectionOn()), false, 8.5f);

        c.y = headerTopY - 62f;
        c.drawRule();
        c.advance(6f);

        // 5. SEPA pre-notification
        String sepaNotice = "SEPA-Vorankündigung: Der Rechnungsbetrag in Höhe von "
                + formatGrouped(summary.grossAmount(), 2)
                + " € wird am "
                + formatDate(summary.collectionOn())
                + " per SEPA-Lastschrift unter der Mandatsreferenz "
                + data.mandateReference()
                + " eingezogen.";
        c.writeWrapped(sepaNotice, false, 8.3f, 11f);
        c.advance(6f);

        // 6. Meter details (no thousands dot on meter readings so physical digits match Section 13 assertion)
        c.writeLine("Zähler- und Messdaten", true, 9.2f, 12f);
        String meterLine1 = "Zählernummer: "
                + detail.meterNumber()
                + " (fiktiv)   |   Marktlokations-ID: "
                + detail.maloId()
                + " (fiktiv)";
        String meterLine2 = "Anfangsstand: "
                + formatPlainDecimal(detail.meterStartKwh(), 2)
                + " kWh   |   Endstand: "
                + formatPlainDecimal(detail.meterEndKwh(), 2)
                + " kWh   |   Verbrauch: "
                + formatGrouped(summary.consumptionKwh(), 2)
                + " kWh";
        c.writeLine(meterLine1, false, 8.3f, 11f);
        c.writeLine(meterLine2, false, 8.3f, 14f);

        // 7. Line table
        c.writeLine("Abrechnungspositionen", true, 9.2f, 12f);
        drawTableHeader(c);
        for (CalculatedInvoiceLine line : detail.lines()) {
            c.ensureSpace(16f);
            drawTableRow(c, line);
        }
        c.drawRule();
        c.advance(6f);

        // 8. Totals
        c.ensureSpace(46f);
        drawTotalLine(c, "Summe Netto", formatGrouped(summary.netAmount(), 2) + " €", false);
        drawTotalLine(c, "MwSt 19 %", formatGrouped(summary.vatAmount(), 2) + " €", false);
        drawTotalLine(c, "Rechnungsbetrag Brutto", formatGrouped(summary.grossAmount(), 2) + " €", true);
        c.advance(6f);
        c.drawRule();
        c.advance(6f);

        // 9. Tariff & 90% cap note
        String tariffNote = "Tarifhinweis ("
                + tariff.name()
                + "): Arbeitspreis "
                + formatGrouped(tariff.energyPriceGrossCt(), 2)
                + " ct/kWh brutto, Grundpreis "
                + formatGrouped(tariff.basePriceGross(), 2)
                + " EUR/Monat brutto (inkl. 19 % MwSt). Vergleichstarif "
                + tariff.referenceName()
                + ": "
                + formatGrouped(tariff.referenceEnergyPriceGrossCt(), 2)
                + " ct/kWh brutto, "
                + formatGrouped(tariff.referenceBasePriceGross(), 2)
                + " EUR/Monat brutto. Der Mieterstrompreis beträgt maximal 90 % des genannten Grundversorgungstarifs.";
        c.writeWrapped(tariffNote, false, 8.0f, 10.5f);
        c.advance(5f);

        // 10. Payment block
        String paymentLine = "Zahlungsdaten: Mandatsreferenz "
                + data.mandateReference()
                + " | Gläubiger-ID: "
                + SUPPLIER_CREDITOR_ID
                + " (fiktiv) | IBAN: "
                + maskIban(data.rawIban())
                + " | Einzugsdatum: "
                + formatDate(summary.collectionOn());
        c.writeWrapped(paymentLine, false, 8.0f, 10.5f);
        c.advance(5f);

        // 11. Prior-year same-month comparison
        String priorMonthLine;
        if (detail.priorYearKwh() != null && detail.priorYearDeltaPercent() != null) {
            YearMonth priorMonth = summary.billingMonth().minusYears(1);
            String sign = detail.priorYearDeltaPercent().signum() > 0 ? "+" : "";
            priorMonthLine = "Vorjahresvergleich ("
                    + priorMonth.format(DE_MONTH_YEAR)
                    + "): "
                    + formatGrouped(detail.priorYearKwh(), 2)
                    + " kWh (Veränderung: "
                    + sign
                    + formatPlainDecimal(detail.priorYearDeltaPercent(), 1)
                    + " %).";
        } else {
            priorMonthLine = "Vorjahresvergleich zum entsprechenden Vorjahresmonat: nicht verfügbar.";
        }
        c.writeWrapped(priorMonthLine, false, 8.0f, 10.5f);

        // 12. Annual 2025 comparison on 2026+ invoices
        if (summary.billingMonth().getYear() >= 2026 && detail.annual2025Kwh() != null) {
            String annualLine = "Ihr Jahresverbrauch 2025: "
                    + formatGrouped(detail.annual2025Kwh(), 2)
                    + " kWh. Illustrativer Vergleichswert für einen 2-Personen-Haushalt: 2.500 kWh/Jahr.";
            c.writeWrapped(annualLine, false, 8.0f, 10.5f);
        }
        c.advance(4f);

        // 13. Illustrative Stromkennzeichnung
        BigDecimal pvShare = BillingCalculator.pvSharePercent(summary.pvKwh(), summary.consumptionKwh());
        BigDecimal gridShare = new BigDecimal("100.0").subtract(pvShare).setScale(1, RoundingMode.HALF_UP);
        String disclosure = "Illustrative Stromkennzeichnung für diesen Zähler (Demo-Ausweis ohne Herkunftsnachweise): "
                + "Solarstrom aus der Dachanlage "
                + formatPlainDecimal(pvShare, 1)
                + " % ("
                + formatGrouped(summary.pvKwh(), 2)
                + " kWh), Reststrom aus dem öffentlichen Netz "
                + formatPlainDecimal(gridShare, 1)
                + " % ("
                + formatGrouped(summary.gridKwh(), 2)
                + " kWh).";
        c.writeWrapped(disclosure, false, 8.0f, 10.5f);
        c.advance(5f);

        // 14. Notice period & Conciliation body (Schlichtungsstelle Energie e.V., verified public address)
        c.writeWrapped(
                "Kündigungsfrist: 1 Monat zum Monatsende (beschreibende Angabe; eine Kündigung ist in dieser Demo nicht möglich).",
                false,
                7.8f,
                10f);
        c.writeWrapped(
                "Schlichtungsstelle: Schlichtungsstelle Energie e.V., Friedrichstraße 133, 10117 Berlin, Tel. +49 30 2757240-0, info@schlichtungsstelle-energie.de, www.schlichtungsstelle-energie.de.",
                false,
                7.8f,
                10f);

        // 15. Footer on bottom of final page
        c.drawFooter("DEMO — simulierte Rechnung eines fiktiven Energieversorgers ("
                + SUPPLIER_NAME
                + "). Keine echte Rechnung und keine rechtliche oder steuerliche Wirkung.");
    }

    private void drawTableHeader(LayoutCursor c) throws IOException {
        float y = c.y;
        c.writeLineAt(MARGIN, y, "Position", true, 8.2f);
        c.writeLineAt(195f, y, "Zeitraum", true, 8.2f);
        c.writeRightAligned(360f, y, "Menge", true, 8.2f);
        c.writeRightAligned(470f, y, "Einzelpreis netto", true, 8.2f);
        c.writeRightAligned(PAGE_WIDTH - MARGIN, y, "Betrag netto", true, 8.2f);
        c.y -= 5f;
        c.drawRule();
        c.y -= 11f;
    }

    private void drawTableRow(LayoutCursor c, CalculatedInvoiceLine line) throws IOException {
        float y = c.y;
        String period = formatDate(line.periodStart()) + " – " + formatDate(line.periodEnd());
        String quantity = formatGrouped(line.quantity(), 2) + " " + line.unit();
        String unitPrice = line.lineType() == InvoiceLineType.ENERGY
                ? formatPlainDecimal(line.unitPriceNet(), 6) + " EUR/kWh"
                : formatGrouped(line.unitPriceNet(), 2) + " EUR/Monat";
        String netAmount = formatGrouped(line.netAmount(), 2) + " €";

        c.writeLineAt(MARGIN, y, line.description(), false, 8.2f);
        c.writeLineAt(195f, y, period, false, 8.0f);
        c.writeRightAligned(360f, y, quantity, false, 8.2f);
        c.writeRightAligned(470f, y, unitPrice, false, 8.2f);
        c.writeRightAligned(PAGE_WIDTH - MARGIN, y, netAmount, false, 8.2f);
        c.y -= 13f;
    }

    private void drawTotalLine(LayoutCursor c, String label, String amount, boolean bold) throws IOException {
        float fontSize = bold ? 9.5f : 8.6f;
        c.writeLineAt(330f, c.y, label, bold, fontSize);
        c.writeRightAligned(PAGE_WIDTH - MARGIN, c.y, amount, bold, fontSize);
        c.y -= bold ? 14f : 12.5f;
    }

    public static String maskIban(String rawIban) {
        String compact = rawIban.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (compact.length() <= 8) {
            return compact;
        }
        StringBuilder masked = new StringBuilder(compact.length());
        masked.append(compact, 0, 4);
        for (int i = 4; i < compact.length() - 4; i++) {
            masked.append('*');
        }
        masked.append(compact, compact.length() - 4, compact.length());

        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < masked.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                grouped.append(' ');
            }
            grouped.append(masked.charAt(i));
        }
        return grouped.toString();
    }

    private static String formatDate(LocalDate date) {
        return date.format(DE_DATE);
    }

    private static String formatGrouped(BigDecimal value, int decimals) {
        String pattern = "#,##0." + "0".repeat(decimals);
        DecimalFormat df = new DecimalFormat(pattern, DE_SYMBOLS);
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(value.setScale(decimals, RoundingMode.HALF_UP));
    }

    private static String formatPlainDecimal(BigDecimal value, int decimals) {
        return value.setScale(decimals, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private static PDType0Font loadFont(PDDocument document, String classpathLocation) throws IOException {
        try (InputStream in = new ClassPathResource(classpathLocation).getInputStream()) {
            return PDType0Font.load(document, in, true);
        }
    }

    private static final class LayoutCursor {
        private final PDDocument document;
        private final PDType0Font regular;
        private final PDType0Font bold;
        private PDPageContentStream stream;
        private float y;

        private LayoutCursor(PDDocument document, PDType0Font regular, PDType0Font bold) throws IOException {
            this.document = document;
            this.regular = regular;
            this.bold = bold;
            startNewPage();
        }

        private void startNewPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            this.stream = new PDPageContentStream(document, page);
            this.y = PAGE_HEIGHT - MARGIN;
        }

        private void ensureSpace(float neededHeight) throws IOException {
            if (y - neededHeight < BOTTOM_LIMIT) {
                startNewPage();
            }
        }

        private void advance(float pts) {
            this.y -= pts;
        }

        private void writeLine(String text, boolean isBold, float fontSize, float lineStep) throws IOException {
            ensureSpace(lineStep);
            writeLineAt(MARGIN, y, text, isBold, fontSize);
            y -= lineStep;
        }

        private void writeLineAt(float x, float yPos, String text, boolean isBold, float fontSize) throws IOException {
            PDType0Font font = isBold ? bold : regular;
            stream.beginText();
            stream.setFont(font, fontSize);
            stream.setNonStrokingColor(0.10f, 0.12f, 0.16f);
            stream.newLineAtOffset(x, yPos);
            stream.showText(text);
            stream.endText();
        }

        private void writeRightAligned(float rightX, float yPos, String text, boolean isBold, float fontSize)
                throws IOException {
            PDType0Font font = isBold ? bold : regular;
            float width = font.getStringWidth(text) / 1000f * fontSize;
            writeLineAt(rightX - width, yPos, text, isBold, fontSize);
        }

        private void writeWrapped(String text, boolean isBold, float fontSize, float lineStep) throws IOException {
            PDType0Font font = isBold ? bold : regular;
            for (String line : wrap(text, font, fontSize, CONTENT_WIDTH)) {
                writeLine(line, isBold, fontSize, lineStep);
            }
        }

        private void drawBanner(String text) throws IOException {
            float boxHeight = 20f;
            ensureSpace(boxHeight + 4f);
            stream.setNonStrokingColor(0.98f, 0.94f, 0.84f);
            stream.addRect(MARGIN, y - boxHeight + 5f, CONTENT_WIDTH, boxHeight);
            stream.fill();
            stream.setStrokingColor(0.84f, 0.62f, 0.18f);
            stream.setLineWidth(0.8f);
            stream.addRect(MARGIN, y - boxHeight + 5f, CONTENT_WIDTH, boxHeight);
            stream.stroke();
            writeLineAt(MARGIN + 8f, y - 9f, text, true, 10f);
            y -= boxHeight;
        }

        private void drawRule() throws IOException {
            stream.setStrokingColor(0.82f, 0.84f, 0.87f);
            stream.setLineWidth(0.6f);
            stream.moveTo(MARGIN, y);
            stream.lineTo(PAGE_WIDTH - MARGIN, y);
            stream.stroke();
        }

        private void drawFooter(String text) throws IOException {
            float footerY = 30f;
            stream.setStrokingColor(0.82f, 0.84f, 0.87f);
            stream.setLineWidth(0.5f);
            stream.moveTo(MARGIN, footerY + 12f);
            stream.lineTo(PAGE_WIDTH - MARGIN, footerY + 12f);
            stream.stroke();
            writeLineAt(MARGIN, footerY, text, false, 7.5f);
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        private static List<String> wrap(String text, PDType0Font font, float fontSize, float maxWidth)
                throws IOException {
            List<String> lines = new ArrayList<>();
            String[] words = text.split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                float width = font.getStringWidth(candidate) / 1000f * fontSize;
                if (width <= maxWidth || current.isEmpty()) {
                    current.setLength(0);
                    current.append(candidate);
                } else {
                    lines.add(current.toString());
                    current.setLength(0);
                    current.append(word);
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
            return lines;
        }
    }
}
